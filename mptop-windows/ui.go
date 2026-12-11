package main

import (
	"fmt"
	"image"
	"image/color"
	"strings"
	"time"

	"gioui.org/font"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/op/clip"
	"gioui.org/op/paint"
	"gioui.org/text"
	"gioui.org/unit"
	"gioui.org/widget"
)

func (a *App) layout(gtx layout.Context) {
	// Pictures dropped on the window arrive on a channel; they are added after
	// the frame so file reading never blocks drawing.
	for {
		select {
		case paths := <-a.dropCh:
			p := paths
			a.later(func() { a.addPaths(p) })
			continue
		default:
		}
		break
	}
	paintBG(gtx)
	layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(a.header),
		layout.Flexed(1, a.body),
		layout.Rigid(a.footer),
	)
}

func paintBG(gtx layout.Context) {
	fillRect(gtx, image.Rectangle{Max: gtx.Constraints.Max}, colBG)
}

func (a *App) header(gtx layout.Context) layout.Dimensions {
	h := gtx.Dp(unit.Dp(78))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	fillRect(gtx, image.Rect(0, h-1, w, h), colLine)

	latest, has := updateAvailable()
	if a.clkUpd.Clicked(gtx) {
		a.later(func() {
			if has {
				applyUpdateAsync()
			} else {
				checkUpdateAsync()
			}
			a.invalidate()
		})
	}
	label := "Check for update"
	kind := bGhost
	if has {
		label = "Update to " + latest
		kind = bPrimary
	}
	status := updateStatusText()
	n := len(a.files)

	pad := gtx.Dp(unit.Dp(26))
	avail := w - 2*pad
	// One row, centred in the header. Stack clears the minimum constraint, so
	// every label keeps its own height; nothing is stretched to the header box
	// and painted against its top edge.
	layout.Stack{Alignment: layout.W}.Layout(gtx,
		layout.Stacked(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints = layout.Constraints{Max: image.Pt(avail, h)}
			op.Offset(image.Pt(pad, 0)).Add(gtx.Ops)
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					sz := gtx.Dp(unit.Dp(44))
					gtx.Constraints = layout.Exact(image.Pt(sz, sz))
					return widgetImage(a.ico).Layout(gtx)
				}),
				layout.Rigid(layout.Spacer{Width: unit.Dp(14)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, appName, 22, colWhite, font.Bold)
						}),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, appTag, 9, colDim, font.Medium)
						}),
					)
				}),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if status == "" {
						return layout.Dimensions{}
					}
					gtx.Constraints.Max.X = min(gtx.Constraints.Max.X, gtx.Dp(unit.Dp(230)))
					return a.lbl(gtx, status, 10, colDim, font.Normal)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if status == "" {
						return layout.Dimensions{}
					}
					return layout.Spacer{Width: unit.Dp(14)}.Layout(gtx)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if n == 0 {
						return layout.Dimensions{}
					}
					return a.chip(gtx, strings.ToUpper(plural(n, "picture")), colRed)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if n == 0 {
						return layout.Dimensions{}
					}
					return layout.Spacer{Width: unit.Dp(14)}.Layout(gtx)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.btn(gtx, &a.clkUpd, label, 160, 34, kind, true)
				}),
			)
		}),
	)
	return layout.Dimensions{Size: image.Pt(w, h)}
}

func (a *App) body(gtx layout.Context) layout.Dimensions {
	return layout.Inset{Top: unit.Dp(18), Bottom: unit.Dp(14), Left: unit.Dp(26), Right: unit.Dp(26)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.dropZone(gtx)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.toolbar(gtx)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return a.listPanel(gtx)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.bottomBar(gtx)
			}),
		)
	})
}

// ---------------------------------------------------------------- drop zone

