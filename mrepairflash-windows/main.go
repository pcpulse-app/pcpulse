package main

import (
	"fmt"
	"os"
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
	appName    = "M Repair Flash"
	appVersion = "1.0.0"
)

// setupDemo is set by the preview build so the interface can be captured in
// every state; it is nil in the Windows build.
var setupDemo func(*App)

type LogEntry struct {
	At   time.Time
	Kind string // info, ok, warn, err
	Text string
}

type Confirm struct {
	Title  string
	Body   string
	Action func()
}

type App struct {
	th  *material.Theme
	b   Backend
	win *app.Window
	ico paint.ImageOp

	mu sync.Mutex

	tab      int
	drives   []Drive
	selected int
	logs     []LogEntry
	admin    bool
	errText  string

	tabPos    float32
	fracShown float32
	lastT     time.Time
	animUntil time.Time
	resultAt  time.Time

	busy       bool
	busyStep   string
	busyDetail string
	frac       float32
	live       VerifyProgress

	lastVerify *VerifyResult
	lastRepair *RepairResult
	lastCheck  *CheckResult

	repFS      int
	repQuick   bool
	repClearWP bool
	repRebuild bool
	repVerify  bool
	verMode    int

	confirm *Confirm

	clkTab       [5]widget.Clickable
	clkRefresh   widget.Clickable
	clkAdmin     widget.Clickable
	clkRepairGo  widget.Clickable
	clkCheckGo   widget.Clickable
	clkTestGo    widget.Clickable
	clkStartRep  widget.Clickable
	clkStartVer  widget.Clickable
	clkFS        [3]widget.Clickable
	clkQuick     widget.Clickable
	clkFull      widget.Clickable
	clkClearWP   widget.Clickable
	clkRebuild   widget.Clickable
	clkRepVerify widget.Clickable
	clkVerFast   widget.Clickable
	clkVerFull   widget.Clickable
	clkConfirmY  widget.Clickable
	clkConfirmN  widget.Clickable

	rowClk  map[int]*widget.Clickable
	logList layout.List

	pending []func()
}

func newApp() *App {
	a := &App{
		b:          newBackend(),
		ico:        loadIconOp(),
		repQuick:   true,
		repClearWP: true,
		repRebuild: true,
		repVerify:  true,
		rowClk:     map[int]*widget.Clickable{},
		logList:    layout.List{Axis: layout.Vertical},
		lastT:      time.Now(),
	}
	a.th = material.NewTheme()
	a.th.Shaper = text.NewShaper(text.WithCollection(fontCollection()))
	a.admin = a.b.Admin()
	a.logf("info", "M Repair Flash "+appVersion+" started")
	if setupDemo != nil {
		setupDemo(a)
	}
	a.refresh()
	return a
}

func (a *App) row(phys int) *widget.Clickable {
	c, ok := a.rowClk[phys]
	if !ok {
		c = &widget.Clickable{}
		a.rowClk[phys] = c
	}
	return c
}

func (a *App) invalidate() {
	if a.win != nil {
		a.win.Invalidate()
	}
}

func (a *App) logf(kind, s string) {
	a.mu.Lock()
	defer a.mu.Unlock()
	a.logs = append(a.logs, LogEntry{At: time.Now(), Kind: kind, Text: s})
	if len(a.logs) > 300 {
		a.logs = a.logs[len(a.logs)-300:]
	}
}

func (a *App) refresh() {
	ds, err := a.b.List()
	a.mu.Lock()
	defer a.mu.Unlock()
	if err != nil {
		a.errText = err.Error()
		return
	}
	a.errText = ""
	prev := map[int]Drive{}
	for _, d := range a.drives {
		prev[d.Phys] = d
	}
	for i := range ds {
		if p, ok := prev[ds[i].Phys]; ok {
			ds[i].Real = p.Real
			ds[i].BadBlocks = p.BadBlocks
			ds[i].Tested = p.Tested
		}
	}
	keep := -1
	if a.selected >= 0 && a.selected < len(a.drives) {
		keep = a.drives[a.selected].Phys
	}
	a.drives = ds
	if keep >= 0 {
		for i := range ds {
			if ds[i].Phys == keep {
				a.selected = i
			}
		}
	}
	if a.selected >= len(ds) {
		a.selected = 0
	}
	n := len(ds)
	a.logs = append(a.logs, LogEntry{At: time.Now(), Kind: "info", Text: fmt.Sprintf("%d removable drive(s) found", n)})
	if len(a.logs) > 300 {
		a.logs = a.logs[len(a.logs)-300:]
	}
}

