package main

import (
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"

	"gioui.org/app"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/op/paint"
	"gioui.org/text"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
)

const (
	appName    = "M P to P"
	appTag     = "PHOTOS TO PDF"
	appVersion = "1.0.1"

	UpdateRepo = "pcpulse-app/pcpulse"
	TagPrefix  = "mptop-windows-v"
)

// setupDemo is set by the preview build so every screen can be captured; it is
// nil in the Windows build.
var setupDemo func(*App)

// skipUpdateCheck is set by the preview build so a screenshot can be taken
// without the update status line.
var skipUpdateCheck bool

// demoScale forces a display scale in the preview build so the layout can be
// checked at the Windows display scalings the sandbox cannot reproduce.
var demoScale float32

type App struct {
	th  *material.Theme
	win *app.Window
	ico paint.ImageOp

	mu sync.Mutex

	files []ImgFile
	mode  int // 0 = A4 page, 1 = picture size

	dialogOpen bool
	busy       bool
	frac       float32
	step    string
	cancel  bool
	errText string
	note    string

	result   *BuildResult
	resultAt time.Time

	lastT     time.Time
	fracShown float32
	animUntil time.Time
	dropGlow  float32
	lastCount int

	list layout.List

	clkAdd    widget.Clickable
	clkClear  widget.Clickable
	clkGo     widget.Clickable
	clkCancel widget.Clickable
	clkOpen   widget.Clickable
	clkFolder widget.Clickable
	clkMode   [2]widget.Clickable
	clkZone   widget.Clickable
	clkUpd    widget.Clickable

	rowClk map[string]*widget.Clickable

	dropCh  chan []string
	pending []func()
}

func newApp() *App {
	a := &App{
		ico:     loadIconOp(),
		rowClk:  map[string]*widget.Clickable{},
		lastT:   time.Now(),
		dropCh:  make(chan []string, 64),
		list:    layout.List{Axis: layout.Vertical},
		mode:    0,
		animUntil: time.Now().Add(300 * time.Millisecond),
	}
	logf("M P to P %s started", appVersion)
	a.th = material.NewTheme()
	a.th.Shaper = text.NewShaper(text.WithCollection(fontCollection()))
	if setupDemo != nil {
		setupDemo(a)
	}
	return a
}

func (a *App) rowClkFor(p string) *widget.Clickable {
	c, ok := a.rowClk[p]
	if !ok {
		c = &widget.Clickable{}
		a.rowClk[p] = c
	}
	return c
}

func (a *App) invalidate() {
	if a.win != nil {
		a.win.Invalidate()
	}
}

func (a *App) later(f func()) {
	a.pending = append(a.pending, f)
}

// addPaths puts pictures at the end of the list and puts the list back in
// reading order. It must be called without the lock held.
func (a *App) addPaths(paths []string) {
	var add []ImgFile
	seen := map[string]bool{}
	a.mu.Lock()
	for _, f := range a.files {
		seen[strings.ToLower(f.Path)] = true
	}
	a.mu.Unlock()
	skipped := 0
	for _, p := range paths {
		p = strings.TrimSpace(strings.Trim(p, "\x00"))
		if p == "" || !isImagePath(p) {
			skipped++
			continue
		}
		if seen[strings.ToLower(p)] {
			continue
		}
		if st, err := os.Stat(p); err != nil || st.IsDir() {
			skipped++
			continue
		}
		seen[strings.ToLower(p)] = true
		add = append(add, makeImgFile(p))
	}
	bad := 0
	kept := add[:0]
	for _, f := range add {
		if f.Err != "" {
			bad++
			continue
		}
		kept = append(kept, f)
	}
	add = kept

	a.mu.Lock()
	a.files = append(a.files, add...)
	sortFiles(a.files)
	n := len(a.files)
	if a.result != nil {
		a.result = nil
	}
	a.mu.Unlock()

	a.mu.Lock()
	switch {
	case skipped > 0 && bad > 0:
		a.note = fmt.Sprintf("%s skipped: not pictures", plural(skipped+bad, "file"))
	case skipped > 0:
		a.note = fmt.Sprintf("%s skipped: not a picture this program can read", plural(skipped, "file"))
	case bad > 0:
		a.note = fmt.Sprintf("%s could not be read", plural(bad, "picture"))
	case len(add) > 0:
		a.note = ""
	}
	if len(add) > 0 {
		a.dropGlow = 1
		a.animUntil = time.Now().Add(700 * time.Millisecond)
	}
	_ = n
	a.mu.Unlock()
	a.invalidate()
}