func (a *App) dropZone(gtx layout.Context) layout.Dimensions {
	h := gtx.Dp(unit.Dp(150))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	glow := a.dropGlow
	if a.clkZone.Clicked(gtx) {
		a.later(func() { a.chooseFiles() })
	}
	return a.clkZone.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints = layout.Exact(image.Pt(w, h))
		r := image.Rect(0, 0, w, h)
		rad := gtx.Dp(unit.Dp(14))
		bg := colPanel
		if glow > 0 {
			bg = mix(colPanel, colRedDark, glow)
		}
		fillRR(gtx, r, rad, bg)
		border := colLine
		if a.clkZone.Hovered() || glow > 0 {
			border = colRed
		}
		dash := gtx.Dp(unit.Dp(9))
		gap := gtx.Dp(unit.Dp(6))
		lw := gtx.Dp(unit.Dp(1))
		dashedRR(gtx, image.Rect(1, 1, w-1, h-1), rad, dash, gap, lw, border)

		layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					sz := gtx.Dp(unit.Dp(40))
					gtx.Constraints = layout.Exact(image.Pt(sz, sz))
					c := colMuted
					if a.clkZone.Hovered() || glow > 0 {
						c = colRed
					}
					photoGlyph(gtx, sz, c)
					return layout.Dimensions{Size: image.Pt(sz, sz)}
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, "Select and drop", 19, colWhite, font.Bold)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(4)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, "Drop your pictures here, or press Add images", 11, colMuted, font.Normal)
				}),
			)
		})
		return layout.Dimensions{Size: image.Pt(w, h)}
	})
}

// dashedRR draws a dashed rounded box outline.
func dashedRR(gtx layout.Context, r image.Rectangle, rad, dash, gap, w int, c color.NRGBA) {
	step := dash + gap
	for x := r.Min.X + rad; x < r.Max.X-rad; x += step {
		xe := x + dash
		if xe > r.Max.X-rad {
			xe = r.Max.X - rad
		}
		fillRect(gtx, image.Rect(x, r.Min.Y, xe, r.Min.Y+w), c)
		fillRect(gtx, image.Rect(x, r.Max.Y-w, xe, r.Max.Y), c)
	}
	for y := r.Min.Y + rad; y < r.Max.Y-rad; y += step {
		ye := y + dash
		if ye > r.Max.Y-rad {
			ye = r.Max.Y - rad
		}
		fillRect(gtx, image.Rect(r.Min.X, y, r.Min.X+w, ye), c)
		fillRect(gtx, image.Rect(r.Max.X-w, y, r.Max.X, ye), c)
	}
	// corners, so the box closes cleanly
	for _, p := range []image.Point{
		image.Pt(r.Min.X, r.Min.Y), image.Pt(r.Max.X-rad, r.Min.Y),
		image.Pt(r.Min.X, r.Max.Y-rad), image.Pt(r.Max.X-rad, r.Max.Y-rad),
	} {
		fillRR(gtx, image.Rect(p.X, p.Y, p.X+rad, p.Y+rad), rad, color.NRGBA{})
	}
}

// photoGlyph draws a small picture frame with a hill and a sun.
func photoGlyph(gtx layout.Context, size int, c color.NRGBA) {
	pad := size / 8
	r := image.Rect(pad, pad, size-pad, size-pad)
	rad := size / 8
	strokeRR(gtx, r, rad, float32(gtx.Dp(unit.Dp(2))), c)
	// sun
	sun := size / 9
	cx := r.Min.X + r.Dx()/4
	cy := r.Min.Y + r.Dy()/4
	fillRR(gtx, image.Rect(cx-sun/2, cy-sun/2, cx+sun/2, cy+sun/2), sun/2, c)
	// hill
	var p clip.Path
	p.Begin(gtx.Ops)
	w := float32(r.Dx())
	h := float32(r.Dy())
	x0, y0 := float32(r.Min.X), float32(r.Max.Y)
	p.MoveTo(f32pt(x0+w*0.12, y0-h*0.14))
	p.LineTo(f32pt(x0+w*0.42, y0-h*0.52))
	p.LineTo(f32pt(x0+w*0.62, y0-h*0.30))
	p.LineTo(f32pt(x0+w*0.78, y0-h*0.44))
	p.LineTo(f32pt(x0+w*0.88, y0-h*0.14))
	p.Close()
	paint.FillShape(gtx.Ops, c, clip.Outline{Path: p.End()}.Op())
}

