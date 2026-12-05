package main

import (
	"bytes"
	_ "embed"
	"fmt"
	"gioui.org/io/system"
	"image"
	"image/color"
	_ "image/png"
	"math"
	"os"
	"path/filepath"
	"strings"
	"sync/atomic"
	"time"

	"gioui.org/app"
	"gioui.org/f32"
	"gioui.org/font/gofont"
	"gioui.org/io/pointer"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/op/clip"
	"gioui.org/op/paint"
	"gioui.org/text"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
)

//go:embed logo.png
var logoPNG []byte

var logoOp paint.ImageOp
var logoAspect float32 = 1

func init() {
	if im, _, err := image.Decode(bytes.NewReader(logoPNG)); err == nil {
		logoOp = paint.NewImageOp(im)
		logoAspect = float32(im.Bounds().Dy()) / float32(im.Bounds().Dx())
	}
}

//go:embed icon-256.png
var iconPNG []byte

var iconOp paint.ImageOp

func init() {
	if im, _, err := image.Decode(bytes.NewReader(iconPNG)); err == nil {
		iconOp = paint.NewImageOp(im)
	}
}

var (
	colBG   = color.NRGBA{0, 0, 0, 255}
	colCard = color.NRGBA{20, 20, 20, 255}
	colRed  = color.NRGBA{148, 0, 0, 255} // exactly the red of the M Recorder logo
	colDim  = color.NRGBA{154, 154, 154, 255}
	colTxt  = color.NRGBA{242, 242, 242, 255}
	colGrn  = color.NRGBA{57, 211, 83, 255}
)

type histBtn struct {
	id  string
	btn widget.Clickable
}

func fill(gtx layout.Context, c color.NRGBA) {
	paint.Fill(gtx.Ops, c)
}

func card(gtx layout.Context, w layout.Widget) layout.Dimensions {
	return layout.Inset{Bottom: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		m := op.Record(gtx.Ops)
		dims := layout.UniformInset(unit.Dp(10)).Layout(gtx, w)
		call := m.Stop()
		rr := gtx.Dp(10)
		st := clip.UniformRRect(
			image.Rect(0, 0, dims.Size.X, dims.Size.Y), rr).Push(gtx.Ops)
		paint.Fill(gtx.Ops, colCard)
		st.Pop()
		call.Add(gtx.Ops)
		return dims
	})
}

func strokePts(ops *op.Ops, w float32, c color.NRGBA, pts ...f32.Point) {
	var p clip.Path
	p.Begin(ops)
	p.MoveTo(pts[0])
	for _, q := range pts[1:] {
		p.LineTo(q)
	}
	st := clip.Stroke{Path: p.End(), Width: w}.Op().Push(ops)
	paint.Fill(ops, c)
	st.Pop()
}

var btnAnim = map[*widget.Clickable]float32{}

func animColor(gtx layout.Context, b *widget.Clickable) color.NRGBA {
	var target float32
	if b.Hovered() {
		target = 1
	}
	if b.Pressed() {
		target = 2
	}
	a := btnAnim[b]
	a += (target - a) * 0.3
	if math.Abs(float64(target-a)) > 0.01 {
		gtx.Execute(op.InvalidateCmd{})
	} else {
		a = target
	}
	btnAnim[b] = a
	base := colRed
	hov := color.NRGBA{178, 16, 16, 255}
	press := color.NRGBA{108, 0, 0, 255}
	if a <= 1 {
		return lerp(base, hov, a)
	}
	return lerp(hov, press, a-1)
}

func pillBtn(gtx layout.Context, th *material.Theme, b *widget.Clickable, label string) layout.Dimensions {
	return b.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		pointer.CursorPointer.Add(gtx.Ops)
		m := op.Record(gtx.Ops)
		dims := layout.Inset{Top: unit.Dp(5), Bottom: unit.Dp(5), Left: unit.Dp(14), Right: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			l := material.Body2(th, label)
			l.Color = color.NRGBA{255, 255, 255, 255}
			return l.Layout(gtx)
		})
		call := m.Stop()
		rr := clip.UniformRRect(image.Rect(0, 0, dims.Size.X, dims.Size.Y), dims.Size.Y/2).Push(gtx.Ops)
		paint.Fill(gtx.Ops, animColor(gtx, b))
		rr.Pop()
		call.Add(gtx.Ops)
		return dims
	})
}

