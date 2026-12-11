package main

import (
	"fmt"
	"image"
	"image/color"
	"path/filepath"
	"strconv"
	"strings"

	"gioui.org/font"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/op/clip"
	"gioui.org/op/paint"
	"gioui.org/text"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
)

func (a *App) layout(gtx layout.Context) {
	// Files dropped on the window arrive on a channel; they are added after the
	// frame so reading them never blocks drawing.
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
	a.cleanFields()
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

// cleanFields keeps the two number fields to digits, so a number cannot be
// typed wrong by accident.
func (a *App) cleanFields() {
	for _, ed := range []*widget.Editor{&a.edFrom, &a.edTo} {
		t := ed.Text()
		c := strings.Map(func(r rune) rune {
			if r >= '0' && r <= '9' {
				return r
			}
			return -1
		}, t)
		if len(c) > 6 {
			c = c[:6]
		}
		if c != t {
			ed.SetText(c)
		}
	}
	if n := len(a.edName.Text()); n > 120 {
		a.edName.SetText(a.edName.Text()[:120])
	}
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
					return a.chip(gtx, strings.ToUpper(plural(n, "file")), colRed)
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
				return a.settingsPanel(gtx)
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

// ---------------------------------------------------------------- settings

// col lays a small label above one field, so every field in the row starts on
// the same line and every label sits on the same line above it.
func (a *App) col(gtx layout.Context, label string, w int, body layout.Widget) layout.Dimensions {
	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			return a.lbl(gtx, label, 9, colDim, font.Bold)
		}),
		layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			if w > 0 {
				gtx.Constraints.Min.X = w
				gtx.Constraints.Max.X = w
			}
			return body(gtx)
		}),
	)
}

func (a *App) field(gtx layout.Context, ed *widget.Editor, hint string, w int, size unit.Sp) layout.Dimensions {
	h := gtx.Dp(unit.Dp(38))
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	r := image.Rect(0, 0, w, h)
	rad := gtx.Dp(unit.Dp(7))
	fillRR(gtx, r, rad, colPanel2)
	strokeRR(gtx, r, rad, float32(gtx.Dp(unit.Dp(1))), colLine)
	side := gtx.Dp(unit.Dp(10))
	c := gtx
	c.Constraints = layout.Exact(image.Pt(w-2*side, h))
	op.Offset(image.Pt(side, 0)).Add(gtx.Ops)
	// Stack with W keeps the text at the left edge of the box and centred
	// against its height, so typing starts where the label starts.
	layout.Stack{Alignment: layout.W}.Layout(c, layout.Stacked(func(gtx layout.Context) layout.Dimensions {
		st := material.Editor(a.th, ed, hint)
		st.Font.Typeface = faceName
		st.TextSize = size
		st.Color = colWhite
		st.HintColor = colDim
		st.SelectionColor = alpha(colRed, 0x66)
		return st.Layout(gtx)
	}))
	return layout.Dimensions{Size: image.Pt(w, h)}
}

func (a *App) settingsPanel(gtx layout.Context) layout.Dimensions {
	h := gtx.Dp(unit.Dp(126))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	macro := op.Record(gtx.Ops)
	layout.Stack{Alignment: layout.W}.Layout(gtx,
		layout.Stacked(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints = layout.Constraints{Max: image.Pt(w, h)}
			return layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12), Left: unit.Dp(18), Right: unit.Dp(18)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.modeRow(gtx)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(10)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.fieldRow(gtx)
					}),
				)
			})
		}),
	)
	call := macro.Stop()
	panelBG(gtx, w, h)
	call.Add(gtx.Ops)
	return layout.Dimensions{Size: image.Pt(w, h)}
}

// modeRow is the switch at the top that picks what the files are renamed with.
// The clicks are read before the chips are laid out, because laying a clickable
// out drains its click.
func (a *App) modeRow(gtx layout.Context) layout.Dimensions {
	picked := -1
	for i := range a.clkMode {
		if a.clkMode[i].Clicked(gtx) {
			picked = i
		}
	}
	if picked >= 0 && picked != a.mode {
		a.mode = picked
		a.errText = ""
		a.invalidate()
	}
	hint := "The name you type, with the numbers filled in beside it"
	if a.mode == modeNumbers {
		hint = "Numbers only, with no name in front of them"
	}
	return fixedRow(gtx, gtx.Dp(unit.Dp(32)), func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.modeChip(gtx, modeText, "Text and numbers", 176)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.modeChip(gtx, modeNumbers, "Numbers only", 146)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(16)}.Layout),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, hint, 10, colDim, font.Normal)
			}),
		)
	})
}

