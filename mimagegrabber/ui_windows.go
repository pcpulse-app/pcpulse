package main

import (
	"bytes"
	_ "embed"
	"fmt"
	"image"
	"image/color"
	_ "image/png"
	"math"
	"os"
	"strconv"
	"strings"
	"time"

	"gioui.org/app"
	"gioui.org/font"
	"gioui.org/font/gofont"
	"gioui.org/font/opentype"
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

//go:embed icon-256.png
var iconPNG []byte

var iconOp paint.ImageOp

func init() {
	if im, _, err := image.Decode(bytes.NewReader(iconPNG)); err == nil {
		iconOp = paint.NewImageOp(im)
	}
}

//go:embed Amiri-Regular.ttf
var amiriTTF []byte

var (
	colBG   = color.NRGBA{0, 0, 0, 255}
	colCard = color.NRGBA{20, 20, 20, 255}
	colRed  = color.NRGBA{230, 57, 70, 255}
	colDim  = color.NRGBA{154, 154, 154, 255}
	colTxt  = color.NRGBA{242, 242, 242, 255}
	colGrn  = color.NRGBA{57, 211, 83, 255}
	colAmb  = color.NRGBA{255, 176, 46, 255}
)

func fill(gtx layout.Context, c color.NRGBA) {
	defer clip.Rect{Max: gtx.Constraints.Max}.Push(gtx.Ops).Pop()
	paint.Fill(gtx.Ops, c)
}

func rrBg(gtx layout.Context, w layout.Widget, bg color.NRGBA, r int) layout.Dimensions {
	m := op.Record(gtx.Ops)
	dims := w(gtx)
	call := m.Stop()
	st := clip.UniformRRect(image.Rect(0, 0, dims.Size.X, dims.Size.Y), gtx.Dp(unit.Dp(r))).Push(gtx.Ops)
	paint.Fill(gtx.Ops, bg)
	st.Pop()
	call.Add(gtx.Ops)
	return dims
}

func card(gtx layout.Context, w layout.Widget) layout.Dimensions {
	return layout.Inset{Bottom: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return rrBg(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.UniformInset(unit.Dp(10)).Layout(gtx, w)
		}, colCard, 10)
	})
}

var btnAnim = map[*widget.Clickable]float32{}

func lerp(a, b color.NRGBA, t float32) color.NRGBA {
	f := func(x, y uint8) uint8 { return uint8(float32(x) + (float32(y)-float32(x))*t) }
	return color.NRGBA{f(a.R, b.R), f(a.G, b.G), f(a.B, b.B), 255}
}

func animColor(gtx layout.Context, b *widget.Clickable, base color.NRGBA) color.NRGBA {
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
	hov := lerp(base, color.NRGBA{255, 255, 255, 255}, 0.18)
	press := lerp(base, color.NRGBA{0, 0, 0, 255}, 0.25)
	if a <= 1 {
		return lerp(base, hov, a)
	}
	return lerp(hov, press, a-1)
}

func pillBtn(gtx layout.Context, th *material.Theme, b *widget.Clickable, label string, base color.NRGBA) layout.Dimensions {
	return b.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		pointer.CursorPointer.Add(gtx.Ops)
		m := op.Record(gtx.Ops)
		dims := layout.Inset{Top: unit.Dp(6), Bottom: unit.Dp(6), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			l := material.Body2(th, label)
			l.Color = color.NRGBA{255, 255, 255, 255}
			return l.Layout(gtx)
		})
		call := m.Stop()
		rr := clip.UniformRRect(image.Rect(0, 0, dims.Size.X, dims.Size.Y), dims.Size.Y/2).Push(gtx.Ops)
		paint.Fill(gtx.Ops, animColor(gtx, b, base))
		rr.Pop()
		call.Add(gtx.Ops)
		return dims
	})
}

var colGhost = color.NRGBA{58, 58, 58, 255}

func box(gtx layout.Context, th *material.Theme, ed *widget.Editor, hint string) layout.Dimensions {
	return rrBg(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(14), Right: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			e := material.Editor(th, ed, hint)
			e.Color = colTxt
			e.HintColor = color.NRGBA{110, 110, 110, 255}
			return e.Layout(gtx)
		})
	}, color.NRGBA{30, 30, 30, 255}, 22)
}