func (a *App) removePath(p string) {
	a.mu.Lock()
	out := a.files[:0]
	for _, f := range a.files {
		if f.Path != p {
			out = append(out, f)
		}
	}
	a.files = out
	delete(a.rowClk, p)
	a.result = nil
	a.errText = ""
	a.mu.Unlock()
	a.invalidate()
}

func (a *App) clearAll() {
	a.mu.Lock()
	a.files = nil
	a.rowClk = map[string]*widget.Clickable{}
	a.result = nil
	a.errText = ""
	a.note = ""
	a.mu.Unlock()
	a.invalidate()
}

// chooseFiles opens the Windows file picker and adds what the user picks. The
// dialog runs off the drawing thread so the window keeps painting while it is
// open.
func (a *App) chooseFiles() {
	a.mu.Lock()
	if a.dialogOpen {
		a.mu.Unlock()
		return
	}
	a.dialogOpen = true
	a.mu.Unlock()
	go func() {
		defer func() {
			a.mu.Lock()
			a.dialogOpen = false
			a.mu.Unlock()
			a.invalidate()
		}()
		paths, err := pickImages()
		if err != nil {
			a.mu.Lock()
			a.errText = err.Error()
			a.mu.Unlock()
			return
		}
		if len(paths) > 0 {
			a.addPaths(paths)
		}
	}()
}

// startBuild asks where to save, then writes the PDF in the background. The
// save dialog also runs off the drawing thread.
func (a *App) startBuild() {
	a.mu.Lock()
	if a.busy || a.dialogOpen || len(a.files) == 0 {
		a.mu.Unlock()
		return
	}
	files := append([]ImgFile{}, a.files...)
	a4 := a.mode == 0
	a.dialogOpen = true
	a.mu.Unlock()

	go func() {
		dst, err := savePDFAs(defaultPDFName(files))
		a.mu.Lock()
		a.dialogOpen = false
		a.mu.Unlock()
		if err != nil {
			a.mu.Lock()
			a.errText = err.Error()
			a.mu.Unlock()
			a.invalidate()
			return
		}
		if dst == "" {
			a.invalidate()
			return
		}
		if !strings.EqualFold(filepath.Ext(dst), ".pdf") {
			dst += ".pdf"
		}
		a.mu.Lock()
		a.busy = true
		a.cancel = false
		a.frac = 0
		a.step = "Starting"
		a.errText = ""
		a.note = ""
		a.result = nil
		a.mu.Unlock()
		a.invalidate()
		res, err := buildPDF(dst, files, a4, func(done, total int) {
			a.mu.Lock()
			if total > 0 {
				a.frac = float32(done) / float32(total)
			}
			a.step = fmt.Sprintf("Picture %d of %d", done+1, total)
			a.mu.Unlock()
			a.invalidate()
		}, func() bool {
			a.mu.Lock()
			defer a.mu.Unlock()
			return a.cancel
		})
		a.mu.Lock()
		a.busy = false
		a.frac = 0
		a.step = ""
		if err != nil {
			if err.Error() == "cancelled" {
				a.note = "Stopped. Nothing was saved."
			} else {
				logf("build failed: %v", err)
				a.errText = err.Error()
			}
			a.mu.Unlock()
			a.invalidate()
			return
		}
		logf("saved %s: %d pages, %d bytes", res.Path, res.Pages, res.Bytes)
		a.result = &res
		a.resultAt = time.Now()
		a.animUntil = time.Now().Add(900 * time.Millisecond)
		if len(res.Skip) > 0 {
			a.note = fmt.Sprintf("%s could not be read and were left out", plural(len(res.Skip), "picture"))
		}
		a.mu.Unlock()
		a.invalidate()
	}()
}