// selDriveLocked must only be called with the lock held (or from the frame).
func (a *App) selDriveLocked() *Drive {
	if a.selected < 0 || a.selected >= len(a.drives) {
		return nil
	}
	d := a.drives[a.selected]
	return &d
}

func (a *App) selDrive() *Drive {
	a.mu.Lock()
	defer a.mu.Unlock()
	return a.selDriveLocked()
}

func (a *App) verifyModeName() string {
	if a.verMode == 1 {
		return "full"
	}
	return "fast"
}

func (a *App) fsName() string {
	return []string{"FAT32", "exFAT", "NTFS"}[a.repFS]
}

// startRepair runs the destructive rebuild in the background.
func (a *App) startRepair() {
	d := a.selDrive()
	if d == nil {
		return
	}
	opts := RepairOptions{
		FS:          a.fsName(),
		Quick:       a.repQuick,
		ClearWP:     a.repClearWP,
		Rebuild:     a.repRebuild,
		VerifyAfter: a.repVerify,
		VerifyMode:  a.verifyModeName(),
	}
	a.mu.Lock()
	a.busy = true
	a.busyStep = "Starting"
	a.busyDetail = "Preparing the drive"
	a.frac = 0
	a.errText = ""
	a.lastRepair = nil
	a.mu.Unlock()
	a.logf("info", fmt.Sprintf("Repair started on %s (%s), format %s", d.Letter(), sizeText(d.Reported), opts.FS))
	a.invalidate()
	go func() {
		res, err := a.b.Repair(*d, opts, func(p RepairProgress) {
			a.mu.Lock()
			a.busyStep = p.Step
			a.busyDetail = p.Detail
			if p.Frac >= 0 {
				a.frac = p.Frac
			}
			a.mu.Unlock()
			a.invalidate()
		})
		a.mu.Lock()
		a.busy = false
		a.frac = 0
		if err != nil {
			a.errText = err.Error()
			a.mu.Unlock()
			a.logf("err", "Repair failed: "+err.Error())
			a.invalidate()
			a.refresh()
			a.invalidate()
			return
		}
		a.lastRepair = &res
		a.lastCheck = nil
		a.resultAt = time.Now()
		a.animUntil = time.Now().Add(900 * time.Millisecond)
		a.mu.Unlock()
		a.logf("ok", fmt.Sprintf("Repair finished on %s: now %s, %s", res.Final.Letter(), res.Final.FS, sizeText(res.Final.Reported)))
		if res.Verify != nil {
			a.mu.Lock()
			a.lastVerify = res.Verify
			a.resultAt = time.Now()
			a.mu.Unlock()
			a.logf("info", "Capacity test: "+verifyVerdict(*res.Verify))
		}
		a.refresh()
		a.invalidate()
	}()
}

// startVerify writes the pattern and reads it back.
func (a *App) startVerify() {
	d := a.selDrive()
	if d == nil {
		return
	}
	mode := a.verifyModeName()
	a.mu.Lock()
	a.busy = true
	a.busyStep = "Testing the drive"
	a.busyDetail = "Writing the test pattern"
	a.frac = 0
	a.errText = ""
	a.lastVerify = nil
	a.mu.Unlock()
	a.logf("info", fmt.Sprintf("Capacity test started on %s, %s mode", d.Letter(), mode))
	a.invalidate()
	go func() {
		res, err := a.b.Verify(*d, VerifyOptions{Mode: mode}, func(p VerifyProgress) {
			a.mu.Lock()
			a.live = p
			a.busyStep = "Testing the drive"
			a.busyDetail = p.Phase
			a.frac = p.Frac
			a.mu.Unlock()
			a.invalidate()
		})
		a.mu.Lock()
		a.busy = false
		a.frac = 0
		if err != nil {
			a.errText = err.Error()
			a.mu.Unlock()
			a.logf("err", "Capacity test failed: "+err.Error())
			a.invalidate()
			return
		}
		a.lastVerify = &res
		a.resultAt = time.Now()
		a.animUntil = time.Now().Add(900 * time.Millisecond)
		a.mu.Unlock()
		a.logf("ok", "Capacity test: "+verifyVerdict(res))
		a.refresh()
		a.invalidate()
	}()
}