// ---------------------------------------------------------------- toolbar

func (a *App) toolbar(gtx layout.Context) layout.Dimensions {
	n := len(a.files)
	note := a.note
	h := gtx.Dp(unit.Dp(38))
	if a.clkAdd.Clicked(gtx) {
		a.later(func() { a.chooseFiles() })
	}
	if a.clkClear.Clicked(gtx) && n > 0 {
		a.later(func() { a.clearAll() })
	}
	picked := -1
	for i := range a.clkMode {
		if a.clkMode[i].Clicked(gtx) {
			picked = i
		}
	}
	if picked >= 0 {
		a.mode = picked
	}
	mode := a.mode

	return fixedRow(gtx, h, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.btn(gtx, &a.clkAdd, "Add images", 138, 36, bPrimary, true)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.btn(gtx, &a.clkClear, "Clear", 84, 36, bGhost, n > 0)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(14)}.Layout),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				msg := "Sorted by the number in the file name"
				c := colDim
				if note != "" {
					msg = note
					c = colAmber
				}
				return a.lbl(gtx, msg, 10, c, font.Normal)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, "PAGE SIZE", 9, colDim, font.Bold)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.modeSeg(gtx, mode)
			}),
		)
	})
}

func (a *App) modeSeg(gtx layout.Context, sel int) layout.Dimensions {
	labels := []string{"A4 page", "Picture size"}
	h := gtx.Dp(unit.Dp(32))
	return layout.Flex{Axis: layout.Horizontal}.Layout(gtx, func() []layout.FlexChild {
		ch := make([]layout.FlexChild, 0, len(labels))
		for i := range labels {
			i := i
			ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				w := gtx.Dp(unit.Dp(104))
				d := a.clkMode[i].Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints = layout.Exact(image.Pt(w, h))
					r := image.Rect(0, 0, w, h)
					rad := gtx.Dp(unit.Dp(6))
					if i == sel {
						fillRR(gtx, r, rad, colRed)
					} else {
						fillRR(gtx, r, rad, colPanel2)
						if a.clkMode[i].Hovered() {
							fillRR(gtx, r, rad, color.NRGBA{0xFF, 0xFF, 0xFF, 0x10})
						}
					}
					c := gtx
					c.Constraints = layout.Exact(image.Pt(w, h))
					fg := colMuted
					if i == sel {
						fg = colWhite
					}
					layout.Center.Layout(c, func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, labels[i], 11, fg, font.Medium)
					})
					return layout.Dimensions{Size: image.Pt(w, h)}
				})
				return layout.Dimensions{Size: image.Pt(d.Size.X+gtx.Dp(unit.Dp(6)), d.Size.Y)}
			}))
		}
		return ch
	}()...)
}

// ---------------------------------------------------------------- list

func (a *App) listPanel(gtx layout.Context) layout.Dimensions {
	files := a.files

	macro := op.Record(gtx.Ops)
	dims := layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(10), Bottom: unit.Dp(8), Left: unit.Dp(14), Right: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Baseline}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if len(files) == 0 {
							return a.lbl(gtx, "PICTURES", 10, colDim, font.Bold)
						}
						return a.lbl(gtx, fmt.Sprintf("PICTURES   ·   %d   ·   %s", len(files), sizeText(totalBytes(files))), 10, colDim, font.Bold)
					}),
					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if len(files) == 0 {
							return layout.Dimensions{}
						}
						return a.lbl(gtx, "NUMBER IN THE NAME, 1 THEN 2 THEN 10", 9, colDim, font.Normal)
					}),
				)
			})
		}),
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			w := gtx.Constraints.Max.X
			h := gtx.Dp(unit.Dp(1))
			fillRect(gtx, image.Rect(0, 0, w, h), colLine)
			return layout.Dimensions{Size: image.Pt(w, h)}
		}),
		layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
			if len(files) == 0 {
				return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, "No pictures yet", 13, colMuted, font.Medium)
						}),
						layout.Rigid(layout.Spacer{Height: unit.Dp(4)}.Layout),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, "Add images, or drop them in the box above", 10, colDim, font.Normal)
						}),
					)
				})
			}
			return a.list.Layout(gtx, len(files), func(gtx layout.Context, i int) layout.Dimensions {
				return a.row(gtx, i, files[i])
			})
		}),
	)
	call := macro.Stop()
	panelBG(gtx, dims.Size.X, dims.Size.Y)
	call.Add(gtx.Ops)
	return dims
}