func (a *App) modeChip(gtx layout.Context, i int, label string, wDp float32) layout.Dimensions {
	h := gtx.Dp(unit.Dp(32))
	w := gtx.Dp(unit.Dp(wDp))
	on := a.mode == i
	return a.clkMode[i].Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints = layout.Exact(image.Pt(w, h))
		r := image.Rect(0, 0, w, h)
		rad := gtx.Dp(unit.Dp(6))
		if on {
			fillRR(gtx, r, rad, colRed)
		} else {
			fillRR(gtx, r, rad, colPanel2)
			strokeRR(gtx, r, rad, float32(gtx.Dp(unit.Dp(1))), colLine)
			if a.clkMode[i].Hovered() {
				fillRR(gtx, r, rad, color.NRGBA{0xFF, 0xFF, 0xFF, 0x10})
			}
		}
		c := gtx
		c.Constraints = layout.Exact(image.Pt(w, h))
		fg := colMuted
		if on {
			fg = colWhite
		}
		layout.Center.Layout(c, func(gtx layout.Context) layout.Dimensions {
			return a.lbl(gtx, label, 12, fg, font.Medium)
		})
		return layout.Dimensions{Size: image.Pt(w, h)}
	})
}

// fieldRow holds only the fields the chosen mode uses: the name in text mode,
// the two numbers in numbers mode. The fields a mode does not use are not drawn
// at all.
func (a *App) fieldRow(gtx layout.Context) layout.Dimensions {
	if a.mode == modeNumbers {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.col(gtx, "FROM NUMBER", 104, func(gtx layout.Context) layout.Dimensions {
					return a.field(gtx, &a.edFrom, "1", 104, 14)
				})
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(12)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.col(gtx, "TO NUMBER", 104, func(gtx layout.Context) layout.Dimensions {
					return a.field(gtx, &a.edTo, "12", 104, 14)
				})
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(16)}.Layout),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, "Each file gets just its number, and keeps its own extension", 10, colDim, font.Normal)
			}),
		)
	}
	return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
		layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
			nw := gtx.Constraints.Max.X
			return a.col(gtx, "NAME", 0, func(gtx layout.Context) layout.Dimensions {
				return a.field(gtx, &a.edName, "Holiday photos", nw, 14)
			})
		}),
		layout.Rigid(layout.Spacer{Width: unit.Dp(16)}.Layout),
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			return a.col(gtx, "BETWEEN NAME AND NUMBER", 0, func(gtx layout.Context) layout.Dimensions {
				return a.sepSeg(gtx)
			})
		}),
	)
}

func (a *App) sepSeg(gtx layout.Context) layout.Dimensions {
	h := gtx.Dp(unit.Dp(38))
	// Clicks are read before the segments are laid out: laying a clickable out
	// drains its click, so asking afterwards would always say no.
	picked := -1
	for i := range a.clkSep {
		if a.clkSep[i].Clicked(gtx) {
			picked = i
		}
	}
	if picked >= 0 && picked != a.sepIdx {
		a.sepIdx = picked
		a.invalidate()
	}
	return layout.Flex{Axis: layout.Horizontal}.Layout(gtx, func() []layout.FlexChild {
		ch := make([]layout.FlexChild, 0, len(sepNames))
		for i := range sepNames {
			i := i
			ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				w := gtx.Dp(unit.Dp(50))
				switch i {
				case 1:
					w = gtx.Dp(unit.Dp(86))
				case 3:
					w = gtx.Dp(unit.Dp(56))
				}
				d := a.clkSep[i].Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints = layout.Exact(image.Pt(w, h))
					r := image.Rect(0, 0, w, h)
					rad := gtx.Dp(unit.Dp(6))
					if i == a.sepIdx {
						fillRR(gtx, r, rad, colRed)
					} else {
						fillRR(gtx, r, rad, colPanel2)
						if a.clkSep[i].Hovered() {
							fillRR(gtx, r, rad, color.NRGBA{0xFF, 0xFF, 0xFF, 0x10})
						}
					}
					c := gtx
					c.Constraints = layout.Exact(image.Pt(w, h))
					fg := colMuted
					if i == a.sepIdx {
						fg = colWhite
					}
					layout.Center.Layout(c, func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, sepNames[i], 11, fg, font.Medium)
					})
					return layout.Dimensions{Size: image.Pt(w, h)}
				})
				return layout.Dimensions{Size: image.Pt(d.Size.X+gtx.Dp(unit.Dp(4)), d.Size.Y)}
			}))
		}
		return ch
	}()...)
}