func runUI() {
	go func() {
		w := new(app.Window)
		w.Option(app.Title("M Image Grabber"), app.Size(unit.Dp(760), unit.Dp(800)), app.MinSize(unit.Dp(560), unit.Dp(520)))
		face, err := opentype.Parse(amiriTTF)
		if err != nil {
			os.Exit(1)
		}
		th := material.NewTheme()
		coll := append([]font.FontFace{}, gofont.Regular()...)
		coll = append(coll, font.FontFace{Font: font.Font{Typeface: "Amiri"}, Face: face})
		th.Shaper = text.NewShaper(text.WithCollection(coll))
		th.Palette.Bg = colBG
		th.Palette.Fg = colTxt
		th.Palette.ContrastBg = colRed
		th.Palette.ContrastFg = color.NRGBA{255, 255, 255, 255}

		a := &App{}
		wake := func() { w.Invalidate() }
		var ops op.Ops
		var urlEd, nameEd, folderEd, fromEd, toEd, langEd widget.Editor
		urlEd.SingleLine, nameEd.SingleLine, folderEd.SingleLine, fromEd.SingleLine, toEd.SingleLine, langEd.SingleLine = true, true, true, true, true, true
		folderEd.SetText(defaultDest())
		langEd.SetText("en")
		var pasteBtn, loadBtn, openBtn, rangeBtn, allBtn, noneBtn, dlBtn, applyBtn widget.Clickable
		var pdfChk, looseChk widget.Bool
		var list widget.List
		list.Axis = layout.Vertical

		checkUpdateAsync()
		go func() {
			for range time.Tick(6 * time.Hour) {
				checkUpdateAsync()
			}
		}()
		go func() {
			for range time.Tick(700 * time.Millisecond) {
				w.Invalidate()
			}
		}()

		for {
			switch e := w.Event().(type) {
			case app.DestroyEvent:
				os.Exit(0)
			case app.FrameEvent:
				gtx := app.NewContext(&ops, e)
				fill(gtx, colBG)

				LooseMode = looseChk.Value
				if pasteBtn.Clicked(gtx) {
					urlEd.SetText(strings.TrimSpace(getClipboardText()))
				}
				if loadBtn.Clicked(gtx) {
					a.load(urlEd.Text(), strings.TrimSpace(langEd.Text()), wake)
					go func() {
						for i := 0; i < 600; i++ {
							time.Sleep(200 * time.Millisecond)
							a.mu.Lock()
							ready := !a.loading
							s := a.series
							a.mu.Unlock()
							if ready {
								if s != nil {
									nameEd.SetText(s.Name)
								}
								wake()
								return
							}
						}
					}()
				}
				if openBtn.Clicked(gtx) {
					openFolder(strings.TrimSpace(folderEd.Text()))
				}
				if applyBtn.Clicked(gtx) {
					applyUpdateAsync()
				}
				a.mu.Lock()
				rows := append([]*Row{}, a.rows...)
				series := a.series
				busy, loading := a.busy, a.loading
				msg, summary := a.msg, a.summary
				oDone, oTotal, cDone, cTotal, cName := a.oDone, a.oTotal, a.cDone, a.cTotal, a.cName
				a.mu.Unlock()
				if rangeBtn.Clicked(gtx) && !busy {
					lo, hi := math.Inf(-1), math.Inf(1)
					if v, err := strconv.ParseFloat(strings.TrimSpace(fromEd.Text()), 64); err == nil {
						lo = v
					}
					if v, err := strconv.ParseFloat(strings.TrimSpace(toEd.Text()), 64); err == nil {
						hi = v
					}
					for _, r := range rows {
						r.Sel.Value = r.Ch.HasNum && r.Ch.Num >= lo && r.Ch.Num <= hi
					}
				}
				if allBtn.Clicked(gtx) && !busy {
					for _, r := range rows {
						r.Sel.Value = true
					}
				}
				if noneBtn.Clicked(gtx) && !busy {
					for _, r := range rows {
						r.Sel.Value = false
					}
				}
				if dlBtn.Clicked(gtx) {
					if busy {
						a.stop.Store(true)
					} else {
						a.start(strings.TrimSpace(folderEd.Text()), nameEd.Text(), pdfChk.Value, wake)
					}
				}

				updateState.Lock()
				applying := updateState.Applying
				updErr := updateState.Err
				updLatest := updateState.Latest
				updateState.Unlock()
				hasUpd := updateAvailable()

				body := func(t string, c color.NRGBA) layout.Widget {
					return func(gtx layout.Context) layout.Dimensions {
						l := material.Body2(th, t)
						l.Color = c
						return l.Layout(gtx)
					}
				}
				sp := func(h float32) layout.FlexChild { return layout.Rigid(layout.Spacer{Height: unit.Dp(h)}.Layout) }
				hsp := func(wd float32) layout.FlexChild { return layout.Rigid(layout.Spacer{Width: unit.Dp(wd)}.Layout) }

				kids := []layout.FlexChild{}
				// header
				kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							sz := gtx.Dp(44)
							gtx.Constraints = layout.Exact(image.Pt(sz, sz))
							return widget.Image{Src: iconOp, Fit: widget.Contain}.Layout(gtx)
						}),
						hsp(10),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							t := material.H5(th, "M Image Grabber")
							t.Color = colRed
							return t.Layout(gtx)
						}),
					)
				}), sp(8))
				if hasUpd || updErr != "" {
					kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return card(gtx, func(gtx layout.Context) layout.Dimensions {
							return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
								layout.Flexed(1, body(func() string {
									if updErr != "" {
										return updErr
									}
									if applying {
										return "Downloading and installing..."
									}
									return "New version v" + updLatest
								}(), colTxt)),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									if applying {
										return layout.Dimensions{}
									}
									return pillBtn(gtx, th, &applyBtn, "Update Now", colRed)
								}),
							)
						})
					}))
				}
				// link row
				kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
						layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
							return box(gtx, th, &urlEd, "Paste a page link (a chapter or a series), or a saved .html file path")
						}),
						hsp(8),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions { return pillBtn(gtx, th, &pasteBtn, "Paste", colGhost) }),
						hsp(8),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							lbl := "Load pages"
							if loading {
								lbl = "Loading..."
							}
							return pillBtn(gtx, th, &loadBtn, lbl, colRed)
						}),
					)
				}), sp(6))
				kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
						layout.Rigid(body("MangaDex language (only used for MangaDex links):", colDim)),
						hsp(8),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							gtx.Constraints.Max.X = gtx.Dp(70)
							gtx.Constraints.Min.X = gtx.Dp(70)
							return box(gtx, th, &langEd, "en")
						}),
					)
				}), sp(6))
				if msg != "" {
					c := colDim
					if strings.Contains(msg, "will not") || strings.Contains(msg, "Could not") || strings.Contains(msg, "error") {
						c = colAmb
					}
					kids = append(kids, layout.Rigid(body(msg, c)), sp(6))
				}

				if series == nil {
					kids = append(kids, layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return card(gtx, body("How it works:\n\n1. Paste a link to a chapter or to the series page and press Load pages.\n2. M Image Grabber lists the chapters it found. Pick all of them or a range.\n3. Press Download. Each chapter goes in its own folder, only the real page images, in reading order. Ads, icons, logos and thumbnails are left out.\n\nWorks with: sites that list chapters as links, lazy-loaded images, many WordPress reader sites, and MangaDex links (uses its public API).\nDoes not work with: sites behind a \"checking your browser\" page, sites that need a login or payment (locked chapters are skipped), or readers that draw pages with scripts.", colDim))
					}))
				} else {
					kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
							layout.Rigid(body("Folder name:", colDim)), hsp(8),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions { return box(gtx, th, &nameEd, "Name") }),
						)
					}), sp(6))
					kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
							layout.Rigid(body("Save in:", colDim)), hsp(8),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions { return box(gtx, th, &folderEd, "Folder") }), hsp(8),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions { return pillBtn(gtx, th, &openBtn, "Open folder", colGhost) }),
						)
					}), sp(6))
					kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
							layout.Rigid(body("From", colDim)), hsp(6),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								gtx.Constraints.Max.X = gtx.Dp(70)
								gtx.Constraints.Min.X = gtx.Dp(70)
								return box(gtx, th, &fromEd, "1")
							}), hsp(6),
							layout.Rigid(body("to", colDim)), hsp(6),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								gtx.Constraints.Max.X = gtx.Dp(70)
								gtx.Constraints.Min.X = gtx.Dp(70)
								return box(gtx, th, &toEd, "end")
							}), hsp(8),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return pillBtn(gtx, th, &rangeBtn, "Select range", colGhost)
							}), hsp(6),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions { return pillBtn(gtx, th, &allBtn, "All", colGhost) }), hsp(6),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions { return pillBtn(gtx, th, &noneBtn, "None", colGhost) }),
						)
					}), sp(4))
					kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
							layout.Rigid(material.CheckBox(th, &pdfChk, "Also make a PDF for each chapter").Layout), hsp(14),
							layout.Rigid(material.CheckBox(th, &looseChk, "Keep images from all folders").Layout),
						)
					}), sp(6))
					kids = append(kids, layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return material.List(th, &list).Layout(gtx, len(rows), func(gtx layout.Context, i int) layout.Dimensions {
							r := rows[i]
							label := r.Ch.Title
							if r.Ch.HasNum {
								label = "Ch. " + strconv.FormatFloat(r.Ch.Num, 'f', -1, 64) + "   " + strings.TrimSpace(strings.TrimPrefix(strings.TrimPrefix(label, "Chapter"), "chapter"))
							}
							if len(label) > 70 {
								label = label[:70]
							}
							a.mu.Lock()
							st, k := r.Status, r.Kind
							a.mu.Unlock()
							sc := colDim
							switch k {
							case 1:
								sc = colGrn
							case 2:
								sc = colAmb
							case 3:
								sc = colRed
							}
							return layout.Inset{Bottom: unit.Dp(4)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
								return rrBg(gtx, func(gtx layout.Context) layout.Dimensions {
									return layout.Inset{Left: unit.Dp(8), Right: unit.Dp(12), Top: unit.Dp(2), Bottom: unit.Dp(2)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
										return layout.Flex{Alignment: layout.Middle}.Layout(gtx,
											layout.Flexed(1, material.CheckBox(th, &r.Sel, label).Layout),
											layout.Rigid(body(st, sc)),
										)
									})
								}, colCard, 12)
							})
						})
					}), sp(8))
					// bottom: progress
					kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								if !busy && oTotal == 0 {
									return layout.Dimensions{}
								}
								p := float32(0)
								if oTotal > 0 {
									p = float32(oDone) / float32(oTotal)
									if cTotal > 0 && busy {
										p += float32(cDone) / float32(cTotal) / float32(oTotal)
									}
								}
								pb := material.ProgressBar(th, p)
								pb.Color = colRed
								pb.TrackColor = colCard
								return layout.Inset{Bottom: unit.Dp(6)}.Layout(gtx, pb.Layout)
							}),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								s := summary
								if busy {
									s = fmt.Sprintf("Chapter %d of %d  -  %s", oDone+1, oTotal, cName)
									if cTotal > 0 {
										s += fmt.Sprintf("  -  image %d of %d", cDone, cTotal)
									}
								}
								if s == "" {
									return layout.Dimensions{}
								}
								return layout.Inset{Bottom: unit.Dp(6)}.Layout(gtx, body(s, colTxt))
							}),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								lbl := "Download selected"
								base := colRed
								if busy {
									lbl = "Stop"
									base = colGhost
								}
								return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions { return pillBtn(gtx, th, &dlBtn, lbl, base) })
							}),
						)
					}), sp(6))
				}
				kids = append(kids, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					l := material.Caption(th, fmt.Sprintf("Designed by Mohamed Ibrahim © 2027   -   v%s   -   For personal use. Locked and paid content is skipped.", Version))
					l.Color = colDim
					l.Alignment = text.Middle
					return l.Layout(gtx)
				}))

				layout.UniformInset(unit.Dp(14)).Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical}.Layout(gtx, kids...)
				})
				e.Frame(gtx.Ops)
			}
		}
	}()
	app.Main()
}