func iconBtn(gtx layout.Context, b *widget.Clickable, bg color.NRGBA, draw func(size float32)) layout.Dimensions {
	return b.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		pointer.CursorPointer.Add(gtx.Ops)
		if bg.A == 0 {
			bg = animColor(gtx, b)
		}
		size := gtx.Dp(36)
		rr := clip.UniformRRect(image.Rect(0, 0, size, size), size/2).Push(gtx.Ops)
		paint.Fill(gtx.Ops, bg)
		rr.Pop()
		draw(float32(size))
		return layout.Dimensions{Size: image.Pt(size, size)}
	})
}

func drawX(ops *op.Ops, size float32, c color.NRGBA) {
	m := size * 0.32
	strokePts(ops, size*0.08, c, f32.Pt(m, m), f32.Pt(size-m, size-m))
	strokePts(ops, size*0.08, c, f32.Pt(size-m, m), f32.Pt(m, size-m))
}

func drawCopy(ops *op.Ops, size float32, c color.NRGBA) {
	u := size / 36
	w := 2 * u
	r1 := clip.UniformRRect(image.Rect(int(13*u), int(8*u), int(26*u), int(24*u)), int(3*u))
	st := clip.Stroke{Path: r1.Path(ops), Width: w}.Op().Push(ops)
	paint.Fill(ops, c)
	st.Pop()
	strokePts(ops, w, c, f32.Pt(10*u, 12*u), f32.Pt(10*u, 28*u), f32.Pt(21*u, 28*u))
}

func drawCheck(ops *op.Ops, size float32, c color.NRGBA, k float32) {
	u := size / 36 * k
	o := size / 2
	strokePts(ops, 3*size/36, c,
		f32.Pt(o-8*u, o+0*u), f32.Pt(o-2*u, o+6*u), f32.Pt(o+9*u, o-6*u))
}

func lerp(a, b color.NRGBA, t float32) color.NRGBA {
	f := func(x, y uint8) uint8 { return uint8(float32(x) + (float32(y)-float32(x))*t) }
	return color.NRGBA{f(a.R, b.R), f(a.G, b.G), f(a.B, b.B), 255}
}

var _ = math.Pi
var _ = f32.Point{}
var _ = pointer.CursorPointer

var (
	hotkeyCh     = make(chan struct{}, 1)
	wantMinimize int32
)

func ghostPill(gtx layout.Context, th *material.Theme, b *widget.Clickable, label string, on bool) layout.Dimensions {
	return b.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		pointer.CursorPointer.Add(gtx.Ops)
		m := op.Record(gtx.Ops)
		dims := layout.Inset{Top: unit.Dp(7), Bottom: unit.Dp(7), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			l := material.Body2(th, label)
			l.Color = colTxt
			if !on {
				l.Color = colDim
			}
			return l.Layout(gtx)
		})
		call := m.Stop()
		bg := colCard
		if b.Hovered() {
			bg = color.NRGBA{34, 34, 34, 255}
		}
		if b.Pressed() {
			bg = color.NRGBA{50, 50, 50, 255}
		}
		rr := clip.UniformRRect(image.Rect(0, 0, dims.Size.X, dims.Size.Y), dims.Size.Y/2)
		st := rr.Push(gtx.Ops)
		paint.Fill(gtx.Ops, bg)
		st.Pop()
		edge := colDim
		if on {
			edge = colRed
		}
		paint.FillShape(gtx.Ops, edge, clip.Stroke{Path: rr.Path(gtx.Ops), Width: float32(gtx.Dp(1.5))}.Op())
		call.Add(gtx.Ops)
		return dims
	})
}