func (a *App) row(gtx layout.Context, i int, f ImgFile) layout.Dimensions {
	h := gtx.Dp(unit.Dp(34))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	x := a.rowClkFor(f.Path)
	if x.Clicked(gtx) {
		p := f.Path
		a.later(func() { a.removePath(p) })
	}
	padL := gtx.Dp(unit.Dp(14))
	padR := gtx.Dp(unit.Dp(10))
	xw := gtx.Dp(unit.Dp(24))
	textW := w - padL - padR - xw - gtx.Dp(unit.Dp(8))
	if textW < gtx.Dp(unit.Dp(120)) {
		textW = gtx.Dp(unit.Dp(120))
	}
	// The columns share one baseline, so a row reads as a single line whatever
	// the name is made of and whatever the display scale is.
	col := func(gtx layout.Context, wdp float32, s string, size unit.Sp, c color.NRGBA, weight font.Weight, align text.Alignment) layout.Dimensions {
		px := gtx.Dp(unit.Dp(wdp))
		gtx.Constraints.Min.X = px
		gtx.Constraints.Max.X = px
		return a.lblAt(gtx, s, size, c, weight, align)
	}
	return layout.Stack{Alignment: layout.W}.Layout(gtx,
		layout.Stacked(func(gtx layout.Context) layout.Dimensions {
			if i%2 == 1 {
				fillRect(gtx, image.Rect(0, 0, w, h), color.NRGBA{0xFF, 0xFF, 0xFF, 0x04})
			}
			return layout.Dimensions{Size: image.Pt(w, h)}
		}),
		layout.Stacked(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints = layout.Constraints{Max: image.Pt(textW, h)}
			op.Offset(image.Pt(padL, 0)).Add(gtx.Ops)
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Baseline}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return col(gtx, 30, fmt.Sprint(i+1), 11, colDim, font.Medium, text.Start)
				}),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, f.Name, 12, colText, font.Normal)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return col(gtx, 96, fmt.Sprintf("%d × %d", f.W, f.H), 10, colDim, font.Normal, text.End)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return col(gtx, 74, sizeText(f.Size), 10, colDim, font.Normal, text.End)
				}),
			)
		}),
		layout.Stacked(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints = layout.Constraints{Max: image.Pt(w, h)}
			op.Offset(image.Pt(w-padR-xw, 0)).Add(gtx.Ops)
			return a.xButton(gtx, x)
		}),
	)
}

func (a *App) xButton(gtx layout.Context, clk *widget.Clickable) layout.Dimensions {
	sz := gtx.Dp(unit.Dp(24))
	return clk.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints = layout.Exact(image.Pt(sz, sz))
		c := colDim
		if clk.Hovered() {
			fillRR(gtx, image.Rect(0, 0, sz, sz), gtx.Dp(unit.Dp(5)), colRedDark)
			c = colRed
		}
		lw := float32(gtx.Dp(unit.Dp(1.6)))
		pad := float32(sz) * 0.3
		var p clip.Path
		p.Begin(gtx.Ops)
		p.MoveTo(f32pt(pad, pad))
		p.LineTo(f32pt(float32(sz)-pad, float32(sz)-pad))
		p.MoveTo(f32pt(float32(sz)-pad, pad))
		p.LineTo(f32pt(pad, float32(sz)-pad))
		paint.FillShape(gtx.Ops, c, clip.Stroke{Path: p.End(), Width: lw}.Op())
		return layout.Dimensions{Size: image.Pt(sz, sz)}
	})
}