// ---------------------------------------------------------------- toolbar

func (a *App) toolbar(gtx layout.Context) layout.Dimensions {
	n := len(a.files)
	h := gtx.Dp(unit.Dp(38))
	if a.clkAdd.Clicked(gtx) {
		a.later(func() { a.chooseFiles() })
	}
	if a.clkClear.Clicked(gtx) && n > 0 {
		a.later(func() { a.clearAll() })
	}
	if a.clkPad.Clicked(gtx) {
		a.pad = !a.pad
		a.invalidate()
	}
	return fixedRow(gtx, h, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.btn(gtx, &a.clkAdd, "Add files", 128, 36, bPrimary, true)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.btn(gtx, &a.clkClear, "Clear", 84, 36, bGhost, n > 0)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(16)}.Layout),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				msg, c := a.toolbarNote()
				return a.lbl(gtx, msg, 10, c, font.Normal)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.check(gtx, &a.clkPad, "Pad the numbers", a.pad, true)
			}),
		)
	})
}

// toolbarNote says what the program is about to do, in one line.
func (a *App) toolbarNote() (string, color.NRGBA) {
	s := a.settings()
	n := len(a.files)
	if n == 0 {
		return "Drop files on the window, or press Add files", colDim
	}
	switch {
	case s.Bad != "":
		return "Check the two numbers", colAmber
	case !s.numbersOnly() && s.Base == "":
		return "Type the name you want in NAME", colAmber
	}
	count := n
	if s.To-s.From+1 < count {
		count = s.To - s.From + 1
	}
	if count < n {
		return fmt.Sprintf("The numbers stop at %d, so the last %s keep their names", s.To, plural(n-count, "file")), colAmber
	}
	if s.To-s.From+1 > n {
		return fmt.Sprintf("%s for numbers %d to %d, so %d are not used", plural(n, "file"), s.From, s.To, s.To-s.From+1-n), colAmber
	}
	return "Example   " + s.nameFor(s.From, a.files[0].Ext), colDim
}

// rangeText says which numbers are used, and reads well when there is one.
func rangeText(from, to int) string {
	if from == to {
		return fmt.Sprintf("number %d", from)
	}
	return fmt.Sprintf("numbers %d to %d", from, to)
}

// ---------------------------------------------------------------- list

func (a *App) listPanel(gtx layout.Context) layout.Dimensions {
	files := a.files
	items := a.planItems()
	// After a rename the list shows what moved, so the space is used to show the
	// result rather than an empty box.
	var doneFiles []FileItem
	var doneItems []PlanItem
	if a.result != nil {
		for _, op := range a.result.Ops {
			doneFiles = append(doneFiles, FileItem{Path: op.To, Name: filepath.Base(op.From)})
			doneItems = append(doneItems, PlanItem{New: filepath.Base(op.To)})
		}
	}
	showDone := len(doneFiles) > 0

	macro := op.Record(gtx.Ops)
	dims := layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(10), Bottom: unit.Dp(8), Left: unit.Dp(14), Right: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Baseline}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						switch {
						case showDone:
							return a.lbl(gtx, fmt.Sprintf("RENAMED   ·   %d", len(doneFiles)), 10, colDim, font.Bold)
						case len(files) == 0:
							return a.lbl(gtx, "FILES", 10, colDim, font.Bold)
						}
						return a.lbl(gtx, fmt.Sprintf("FILES   ·   %d", len(files)), 10, colDim, font.Bold)
					}),
					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if len(files) == 0 && !showDone {
							return layout.Dimensions{}
						}
						return a.lbl(gtx, "THE NAME IT HAD, THEN THE NAME IT HAS NOW", 9, colDim, font.Normal)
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
			if showDone {
				return a.list.Layout(gtx, len(doneFiles), func(gtx layout.Context, i int) layout.Dimensions {
					return a.doneRow(gtx, i, doneFiles[i], doneItems[i])
				})
			}
			if len(files) == 0 {
				return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, "No files yet", 13, colMuted, font.Medium)
						}),
						layout.Rigid(layout.Spacer{Height: unit.Dp(4)}.Layout),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, "Press Add files, or drop files on the window", 10, colDim, font.Normal)
						}),
					)
				})
			}
			return a.list.Layout(gtx, len(files), func(gtx layout.Context, i int) layout.Dimensions {
				return a.row(gtx, i, files[i], items[i])
			})
		}),
	)
	call := macro.Stop()
	panelBG(gtx, dims.Size.X, dims.Size.Y)
	call.Add(gtx.Ops)
	return dims
}

