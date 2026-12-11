package main

import (
	"fmt"
	"os"
	"strconv"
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
	appName    = "M Rename"
	appTag     = "BATCH FILE RENAMER"
	appVersion = "1.0.1"

	UpdateRepo = "pcpulse-app/pcpulse"
	TagPrefix  = "mrename-windows-v"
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

	files    []FileItem
	filesGen int

	edName widget.Editor
	edFrom widget.Editor
	edTo   widget.Editor
	sepIdx int
	pad    bool
	autoTo bool
	mode   int

	planKey string
	plan    []PlanItem

	dialogOpen bool
	busy       bool
	frac       float32
	fracShown  float32
	step       string
	cancel     bool
	errText    string
	note       string

	result   *RenameResult
	resultAt time.Time
	undo     []RenameOp

	lastT     time.Time
	animUntil time.Time
	dropGlow  float32

	list layout.List

	clkAdd    widget.Clickable
	clkClear  widget.Clickable
	clkGo     widget.Clickable
	clkUndo   widget.Clickable
	clkFolder widget.Clickable
	clkUpd    widget.Clickable
	clkZone   widget.Clickable
	clkSep    [4]widget.Clickable
	clkMode   [2]widget.Clickable
	clkPad    widget.Clickable

	rowClk map[string]*widget.Clickable

	dropCh  chan []string
	pending []func()
}