// ---------------------------------------------------------------- bottom bar

func (a *App) bottomBar(gtx layout.Context) layout.Dimensions {
	n := len(a.files)
	busy := a.busy
	frac := a.fracShown
	step := a.step
	res := a.result
	errText := a.errText
	note := a.note

	h := gtx.Dp(unit.Dp(52))

	if busy {
		if a.clkCancel.Clicked(gtx) {
			a.cancel = true
		}
		return fixedRow(gtx, h, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, step, 11, colText, font.Medium)
						}),
						layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							bw := gtx.Constraints.Max.X
							return a.bar(gtx, frac, bw, gtx.Dp(unit.Dp(8)))
						}),
					)
				}),
				layout.Rigid(layout.Spacer{Width: unit.Dp(16)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.btn(gtx, &a.clkCancel, "Stop", 96, 38, bGhost, true)
				}),
			)
		})
	}

	if res != nil {
		if a.clkOpen.Clicked(gtx) {
			r := *res
			a.later(func() { openPath(r.Path) })
		}
		if a.clkFolder.Clicked(gtx) {
			r := *res
			a.later(func() { revealPath(r.Path) })
		}
		return fixedRow(gtx, h, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, fmt.Sprintf("Saved · %d pages · %s", res.Pages, sizeText(res.Bytes)), 12, colGreen, font.Bold)
						}),
						layout.Rigid(layout.Spacer{Height: unit.Dp(2)}.Layout),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, res.Path, 10, colDim, font.Normal)
						}),
					)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.btn(gtx, &a.clkOpen, "Open PDF", 120, 38, bPrimary, true)
				}),
				layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.btn(gtx, &a.clkFolder, "Show in folder", 150, 38, bGhost, true)
				}),
			)
		})
	}

	if a.clkGo.Clicked(gtx) && n > 0 {
		a.later(func() { a.startBuild() })
	}
	msg := "Add pictures to begin"
	if n > 0 {
		msg = plural(n, "picture") + "   ·   one PDF"
	}
	c := colText
	if errText != "" {
		msg = errText
		c = colRed
	} else if note != "" {
		msg = note
		c = colAmber
	}
	return fixedRow(gtx, h, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, msg, 11, c, font.Medium)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.btn(gtx, &a.clkGo, "Create PDF", 176, 42, bPrimary, n > 0)
			}),
		)
	})
}

func (a *App) footer(gtx layout.Context) layout.Dimensions {
	h := gtx.Dp(unit.Dp(74))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	fillRect(gtx, image.Rect(0, 0, w, 1), colLine)
	return layout.Inset{Top: unit.Dp(9)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lblAt(gtx, "Designed by Mohamed Ibrahim", 11, colMuted, font.Medium, text.Middle)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lblAt(gtx, "© 2027 All rights reserved", 11, colMuted, font.Normal, text.Middle)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lblAt(gtx, "Version "+appVersion, 10, colDim, font.Normal, text.Middle)
			}),
		)
	})
}

// ---------------------------------------------------------------- helpers

func mix(a, b color.NRGBA, k float32) color.NRGBA {
	if k < 0 {
		k = 0
	}
	if k > 1 {
		k = 1
	}
	m := func(x, y uint8) uint8 { return uint8(float32(x) + (float32(y)-float32(x))*k) }
	return color.NRGBA{m(a.R, b.R), m(a.G, b.G), m(a.B, b.B), m(a.A, b.A)}
}

func (a *App) resultSlide() float32 {
	at := a.resultAt
	if at.IsZero() {
		return 1
	}
	k := float32(time.Since(at).Seconds() / 0.34)
	if k > 1 {
		k = 1
	}
	if k < 0 {
		k = 0
	}
	return 1 - (1-k)*(1-k)
}