func toggleRecording() {
	if rec.Running {
		go rec.Stop()
		return
	}
	go func() {
		ff, err := ensureFFmpeg()
		if err != nil {
			rec.mu.Lock()
			rec.Err = err.Error()
			rec.mu.Unlock()
			return
		}
		cfgMu.Lock()
		wantSound, wantMic := cfg.Sound, cfg.Mic != ""
		first, fps := cfg.Grab, cfg.FPS
		cfgMu.Unlock()
		o := Options{FPS: fps, Out: newOutPath()}
		var tried []string
		lastErr := ""
		type variant struct{ sound, mic bool }
		variants := []variant{{wantSound, wantMic}}
		if wantSound && wantMic {
			variants = append(variants, variant{false, true}, variant{true, false})
		}
		if wantSound || wantMic {
			variants = append(variants, variant{false, false})
		}
		for i := 0; i < grabCount; i++ {
			g := (first + i) % grabCount
			o.Grab = g
			for _, v := range variants {
				o.Sound, o.MicIn, o.OnExit, o.StopAudio, o.LogExtra = nil, nil, nil, nil, nil
				var caps []*Capture
				var notes []string
				if v.sound {
					args, c, err := startCapture("PC sound", true)
					if err != nil {
						notes = append(notes, "PC sound was not recorded: "+err.Error())
					} else {
						o.Sound = args
						caps = append(caps, c)
					}
				}
				if v.mic {
					args, c, err := startCapture("Microphone", false)
					if err != nil {
						notes = append(notes, "Microphone was not recorded: "+err.Error())
					} else {
						o.MicIn = args
						caps = append(caps, c)
					}
				}
				if wantSound && !v.sound && len(notes) == 0 {
					notes = append(notes, "PC sound was not recorded (the recorder could not start with it)")
				}
				if wantMic && !v.mic && len(notes) == 0 {
					notes = append(notes, "Microphone was not recorded (the recorder could not start with it)")
				}
				o.OnExit = func() {
					for _, c := range caps {
						c.Close()
					}
					for _, c := range caps {
						c.Wait()
					}
				}
				o.StopAudio = func() {
					for _, c := range caps {
						c.Close()
					}
				}
				o.LogExtra = func() string {
					var s []string
					for _, c := range caps {
						s = append(s, c.Stats())
					}
					if len(s) == 0 {
						s = append(s, "no audio inputs")
					}
					return strings.Join(s, "\n")
				}
				if err := rec.Start(ff, o); err != nil {
					o.OnExit()
					return
				}
				// a capture setup that cannot open exits within a moment: then try the next one
				alive := true
				for k := 0; k < 25; k++ {
					time.Sleep(100 * time.Millisecond)
					if !rec.IsRunning() {
						alive = false
						break
					}
				}
				if alive {
					if g != first {
						cfgMu.Lock()
						cfg.Grab = g
						cfgMu.Unlock()
						saveConfig()
					}
					rec.mu.Lock()
					rec.Err = strings.Join(notes, " ")
					rec.mu.Unlock()
					atomic.StoreInt32(&wantMinimize, 1)
					return
				}
				rec.mu.Lock()
				lastErr = rec.Err
				rec.mu.Unlock()
			}
			tried = append(tried, grabName(g))
		}
		rec.mu.Lock()
		rec.Err = lastErr + " (tried: " + strings.Join(tried, ", ") + "; details in " + logPath() + ")"
		rec.mu.Unlock()
	}()
}