// startCheck runs the non-destructive filesystem check.
func (a *App) startCheck() {
	d := a.selDrive()
	if d == nil {
		return
	}
	a.mu.Lock()
	a.busy = true
	a.busyStep = "Checking the filesystem"
	a.busyDetail = "Running the Windows filesystem check on " + d.Letter()
	a.frac = -1
	a.errText = ""
	a.lastCheck = nil
	a.mu.Unlock()
	a.logf("info", "Filesystem check started on "+d.Letter())
	a.invalidate()
	go func() {
		res, err := a.b.Check(*d, func(p RepairProgress) {
			a.mu.Lock()
			a.busyStep = p.Step
			a.busyDetail = p.Detail
			a.mu.Unlock()
			a.invalidate()
		})
		a.mu.Lock()
		a.busy = false
		a.frac = 0
		if err != nil {
			a.errText = err.Error()
			a.mu.Unlock()
			a.logf("err", "Filesystem check: "+err.Error())
			a.invalidate()
			return
		}
		a.lastCheck = &res
		a.resultAt = time.Now()
		a.animUntil = time.Now().Add(900 * time.Millisecond)
		a.mu.Unlock()
		switch {
		case res.Err != "":
			a.logf("warn", "Filesystem check could not run: "+res.Err)
		case res.Fixed:
			a.logf("ok", "Filesystem check repaired the filesystem on "+d.Letter())
		case res.OK:
			a.logf("ok", "Filesystem check found no errors on "+d.Letter())
		default:
			a.logf("warn", "Filesystem check reported problems on "+d.Letter())
		}
		a.refresh()
		a.invalidate()
	}()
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

// animStep advances the interface animations by one frame.
func (a *App) animStep() {
	now := time.Now()
	dt := now.Sub(a.lastT).Seconds()
	a.lastT = now
	if dt <= 0 || dt > 0.25 {
		dt = 0.033
	}
	d := float32(a.tab) - a.tabPos
	a.tabPos += d * float32(minf(1, dt*13))
	if absf(d) < 0.002 {
		a.tabPos = float32(a.tab)
	}
	target := a.frac
	if !a.busy {
		target = 0
	}
	dd := target - a.fracShown
	a.fracShown += dd * float32(minf(1, dt*7))
	if absf(dd) < 0.002 {
		a.fracShown = target
	}
}

func (a *App) animatingLocked() bool {
	if a.busy {
		return true
	}
	if absf(a.tabPos-float32(a.tab)) > 0.003 {
		return true
	}
	if absf(a.fracShown-a.frac) > 0.003 {
		return true
	}
	return time.Now().Before(a.animUntil)
}

func (a *App) frame(gtx layout.Context) {
	a.mu.Lock()
	a.animStep()
	a.pending = a.pending[:0]
	a.layout(gtx)
	acts := append([]func(){}, a.pending...)
	a.mu.Unlock()
	for _, f := range acts {
		f()
	}
}

func (a *App) later(f func()) {
	a.pending = append(a.pending, f)
}

func main() {
	a := newApp()
	go func() {
		w := new(app.Window)
		a.win = w
		w.Option(
			app.Title(appName),
			app.Size(unit.Dp(1240), unit.Dp(820)),
			app.MinSize(unit.Dp(1000), unit.Dp(680)),
		)
		var ops op.Ops
		for {
			e := w.Event()
			switch e := e.(type) {
			case app.DestroyEvent:
				os.Exit(0)
			case app.FrameEvent:
				gtx := app.NewContext(&ops, e)
				a.frame(gtx)
				e.Frame(gtx.Ops)
			}
		}
	}()
	// Animation ticker: it only redraws while something is actually moving, so
	// an idle window costs nothing.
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