func defaultPDFName(files []ImgFile) string {
	dir := ""
	if len(files) > 0 {
		dir = files[0].Dir
	}
	base := "M P to P " + time.Now().Format("2006-01-02 1504")
	return filepath.Join(dir, base+".pdf")
}

func (a *App) animStep(gtx layout.Context) {
	now := time.Now()
	dt := now.Sub(a.lastT).Seconds()
	a.lastT = now
	if dt <= 0 || dt > 0.25 {
		dt = 0.033
	}
	target := a.frac
	if !a.busy {
		target = 0
	}
	d := target - a.fracShown
	a.fracShown += d * float32(minf(1, dt*8))
	if absf(d) < 0.002 {
		a.fracShown = target
	}
	if a.dropGlow > 0 {
		a.dropGlow -= float32(dt * 1.6)
		if a.dropGlow < 0 {
			a.dropGlow = 0
		}
	}
}

func (a *App) animatingLocked() bool {
	if a.busy {
		return true
	}
	if absf(a.fracShown-a.frac) > 0.003 {
		return true
	}
	if a.dropGlow > 0.01 {
		return true
	}
	return time.Now().Before(a.animUntil)
}

func (a *App) frame(gtx layout.Context) {
	a.mu.Lock()
	a.animStep(gtx)
	a.pending = a.pending[:0]
	a.layout(gtx)
	acts := append([]func(){}, a.pending...)
	a.mu.Unlock()
	for _, f := range acts {
		f()
	}
}

func minf(a, b float64) float64 {
	if a < b {
		return a
	}
	return b
}

func absf(f float32) float32 {
	if f < 0 {
		return -f
	}
	return f
}

func main() {
	a := newApp()
	// Pictures dropped on the program icon, or passed on the command line, are
	// added at start.
	if args := os.Args[1:]; len(args) > 0 {
		var pics []string
		for _, s := range args {
			if strings.HasPrefix(s, "--") {
				continue
			}
			pics = append(pics, s)
		}
		if len(pics) > 0 {
			go a.addPaths(pics)
		}
	}
	go a.dropLoop()
	startDropHook(a.dropCh)
	if !skipUpdateCheck {
		checkUpdateAsync()
	}
	go func() {
		w := new(app.Window)
		a.win = w
		opts := []app.Option{
			app.Title(appName),
			app.Size(unit.Dp(1160), unit.Dp(800)),
			app.MinSize(unit.Dp(940), unit.Dp(620)),
		}
		if demoSize != nil {
			opts = append(opts, app.Size(unit.Dp(demoSize.X), unit.Dp(demoSize.Y)))
		}
		w.Option(opts...)
		var ops op.Ops
		for {
			e := w.Event()
			switch e := e.(type) {
			case app.DestroyEvent:
				os.Exit(0)
			case app.FrameEvent:
				gtx := app.NewContext(&ops, e)
				if demoScale > 0 {
					gtx.Metric = unit.Metric{PxPerDp: demoScale, PxPerSp: demoScale}
				}
				a.frame(gtx)
				e.Frame(gtx.Ops)
			}
		}
	}()
	// Animation ticker: redraws only while something moves.
	go func() {
		for {
			time.Sleep(33 * time.Millisecond)
			a.mu.Lock()
			anim := a.animatingLocked()
			w := a.win
			a.mu.Unlock()
			if anim && w != nil {
				w.Invalidate()
			}
		}
	}()
	app.Main()
}

// dropLoop receives file drops from the Windows message hook and hands them to
// the list. It runs on its own goroutine so the window thread never waits.
func (a *App) dropLoop() {
	for {
		paths := <-a.dropCh
		if len(paths) > 0 {
			a.addPaths(paths)
		}
	}
}