func runUI() {
	go func() {
		w := new(app.Window)
		w.Option(app.Title("M Recorder"), app.Size(unit.Dp(440), unit.Dp(760)), app.MinSize(unit.Dp(360), unit.Dp(640)))
		th := material.NewTheme()
		th.Shaper = text.NewShaper(text.WithCollection(gofont.Regular()))
		th.Palette.Bg = colBG
		th.Palette.Fg = colTxt
		th.Palette.ContrastBg = colRed
		th.Palette.ContrastFg = color.NRGBA{255, 255, 255, 255}

		var ops op.Ops
		var recBtn, fpsBtn, micBtn, soundBtn, openBtn, changeBtn, updBtn, applyBtn widget.Clickable

		go func() {
			if _, err := ensureFFmpeg(); err != nil {
				rec.mu.Lock()
				rec.Err = err.Error()
				rec.mu.Unlock()
			}
			w.Invalidate()
		}()

		// the window appears a moment after start, so keep trying until it exists
		go func() {
			for i := 0; i < 60; i++ {
				if setAppIcon() {
					return
				}
				time.Sleep(250 * time.Millisecond)
			}
		}()

		checkUpdateAsync()
		go func() {
			for range time.Tick(6 * time.Hour) {
				checkUpdateAsync()
			}
		}()
		go func() {
			for range time.Tick(500 * time.Millisecond) {
				w.Invalidate()
			}
		}()
		go func() {
			for range hotkeyCh {
				toggleRecording()
				w.Invalidate()
			}
		}()

		small := func(s string, c color.NRGBA) layout.Widget {
			return func(gtx layout.Context) layout.Dimensions {
				l := material.Caption(th, s)
				l.Color = c
				return l.Layout(gtx)
			}
		}
		centered := func(s string, c color.NRGBA) layout.Widget {
			return func(gtx layout.Context) layout.Dimensions {
				l := material.Caption(th, s)
				l.Color = c
				l.Alignment = text.Middle
				return l.Layout(gtx)
			}
		}
		gap := func(h float32) layout.FlexChild {
			return layout.Rigid(layout.Spacer{Height: unit.Dp(h)}.Layout)
		}

		for {
			switch e := w.Event().(type) {
			case app.DestroyEvent:
				rec.Stop()
				os.Exit(0)
			case app.FrameEvent:
				gtx := app.NewContext(&ops, e)
				fill(gtx, colBG)
				if atomic.CompareAndSwapInt32(&wantMinimize, 1, 0) {
					w.Perform(system.ActionMinimize)
				}

				if recBtn.Clicked(gtx) {
					toggleRecording()
				}
				if fpsBtn.Clicked(gtx) && !rec.Running {
					cfgMu.Lock()
					if cfg.FPS == 30 {
						cfg.FPS = 60
					} else {
						cfg.FPS = 30
					}
					cfgMu.Unlock()
					saveConfig()
				}
				if micBtn.Clicked(gtx) && !rec.Running {
					// the microphone is always the Windows default input device; no device list to pick from
					cfgMu.Lock()
					if cfg.Mic == "" {
						cfg.Mic = micDefault
					} else {
						cfg.Mic = ""
					}
					cfgMu.Unlock()
					saveConfig()
				}
				if soundBtn.Clicked(gtx) && !rec.Running {
					cfgMu.Lock()
					cfg.Sound = !cfg.Sound
					cfgMu.Unlock()
					saveConfig()
				}
				if changeBtn.Clicked(gtx) && !rec.Running {
					go func() {
						if p := pickFolder(saveDir()); p != "" {
							cfgMu.Lock()
							cfg.Dir = p
							cfgMu.Unlock()
							saveConfig()
							w.Invalidate()
						}
					}()
				}
				if openBtn.Clicked(gtx) {
					openFolder(saveDir())
				}
				if applyBtn.Clicked(gtx) {
					applyUpdateAsync()
				}
				if updBtn.Clicked(gtx) {
					checkUpdateAsync()
				}

				cfgMu.Lock()
				fps, micOn, snd := cfg.FPS, cfg.Mic != "", cfg.Sound
				cfgMu.Unlock()
				rec.mu.Lock()
				running, errTxt, saved := rec.Running, rec.Err, rec.Saved
				rec.mu.Unlock()
				el := rec.Elapsed()

				latest, hasUpd := updateAvailable()
				updateState.Lock()
				applying, updErr, checking := updateState.Applying, updateState.Err, updateState.Checking
				updateState.Unlock()

				layout.UniformInset(unit.Dp(16)).Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
								layout.Flexed(1, layout.Spacer{}.Layout),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									wpx := gtx.Dp(unit.Dp(80))
									hpx := int(float32(wpx) * logoAspect)
									gtx.Constraints = layout.Exact(image.Pt(wpx, hpx))
									return widget.Image{Src: logoOp, Fit: widget.Contain}.Layout(gtx)
								}),
								layout.Flexed(1, layout.Spacer{}.Layout),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return pillBtn(gtx, th, &updBtn, "Updates")
								}),
							)
						}),
						gap(14),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							if !hasUpd && !applying && updErr == "" {
								return layout.Dimensions{}
							}
							return card(gtx, func(gtx layout.Context) layout.Dimensions {
								msg := "Update available: v" + latest
								if applying {
									msg = "Downloading the update, the app restarts when it is done"
								}
								if updErr != "" {
									msg = updErr
								}
								return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
									layout.Flexed(1, small(msg, colTxt)),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										if !hasUpd || applying {
											return layout.Dimensions{}
										}
										return pillBtn(gtx, th, &applyBtn, "Update Now")
									}),
								)
							})
						}),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return card(gtx, func(gtx layout.Context) layout.Dimensions {
								return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
									gap(10),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										s, c := "Ready", colDim
										if running {
											s, c = "Recording", colRed
										}
										l := material.Body1(th, s)
										l.Color = c
										l.Alignment = text.Middle
										return layout.Center.Layout(gtx, l.Layout)
									}),
									gap(4),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										l := material.H3(th, fmtDur(el))
										l.Color = colTxt
										if running {
											l.Color = colRed
										}
										return layout.Center.Layout(gtx, l.Layout)
									}),
									gap(14),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										lbl := "Start recording"
										if running {
											lbl = "Stop"
										}
										return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
											return pillBtn(gtx, th, &recBtn, lbl)
										})
									}),
									gap(10),
									layout.Rigid(centered("F9 starts and stops from anywhere. The window minimizes while recording.", colDim)),
									gap(6),
								)
							})
						}),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return card(gtx, func(gtx layout.Context) layout.Dimensions {
								micLbl := "Microphone: Off"
								if micOn {
									micLbl = "Microphone: On (Windows default)"
								}
								sndLbl, sndOn := "PC sound: Off", snd
								if snd {
									sndLbl = "PC sound: On"
								}
								return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
									layout.Rigid(small("Options", colDim)),
									gap(8),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										return ghostPill(gtx, th, &fpsBtn, fmt.Sprintf("Smoothness: %d FPS", fps), true)
									}),
									gap(8),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										return ghostPill(gtx, th, &micBtn, micLbl, micOn)
									}),
									gap(8),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										return ghostPill(gtx, th, &soundBtn, sndLbl, sndOn)
									}),
								)
							})
						}),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return card(gtx, func(gtx layout.Context) layout.Dimensions {
								last := "No recording yet"
								if saved != "" {
									last = "Saved: " + filepath.Base(saved)
								}
								if errTxt != "" {
									last = errTxt
								}
								lc := colDim
								if errTxt != "" {
									lc = colRed
								}
								return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
									layout.Rigid(small("Saved to: "+saveDir(), colDim)),
									gap(4),
									layout.Rigid(small(last, lc)),
									gap(8),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
											layout.Rigid(func(gtx layout.Context) layout.Dimensions {
												return pillBtn(gtx, th, &changeBtn, "Change folder")
											}),
											layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
											layout.Rigid(func(gtx layout.Context) layout.Dimensions {
												return ghostPill(gtx, th, &openBtn, "Open folder", true)
											}),
										)
									}),
								)
							})
						}),
						layout.Flexed(1, layout.Spacer{}.Layout),
						layout.Rigid(centered("Designed by Mohamed Ibrahim © 2027", colDim)),
						layout.Rigid(centered("Version "+Version, colDim)),
					)
				})
				_ = checking
				e.Frame(gtx.Ops)
			}
		}
	}()
	app.Main()
}