func newApp() *App {
	a := &App{
		ico:       loadIconOp(),
		rowClk:    map[string]*widget.Clickable{},
		lastT:     time.Now(),
		dropCh:    make(chan []string, 64),
		list:      layout.List{Axis: layout.Vertical},
		pad:       true,
		autoTo:    true,
		mode:      modeText,
		animUntil: time.Now().Add(300 * time.Millisecond),
	}
	a.edName.SingleLine = true
	a.edFrom.SingleLine = true
	a.edTo.SingleLine = true
	a.edFrom.SetText("1")
	logf("M Rename %s started", appVersion)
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

// settings reads the mode and the fields, and says whether the rename can go.
// In text mode the numbers are not typed: they run from 1 to the number of
// files, so the name alone is enough. In numbers mode the two fields are the
// whole story and there is no name.
func (a *App) settings() Settings {
	s := Settings{Mode: a.mode, Sep: sepList[a.sepIdx], Pad: a.pad}
	if !s.numbersOnly() {
		s.Base = strings.TrimSpace(a.edName.Text())
		s.From = 1
		s.To = len(a.files)
		if s.To < 1 {
			s.To = 1
		}
		return s
	}
	fromT := strings.TrimSpace(a.edFrom.Text())
	toT := strings.TrimSpace(a.edTo.Text())
	from, err1 := strconv.Atoi(fromT)
	to, err2 := strconv.Atoi(toT)
	switch {
	case fromT == "" || toT == "":
		s.Bad = "type the numbers"
	case err1 != nil || err2 != nil:
		s.Bad = "the numbers must be numbers"
	case from < 0 || to < 0:
		s.Bad = "the numbers cannot be below zero"
	case to < from:
		s.Bad = "the last number is smaller than the first"
	}
	s.From, s.To = from, to
	return s
}

// planItems returns the plan for the current fields, and only rebuilds it when
// something that changes a name changed.
func (a *App) planItems() []PlanItem {
	s := a.settings()
	key := fmt.Sprintf("%d|%s|%s|%d|%d|%v|%d|%d", s.Mode, s.Base, s.Sep, s.From, s.To, s.Pad, len(a.files), a.filesGen)
	if key != a.planKey || a.plan == nil {
		a.plan = plan(a.files, s)
		a.planKey = key
	}
	return a.plan
}

// addPaths puts files at the end of the list and puts the list back in reading
// order. It must be called without the lock held.
func (a *App) addPaths(paths []string) {
	var add []FileItem
	seen := map[string]bool{}
	a.mu.Lock()
	for _, f := range a.files {
		seen[strings.ToLower(f.Path)] = true
	}
	a.mu.Unlock()
	skipped := 0
	for _, p := range paths {
		p = strings.TrimSpace(strings.Trim(p, "\x00"))
		if p == "" {
			continue
		}
		if !isAnyFile(p) {
			skipped++
			continue
		}
		if seen[strings.ToLower(p)] {
			continue
		}
		seen[strings.ToLower(p)] = true
		add = append(add, makeFileItem(p))
	}

	a.mu.Lock()
	a.files = append(a.files, add...)
	sortFiles(a.files)
	a.filesGen++
	a.result = nil
	a.errText = ""
	switch {
	case skipped > 0:
		a.note = fmt.Sprintf("%s skipped: not a file", plural(skipped, "item"))
	case len(add) > 0:
		a.note = ""
	}
	if len(add) > 0 {
		a.dropGlow = 1
		a.animUntil = time.Now().Add(700 * time.Millisecond)
	}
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
	a.filesGen++
	delete(a.rowClk, p)
	a.errText = ""
	a.mu.Unlock()
	a.invalidate()
}

func (a *App) clearAll() {
	a.mu.Lock()
	a.files = nil
	a.filesGen++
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
		paths, err := pickFiles()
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

// startRename renames the files in the background and keeps the list of what
// moved so the last rename can be undone.
func (a *App) startRename() {
	a.mu.Lock()
	if a.busy || len(a.files) == 0 {
		a.mu.Unlock()
		return
	}
	s := a.settings()
	if s.Bad != "" {
		a.errText = s.Bad
		a.mu.Unlock()
		a.invalidate()
		return
	}
	if !s.numbersOnly() && s.Base == "" {
		a.errText = "type the name you want first"
		a.mu.Unlock()
		a.invalidate()
		return
	}
	items := a.planItems()
	files := append([]FileItem{}, a.files...)
	items = append([]PlanItem{}, items...)
	n := 0
	for _, it := range items {
		if it.Skip == "" {
			n++
		}
	}
	if n == 0 {
		a.errText = "nothing to rename: no file has a number in the range"
		a.mu.Unlock()
		a.invalidate()
		return
	}
	a.busy = true
	a.cancel = false
	a.frac = 0
	a.step = "Renaming"
	a.errText = ""
	a.result = nil
	a.mu.Unlock()
	a.invalidate()

	go func() {
		res, stopped := runRename(files, items, func(done, total int) {
			a.mu.Lock()
			if total > 0 {
				a.frac = float32(done) / float32(total)
			}
			a.step = fmt.Sprintf("Renaming %d of %d", done, total)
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
		if len(res.Ops) > 0 {
			a.undo = res.Ops
		}
		logf("renamed %d, skipped %d, stopped=%v", res.Done, len(res.Skipped), stopped)
		a.files = nil
		a.filesGen++
		a.rowClk = map[string]*widget.Clickable{}
		a.result = res
		a.resultAt = time.Now()
		a.animUntil = time.Now().Add(900 * time.Millisecond)
		if stopped {
			a.note = "Stopped. The files already renamed keep their new names."
		} else if res.Done == 0 {
			a.errText = "No file was renamed: " + firstReason(res.Skipped)
		} else {
			a.note = ""
			a.errText = ""
		}
		a.mu.Unlock()
		a.invalidate()
	}()
}

// startUndo puts the names from the last rename back.
func (a *App) startUndo() {
	a.mu.Lock()
	if a.busy || len(a.undo) == 0 {
		a.mu.Unlock()
		return
	}
	ops := append([]RenameOp{}, a.undo...)
	a.busy = true
	a.frac = 0
	a.step = "Putting the old names back"
	a.result = nil
	a.errText = ""
	a.mu.Unlock()
	a.invalidate()
	go func() {
		n, skipped := runUndo(ops)
		a.mu.Lock()
		a.busy = false
		a.step = ""
		a.undo = nil
		logf("undo put back %d, skipped %d", n, len(skipped))
		if n == 0 {
			a.errText = "Could not put the old names back"
			if len(skipped) > 0 {
				a.errText = "Could not put the old names back: " + firstReason(skipped)
			}
		} else {
			a.note = fmt.Sprintf("Put back the old names of %s", plural(n, "file"))
			if len(skipped) > 0 {
				a.note = fmt.Sprintf("Put back %d, %d left as they were: %s", n, len(skipped), firstReason(skipped))
			}
		}
		a.animUntil = time.Now().Add(900 * time.Millisecond)
		a.mu.Unlock()
		a.invalidate()
	}()
}

// autoRange keeps the last number in step with the number of files until the
// user types a number of their own.
func (a *App) autoRange() {
	if !a.autoTo {
		return
	}
	n := len(a.files)
	if n == 0 {
		return
	}
	from, err := strconv.Atoi(strings.TrimSpace(a.edFrom.Text()))
	if err != nil {
		return
	}
	want := strconv.Itoa(from + n - 1)
	if strings.TrimSpace(a.edTo.Text()) != want {
		a.edTo.SetText(want)
	}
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
	a.autoRange()
	a.pending = a.pending[:0]
	a.layout(gtx)
	acts := append([]func(){}, a.pending...)
	a.mu.Unlock()
	for _, f := range acts {
		f()
	}
	if len(acts) > 0 {
		a.invalidate()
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
	// Files dropped on the program icon, or passed on the command line, are
	// added at start.
	if args := os.Args[1:]; len(args) > 0 {
		var paths []string
		for _, s := range args {
			if strings.HasPrefix(s, "--") {
				continue
			}
			paths = append(paths, s)
		}
		if len(paths) > 0 {
			go a.addPaths(paths)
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
			app.Size(unit.Dp(1100), unit.Dp(740)),
			app.MinSize(unit.Dp(900), unit.Dp(580)),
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