func (a *App) row(gtx layout.Context, i int, f FileItem, it PlanItem) layout.Dimensions {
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
	textW := w - padL - padR - xw - gtx.Dp(unit.Dp(10))
	if textW < gtx.Dp(unit.Dp(200)) {
		textW = gtx.Dp(unit.Dp(200))
	}
	col := func(gtx layout.Context, wdp float32, s string, size unit.Sp, c color.NRGBA, weight font.Weight, align text.Alignment) layout.Dimensions {
		px := gtx.Dp(unit.Dp(wdp))
		gtx.Constraints.Min.X = px
		gtx.Constraints.Max.X = px
		return a.lblAt(gtx, s, size, c, weight, align)
	}
	newName := it.New
	newCol := colText
	if it.Skip != "" {
		newName = it.Skip
		newCol = colDim
	}
	// One line per row, one shared baseline across the four columns, so a long
	// name is cut with "..." instead of pushing the row out of shape.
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
					return col(gtx, 28, strconv.Itoa(i+1), 11, colDim, font.Medium, text.Start)
				}),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, f.Name, 12, colText, font.Normal)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return col(gtx, 26, "→", 11, colDim, font.Normal, text.Middle)
				}),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, newName, 12, newCol, font.Medium)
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

// doneRow is one line of the list after a rename: the name it had, then the
// name it has now.
func (a *App) doneRow(gtx layout.Context, i int, f FileItem, it PlanItem) layout.Dimensions {
	h := gtx.Dp(unit.Dp(34))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	padL := gtx.Dp(unit.Dp(14))
	padR := gtx.Dp(unit.Dp(10))
	textW := w - padL - padR - gtx.Dp(unit.Dp(10))
	if textW < gtx.Dp(unit.Dp(200)) {
		textW = gtx.Dp(unit.Dp(200))
	}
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
					return col(gtx, 28, strconv.Itoa(i+1), 11, colDim, font.Medium, text.Start)
				}),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, f.Name, 12, colDim, font.Normal)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return col(gtx, 26, "→", 11, colDim, font.Normal, text.Middle)
				}),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, it.New, 12, colGreen, font.Medium)
				}),
			)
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
	canUndo := len(a.undo) > 0

	h := gtx.Dp(unit.Dp(52))

	if busy {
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
			)
		})
	}

	if res != nil {
		if a.clkFolder.Clicked(gtx) && res.Dir != "" {
			d := res.Dir
			a.later(func() { revealPath(d) })
		}
		if a.clkUndo.Clicked(gtx) && canUndo {
			a.later(func() { a.startUndo() })
		}
		title := "Renamed " + plural(res.Done, "file")
		sub := "The names are changed on disk"
		if res.Dir != "" {
			sub = res.Dir
		}
		if len(res.Skipped) > 0 {
			title = fmt.Sprintf("Renamed %d, left %s alone", res.Done, plural(len(res.Skipped), "file"))
			sub = firstReason(res.Skipped)
		}
		return fixedRow(gtx, h, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, title, 12, colGreen, font.Bold)
						}),
						layout.Rigid(layout.Spacer{Height: unit.Dp(2)}.Layout),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, sub, 10, colDim, font.Normal)
						}),
					)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.btn(gtx, &a.clkUndo, "Undo", 104, 38, bGhost, canUndo)
				}),
				layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.btn(gtx, &a.clkFolder, "Show in folder", 150, 38, bGhost, res.Dir != "")
				}),
			)
		})
	}

	if a.clkGo.Clicked(gtx) && n > 0 {
		a.later(func() { a.startRename() })
	}
	msg := "Add files to begin"
	c := colText
	if n > 0 {
		s := a.settings()
		ready := 0
		for _, it := range a.planItems() {
			if it.Skip == "" {
				ready++
			}
		}
		if ready > 0 {
			msg = fmt.Sprintf("%s will be renamed, %s", plural(ready, "file"), rangeText(s.From, s.From+ready-1))
		} else {
			msg = "Nothing to rename yet"
			c = colMuted
		}
	}
	if errText != "" {
		msg = errText
		c = colRed
	} else if note != "" && n == 0 {
		msg = note
		c = colAmber
	}
	return fixedRow(gtx, h, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, msg, 11, c, font.Medium)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.btn(gtx, &a.clkGo, "Rename files", 176, 42, bPrimary, n > 0)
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
