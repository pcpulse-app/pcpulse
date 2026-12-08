package main

import (
	"fmt"
	"image"
	"image/color"
	"time"

	"gioui.org/font"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/text"
	"gioui.org/unit"
	"gioui.org/widget"
)

func (a *App) layout(gtx layout.Context) {
	layout.Stack{Alignment: layout.NW}.Layout(gtx,
		layout.Stacked(func(gtx layout.Context) layout.Dimensions {
			return a.main(gtx)
		}),
		layout.Stacked(func(gtx layout.Context) layout.Dimensions {
			if a.confirm != nil {
				return a.dialog(gtx)
			}
			return layout.Dimensions{}
		}),
	)
}

func (a *App) main(gtx layout.Context) layout.Dimensions {
	paintBG(gtx)
	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(a.header),
		layout.Rigid(a.tabs),
		layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
			// The new page slides up into place as the tab changes.
			off := int(float32(gtx.Dp(unit.Dp(11))) * (1 - a.tabSlide()))
			if off > 0 {
				defer op.Offset(image.Pt(0, off)).Push(gtx.Ops).Pop()
			}
			switch a.tab {
			case 0:
				return a.drivesTab(gtx)
			case 1:
				return a.repairTab(gtx)
			case 2:
				return a.verifyTab(gtx)
			case 3:
				return a.helpTab(gtx)
			default:
				return a.logTab(gtx)
			}
		}),
		layout.Rigid(a.footer),
	)
}

func paintBG(gtx layout.Context) {
	fillRect(gtx, image.Rectangle{Max: gtx.Constraints.Max}, colBG)
}

func (a *App) header(gtx layout.Context) layout.Dimensions {
	h := gtx.Dp(unit.Dp(76))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	fillRect(gtx, image.Rect(0, h-1, w, h), colLine)
	return layout.Inset{Left: unit.Dp(26), Right: unit.Dp(26)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				sz := gtx.Dp(unit.Dp(42))
				gtx.Constraints = layout.Exact(image.Pt(sz, sz))
				return widgetImage(a.ico).Layout(gtx)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(14)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, appName, 21, colWhite, font.Bold)
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, "USB REPAIR AND REBUILD", 9, colDim, font.Medium)
					}),
				)
			}),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				if a.admin {
					return a.chip(gtx, "ADMINISTRATOR", colGreen)
				}
				return a.chip(gtx, "NOT ADMINISTRATOR", colAmber)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(14)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				if a.clkRefresh.Clicked(gtx) {
					a.later(func() {
						a.logf("info", "Refreshing the drive list")
						a.refresh()
						a.invalidate()
					})
				}
				return a.btn(gtx, &a.clkRefresh, "Refresh", 96, 34, bGhost, !a.busy)
			}),
		)
	})
}

func (a *App) tabs(gtx layout.Context) layout.Dimensions {
	names := []string{"Drives", "Repair", "Verify", "How to use", "Log"}
	h := gtx.Dp(unit.Dp(46))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	fillRect(gtx, image.Rect(0, h-1, w, h), colLine)
	layout.Inset{Left: unit.Dp(20)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx, func() []layout.FlexChild {
			ch := make([]layout.FlexChild, 0, len(names))
			for i := range names {
				i := i
				ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					tw := gtx.Dp(unit.Dp(108))
					th := gtx.Dp(unit.Dp(45))
					return a.clkTab[i].Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints = layout.Exact(image.Pt(tw, th))
						if a.tab != i && a.clkTab[i].Hovered() {
							fillRect(gtx, image.Rect(0, 0, tw, th), alpha(colWhite, 0x0A))
						}
						c := gtx
						c.Constraints = layout.Exact(image.Pt(tw, th))
						col := colMuted
						wgt := font.Medium
						if a.tab == i {
							col = colWhite
							wgt = font.Bold
						}
						layout.Center.Layout(c, func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, names[i], 13, col, wgt)
						})
						return layout.Dimensions{Size: image.Pt(tw, th)}
					})
				}))
			}
			return ch
		}()...)
	})
	for i := range names {
		if a.clkTab[i].Clicked(gtx) {
			a.tab = i
		}
	}
	// One red bar that slides between the tabs.
	tw := float32(gtx.Dp(unit.Dp(108)))
	left := float32(gtx.Dp(unit.Dp(20))) + a.tabPos*tw
	barW := gtx.Dp(unit.Dp(108))
	x0 := int(left)
	fillRect(gtx, image.Rect(x0, h-gtx.Dp(unit.Dp(2)), x0+barW, h), colRed)
	return layout.Dimensions{Size: image.Pt(w, h)}
}

func (a *App) footer(gtx layout.Context) layout.Dimensions {
	h := gtx.Dp(unit.Dp(78))
	w := gtx.Constraints.Max.X
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	fillRect(gtx, image.Rect(0, 0, w, 1), colLine)
	return layout.Inset{Top: unit.Dp(11)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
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

// tabSlide returns 0 right after a tab change and 1 once the page has arrived.
func (a *App) tabSlide() float32 {
	d := absf(a.tabPos - float32(a.tab))
	if d > 1 {
		d = 1
	}
	return 1 - d
}

// resultSlide eases a fresh result panel into place.
func (a *App) resultSlide() float32 {
	if a.resultAt.IsZero() {
		return 1
	}
	k := float32(time.Since(a.resultAt).Seconds() / 0.34)
	if k > 1 {
		k = 1
	}
	if k < 0 {
		k = 0
	}
	return 1 - (1-k)*(1-k)
}

func (a *App) pageInsets(gtx layout.Context, content layout.Widget) layout.Dimensions {
	return layout.Inset{Top: unit.Dp(20), Bottom: unit.Dp(16), Left: unit.Dp(26), Right: unit.Dp(26)}.Layout(gtx, content)
}

// ---------------------------------------------------------------- drives tab

func (a *App) drivesTab(gtx layout.Context) layout.Dimensions {
	return a.pageInsets(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, fmt.Sprintf("REMOVABLE DRIVES   ·   %d FOUND", len(a.drives)), 10, colDim, font.Bold)
					}),
					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if a.admin {
							return layout.Dimensions{}
						}
						if a.clkAdmin.Clicked(gtx) {
							a.later(func() {
								a.logf("warn", "Asking Windows to restart M Repair Flash as administrator")
								if err := a.b.Relaunch(); err != nil {
									a.logf("err", "Could not restart as administrator: "+err.Error())
								}
								a.invalidate()
							})
						}
						return a.btn(gtx, &a.clkAdmin, "Restart as administrator", 200, 32, bPrimary, true)
					}),
				)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions { return a.driveTable(gtx) }),
			layout.Rigid(layout.Spacer{Height: unit.Dp(18)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions { return a.diagnosisPanel(gtx) }),
			layout.Rigid(layout.Spacer{Height: unit.Dp(14)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				if a.busy {
					return a.busyPanel(gtx)
				}
				if a.errText != "" {
					return a.errorPanel(gtx)
				}
				return layout.Dimensions{}
			}),
		)
	})
}

func (a *App) colW(gtx layout.Context, dp float32, w layout.Widget) layout.Dimensions {
	return fixedW(gtx, gtx.Dp(unit.Dp(dp)), w)
}

func (a *App) driveTable(gtx layout.Context) layout.Dimensions {
	w := gtx.Constraints.Max.X
	if len(a.drives) == 0 {
		h := gtx.Dp(unit.Dp(150))
		gtx.Constraints = layout.Exact(image.Pt(w, h))
		panelBG(gtx, w, h)
		layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, "No removable drive found", 15, colText, font.Medium)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, "Plug the stick in, wait for Windows to see it, then press Refresh.", 12, colMuted, font.Normal)
				}),
			)
		})
		return layout.Dimensions{Size: image.Pt(w, h)}
	}

	headH := gtx.Dp(unit.Dp(34))
	rowH := gtx.Dp(unit.Dp(56))
	h := headH + rowH*len(a.drives)
	gtx.Constraints = layout.Exact(image.Pt(w, h))
	panelBG(gtx, w, h)

	cols := []struct {
		label string
		w     float32
	}{
		{"DRIVE", 112}, {"MODEL", 236}, {"REPORTED", 104}, {"REAL MEASURED", 138}, {"FILESYSTEM", 108},
	}
	header := func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints = layout.Exact(image.Pt(w, headH))
		return layout.Inset{Left: unit.Dp(18), Right: unit.Dp(18)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx, func() []layout.FlexChild {
				ch := make([]layout.FlexChild, 0, len(cols)+1)
				for _, c := range cols {
					c := c
					ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.colW(gtx, c.w, func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, c.label, 9, colDim, font.Bold)
						})
					}))
				}
				ch = append(ch, layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, "STATE", 9, colDim, font.Bold)
				}))
				return ch
			}()...)
		})
	}

	row := func(gtx layout.Context, i int) layout.Dimensions {
		d := a.drives[i]
		gtx.Constraints = layout.Exact(image.Pt(w, rowH))
		clk := a.row(d.Phys)
		if clk.Clicked(gtx) {
			a.selected = i
		}
		return clk.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints = layout.Exact(image.Pt(w, rowH))
			if i == a.selected {
				fillRect(gtx, image.Rect(0, 0, w, rowH), colPanel2)
				fillRect(gtx, image.Rect(0, 0, gtx.Dp(unit.Dp(3)), rowH), colRed)
			} else if clk.Hovered() {
				fillRect(gtx, image.Rect(0, 0, w, rowH), alpha(colWhite, 0x08))
			}
			if a.busy && i == a.selected {
				phase := float32(time.Now().UnixMilli()%1500) / 1500
				seg := gtx.Dp(unit.Dp(120))
				x := int(phase * float32(w+seg)) - seg
				fillRect(gtx, image.Rect(x, rowH-gtx.Dp(unit.Dp(2)), x+seg, rowH), colRed)
			} else {
				fillRect(gtx, image.Rect(0, rowH-1, w, rowH), colLine)
			}
			layout.Inset{Left: unit.Dp(18), Right: unit.Dp(18)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.colW(gtx, 112, func(gtx layout.Context) layout.Dimensions {
							return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, d.Letter(), 15, colWhite, font.Bold)
								}),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, fmt.Sprintf("Disk %d · %s", d.Phys, d.Bus), 9, colDim, font.Normal)
								}),
							)
						})
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.colW(gtx, 236, func(gtx layout.Context) layout.Dimensions {
							return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, d.Model, 13, colText, font.Medium)
								}),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									sub := d.Label
									if sub == "" {
										sub = "no volume label"
									}
									return a.lbl(gtx, sub, 9, colDim, font.Normal)
								}),
							)
						})
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.colW(gtx, 104, func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, sizeText(d.Reported), 13, colText, font.Normal)
						})
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.colW(gtx, 138, func(gtx layout.Context) layout.Dimensions {
							if d.Real == 0 {
								return a.lbl(gtx, "not tested", 12, colDim, font.Normal)
							}
							col := colGreen
							if d.Reported > 0 && float64(d.Real) < float64(d.Reported)*0.95 {
								col = colRed
							}
							return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, sizeText(d.Real), 13, col, font.Medium)
								}),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, "measured", 9, colDim, font.Normal)
								}),
							)
						})
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.colW(gtx, 108, func(gtx layout.Context) layout.Dimensions {
							fs := d.FS
							if fs == "" {
								fs = "none"
							}
							col := colText
							if fs == "RAW" || fs == "none" {
								col = colAmber
							}
							return a.lbl(gtx, fs, 13, col, font.Normal)
						})
					}),
					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						label, col := stateOf(d)
						return a.chip(gtx, label, col)
					}),
				)
			})
			return layout.Dimensions{Size: image.Pt(w, rowH)}
		})
	}

	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(func(gtx layout.Context) layout.Dimensions { return header(gtx) }),
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Vertical}.Layout(gtx, func() []layout.FlexChild {
				ch := make([]layout.FlexChild, 0, len(a.drives))
				for i := range a.drives {
					i := i
					ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions { return row(gtx, i) }))
				}
				return ch
			}()...)
		}),
	)
}

func stateOf(d Drive) (string, color.NRGBA) {
	switch {
	case !d.Readable:
		return "UNREADABLE", colRed
	case d.VolumeErr != "":
		return "UNREADABLE VOLUME", colRed
	case d.WriteProt:
		return "WRITE-PROTECTED", colAmber
	case d.FS == "" || d.FS == "RAW":
		return "RAW", colRed
	case d.Real > 0 && d.Reported > 0 && float64(d.Real) < float64(d.Reported)*0.95:
		return "FAKE CAPACITY", colRed
	case d.BadBlocks > 0:
		return "BAD BLOCKS", colAmber
	case d.Real > 0:
		return "OK", colGreen
	}
	return "NOT TESTED", colMuted
}

func (a *App) diagnosisPanel(gtx layout.Context) layout.Dimensions {
	d := a.selDriveLocked()
	w := gtx.Constraints.Max.X
	if d == nil {
		h := gtx.Dp(unit.Dp(70))
		gtx.Constraints = layout.Exact(image.Pt(w, h))
		panelBG(gtx, w, h)
		layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return a.lbl(gtx, "Pick a drive above to see what is wrong with it.", 13, colMuted, font.Normal)
		})
		return layout.Dimensions{Size: image.Pt(w, h)}
	}
	lines := Diagnosis(*d)
	padX, padY := unit.Dp(20), unit.Dp(16)
	macro := recorderBegin(gtx)
	inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, "DIAGNOSIS", 10, colDim, font.Bold)
					}),
					layout.Rigid(layout.Spacer{Width: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, fmt.Sprintf("%s   ·   %s   ·   %s", d.Letter(), d.Model, sizeText(d.Reported)), 12, colMuted, font.Medium)
					}),
				)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx, func() []layout.FlexChild {
					ch := make([]layout.FlexChild, 0, len(lines))
					for _, ln := range lines {
						ln := ln
						ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return layout.Inset{Bottom: unit.Dp(7)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
								return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										dot := gtx.Dp(unit.Dp(6))
										top := gtx.Dp(unit.Dp(7))
										fillRR(gtx, image.Rect(0, top, dot, top+dot), dot/2, levelColor(ln.Level))
										return layout.Dimensions{Size: image.Pt(dot, dot+top)}
									}),
									layout.Rigid(layout.Spacer{Width: unit.Dp(11)}.Layout),
									layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
										return a.para(gtx, ln.Text, 12, colText, font.Normal, 3)
									}),
								)
							})
						}))
					}
					return ch
				}()...)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if a.clkRepairGo.Clicked(gtx) {
							a.tab = 1
						}
						return a.btn(gtx, &a.clkRepairGo, "Repair this drive", 168, 38, bPrimary, !a.busy)
					}),
					layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if a.clkCheckGo.Clicked(gtx) {
							a.later(a.startCheck)
						}
						ok := !a.busy && len(d.Letters) > 0
						return a.btn(gtx, &a.clkCheckGo, "Check filesystem", 168, 38, bGhost, ok)
					}),
					layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if a.clkTestGo.Clicked(gtx) {
							a.tab = 2
						}
						return a.btn(gtx, &a.clkTestGo, "Test capacity", 150, 38, bGhost, !a.busy)
					}),
				)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				if a.lastCheck == nil {
					return layout.Dimensions{}
				}
				return layout.Inset{Top: unit.Dp(12)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return a.checkResult(gtx)
				})
			}),
		)
	})
	return finishPanel(gtx, macro, w, inner.Size.Y)
}

func levelColor(l string) color.NRGBA {
	switch l {
	case "ok":
		return colGreen
	case "warn":
		return colAmber
	default:
		return colRed
	}
}

func (a *App) busyPanel(gtx layout.Context) layout.Dimensions {
	w := gtx.Constraints.Max.X
	padX, padY := unit.Dp(20), unit.Dp(16)
	macro := recorderBegin(gtx)
	inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, a.busyStep, 13, colWhite, font.Medium)
					}),
					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if a.frac >= 0 {
							return a.lbl(gtx, fmt.Sprintf("%d%%", int(a.fracShown*100)), 13, colRed, font.Bold)
						}
						return a.lbl(gtx, "working", 12, colMuted, font.Normal)
					}),
				)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(10)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				if a.frac < 0 {
					return a.barIndet(gtx, gtx.Constraints.Max.X, gtx.Dp(unit.Dp(8)))
				}
				return a.bar(gtx, a.fracShown, gtx.Constraints.Max.X, gtx.Dp(unit.Dp(8)))
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(9)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				detail := a.busyDetail
				if a.live.Total > 0 {
					detail = fmt.Sprintf("%s · %s of %s · %.1f MB/s · %s left",
						a.live.Phase, sizeText(a.live.Done), sizeText(a.live.Total), a.live.MBps, a.live.ETA)
				}
				return a.lbl(gtx, detail, 11, colMuted, font.Normal)
			}),
		)
	})
	return finishPanel(gtx, macro, w, inner.Size.Y)
}

func (a *App) errorPanel(gtx layout.Context) layout.Dimensions {
	w := gtx.Constraints.Max.X
	padX, padY := unit.Dp(18), unit.Dp(14)
	macro := recorderBegin(gtx)
	inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, "!", 16, colRed, font.Bold)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(12)}.Layout),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return a.para(gtx, a.errText, 12, colText, font.Normal, 3)
			}),
		)
	})
	return finishPanelColored(gtx, macro, w, inner.Size.Y, colRedDark, alpha(colRed, 0x66))
}

func (a *App) checkResult(gtx layout.Context) layout.Dimensions {
	c := a.lastCheck
	msg := "The filesystem check finished."
	if c.Err != "" {
		msg = "The filesystem check could not read the drive: " + c.Err
	} else if c.Fixed {
		msg = "The filesystem check repaired the filesystem. The files may be readable again."
	} else if c.OK {
		msg = "The filesystem check found no errors."
	}
	col := colGreen
	if c.Err != "" {
		col = colAmber
	}
	return a.lbl(gtx, msg, 11, col, font.Normal)
}

// ---------------------------------------------------------------- repair tab

func (a *App) repairTab(gtx layout.Context) layout.Dimensions {
	return a.pageInsets(gtx, func(gtx layout.Context) layout.Dimensions {
		d := a.selDriveLocked()
		if d == nil {
			return a.emptyPage(gtx, "No drive selected", "Go to the Drives tab and pick the stick you want to rebuild.")
		}
		w := gtx.Constraints.Max.X
		padX, padY := unit.Dp(22), unit.Dp(20)
		macro := recorderBegin(gtx)
		inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, d.Letter(), 26, colWhite, font.Bold)
						}),
						layout.Rigid(layout.Spacer{Width: unit.Dp(14)}.Layout),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, d.Model, 14, colText, font.Medium)
								}),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, fmt.Sprintf("Disk %d · %s reported · %s", d.Phys, sizeText(d.Reported), fsOrNone(d)), 11, colMuted, font.Normal)
								}),
							)
						}),
						layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
							return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
						}),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							label, col := stateOf(*d)
							return a.chip(gtx, label, col)
						}),
					)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(22)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, "FORMAT", 9, colDim, font.Bold)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					pick := a.seg(gtx, []*widget.Clickable{&a.clkFS[0], &a.clkFS[1], &a.clkFS[2]}, []string{"FAT32", "exFAT", "NTFS"}, a.repFS, 104, !a.busy)
					if pick >= 0 {
						a.repFS = pick
					}
					return layout.Dimensions{Size: image.Pt(w, gtx.Dp(unit.Dp(34)))}
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					hint := "exFAT holds files bigger than 4 GB and works on Windows and Mac."
					if a.repFS == 0 {
						hint = "FAT32 works everywhere, but no single file can be bigger than 4 GB, and Windows cannot create it above 32 GB."
					} else if a.repFS == 2 {
						hint = "NTFS is Windows only, but survives power cuts better on a stick you unplug."
					}
					return a.lbl(gtx, hint, 11, colDim, font.Normal)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(20)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, "FORMAT TYPE", 9, colDim, font.Bold)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					pick := a.seg(gtx, []*widget.Clickable{&a.clkQuick, &a.clkFull}, []string{"Quick", "Full"}, boolToInt(a.repQuick), 104, !a.busy)
					if pick == 0 {
						a.repQuick = true
					} else if pick == 1 {
						a.repQuick = false
					}
					return layout.Dimensions{Size: image.Pt(w, gtx.Dp(unit.Dp(34)))}
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					hint := "Quick rebuilds the table and the filesystem in seconds."
					if !a.repQuick {
						hint = "Full also writes over every sector, which takes much longer and can push a dying stick into failing."
					}
					return a.lbl(gtx, hint, 11, colDim, font.Normal)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(20)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if a.clkClearWP.Clicked(gtx) && !a.busy {
						a.repClearWP = !a.repClearWP
					}
					return a.check(gtx, &a.clkClearWP, "Clear write protection first", a.repClearWP, !a.busy)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if a.clkRebuild.Clicked(gtx) && !a.busy {
						a.repRebuild = !a.repRebuild
					}
					return a.check(gtx, &a.clkRebuild, "Rebuild the partition table and boot sector", a.repRebuild, !a.busy)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if a.clkRepVerify.Clicked(gtx) && !a.busy {
						a.repVerify = !a.repVerify
					}
					return a.check(gtx, &a.clkRepVerify, "Test the whole drive afterwards (proves the cells work)", a.repVerify, !a.busy)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(18)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.warningBox(gtx, fmt.Sprintf(
						"Everything on %s (%s, %s) will be erased. Photos, documents and everything else on it are gone for good, and no program can bring them back.",
						d.Letter(), d.Model, sizeText(d.Reported)))
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(16)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if a.clkStartRep.Clicked(gtx) && !a.busy {
						dd := *d
						a.later(func() {
							a.confirm = &Confirm{
								Title: fmt.Sprintf("Erase %s and rebuild it?", dd.Letter()),
								Body: fmt.Sprintf("This wipes %s (%s, %s) and formats it as %s. Everything on it is lost.",
									dd.Letter(), dd.Model, sizeText(dd.Reported), a.fsName()),
								Action: a.startRepair,
							}
						})
					}
					return a.btn(gtx, &a.clkStartRep, fmt.Sprintf("Erase and rebuild %s", d.Letter()), 260, 44, bDanger, !a.busy)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if !a.busy && a.errText == "" {
						return layout.Dimensions{}
					}
					return layout.Inset{Top: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						if a.busy {
							return a.busyPanel(gtx)
						}
						return a.errorPanel(gtx)
					})
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if a.lastRepair == nil || a.busy {
						return layout.Dimensions{}
					}
					return layout.Inset{Top: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						return a.repairResult(gtx)
					})
				}),
			)
		})
		return finishPanel(gtx, macro, w, inner.Size.Y)
	})
}

func boolToInt(b bool) int {
	if b {
		return 0
	}
	return 1
}

func fsOrNone(d *Drive) string {
	if d.FS == "" {
		return "no filesystem"
	}
	return d.FS
}

func (a *App) warningBox(gtx layout.Context, text string) layout.Dimensions {
	w := gtx.Constraints.Max.X
	padX, padY := unit.Dp(16), unit.Dp(13)
	macro := recorderBegin(gtx)
	inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, "DESTRUCTIVE", 9, colRed, font.Bold)
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(14)}.Layout),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return a.para(gtx, text, 12, colText, font.Normal, 3)
			}),
		)
	})
	return finishPanelColored(gtx, macro, w, inner.Size.Y, colRedDark, alpha(colRed, 0x80))
}

func (a *App) repairResult(gtx layout.Context) layout.Dimensions {
	r := a.lastRepair
	if off := int(float32(gtx.Dp(unit.Dp(12))) * (1 - a.resultSlide())); off > 0 {
		defer op.Offset(image.Pt(0, off)).Push(gtx.Ops).Pop()
	}
	w := gtx.Constraints.Max.X
	padX, padY := unit.Dp(18), unit.Dp(15)
	macro := recorderBegin(gtx)
	inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, "REBUILD FINISHED", 9, colGreen, font.Bold)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(9)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.para(gtx, fmt.Sprintf("%s is now %s on %s, and Windows reads it without errors.",
					r.Final.Letter(), fsOrNone(&r.Final), sizeText(r.Final.Reported)), 12, colText, font.Normal, 2)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				if r.Verify == nil {
					return layout.Dimensions{}
				}
				return layout.Inset{Top: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return a.para(gtx, verifyVerdict(*r.Verify), 12, verdictColor(*r.Verify), font.Medium, 3)
				})
			}),
		)
	})
	return finishPanelColored(gtx, macro, w, inner.Size.Y, colPanel2, colLine)
}

// ---------------------------------------------------------------- verify tab

func (a *App) verifyTab(gtx layout.Context) layout.Dimensions {
	return a.pageInsets(gtx, func(gtx layout.Context) layout.Dimensions {
		d := a.selDriveLocked()
		if d == nil {
			return a.emptyPage(gtx, "No drive selected", "Go to the Drives tab and pick the stick you want to test.")
		}
		w := gtx.Constraints.Max.X
		padX, padY := unit.Dp(22), unit.Dp(20)
		macro := recorderBegin(gtx)
		inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return a.lbl(gtx, d.Letter(), 26, colWhite, font.Bold)
						}),
						layout.Rigid(layout.Spacer{Width: unit.Dp(14)}.Layout),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, d.Model, 14, colText, font.Medium)
								}),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return a.lbl(gtx, fmt.Sprintf("claims %s · %s", sizeText(d.Reported), fsOrNone(d)), 11, colMuted, font.Normal)
								}),
							)
						}),
						layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
							return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
						}),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							label, col := stateOf(*d)
							return a.chip(gtx, label, col)
						}),
					)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(18)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.para(gtx, "The test writes a pattern over the drive and reads it back. A drive that claims more space than it really has, or whose cells are failing, gives back the wrong bytes and M Repair Flash tells you exactly where it stopped working.", 12, colMuted, font.Normal, 3)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(18)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.lbl(gtx, "TEST MODE", 9, colDim, font.Bold)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					pick := a.seg(gtx, []*widget.Clickable{&a.clkVerFast, &a.clkVerFull}, []string{"Fast sample", "Full test"}, a.verMode, 128, !a.busy)
					if pick >= 0 {
						a.verMode = pick
					}
					return layout.Dimensions{Size: image.Pt(w, gtx.Dp(unit.Dp(34)))}
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					hint := fmt.Sprintf("Fast samples about 256 places across the drive, including the last block, and takes a couple of minutes on %s.", sizeText(d.Reported))
					if a.verMode == 1 {
						hint = fmt.Sprintf("Full writes and reads every byte of %s. On a slow stick that can take an hour or more.", sizeText(d.Reported))
					}
					return a.para(gtx, hint, 11, colDim, font.Normal, 2)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(18)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return a.warningBox(gtx, fmt.Sprintf(
						"The test overwrites %s (%s). Anything on it is lost, so only run it on a stick you are happy to erase.", d.Letter(), sizeText(d.Reported)))
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(16)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if a.clkStartVer.Clicked(gtx) && !a.busy {
						dd := *d
						a.later(func() {
							a.confirm = &Confirm{
								Title: fmt.Sprintf("Test %s?", dd.Letter()),
								Body: fmt.Sprintf("The test writes over %s (%s) from start to end. Everything on it is lost.", dd.Letter(), sizeText(dd.Reported)),
								Action: a.startVerify,
							}
						})
					}
					return a.btn(gtx, &a.clkStartVer, fmt.Sprintf("Test %s now", d.Letter()), 220, 44, bDanger, !a.busy)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if !a.busy && a.errText == "" {
						return layout.Dimensions{}
					}
					return layout.Inset{Top: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						if a.busy {
							return a.busyPanel(gtx)
						}
						return a.errorPanel(gtx)
					})
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if a.lastVerify == nil {
						return layout.Dimensions{}
					}
					return layout.Inset{Top: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						return a.verifyResultPanel(gtx)
					})
				}),
			)
		})
		return finishPanel(gtx, macro, w, inner.Size.Y)
	})
}

func verifyVerdict(r VerifyResult) string {
	switch {
	case r.OK:
		return fmt.Sprintf("The whole %s stored the pattern and gave it back correctly. The drive is fixed.", sizeText(r.Real))
	case r.Real < r.Claimed && r.BadBlocks > 0:
		return fmt.Sprintf("Formatted, but the cells are failing: only %s of the %s it claims is real, and %d blocks did not come back. Replace this stick.",
			sizeText(r.Real), sizeText(r.Claimed), r.BadBlocks)
	case r.BadBlocks > 0:
		return fmt.Sprintf("Formatted, but %d blocks failed the test. The memory is wearing out, so do not trust it with anything you cannot lose.", r.BadBlocks)
	}
	return "The test could not confirm the drive."
}

func verdictColor(r VerifyResult) color.NRGBA {
	if r.OK {
		return colGreen
	}
	return colRed
}

func (a *App) verifyResultPanel(gtx layout.Context) layout.Dimensions {
	r := a.lastVerify
	if off := int(float32(gtx.Dp(unit.Dp(12))) * (1 - a.resultSlide())); off > 0 {
		defer op.Offset(image.Pt(0, off)).Push(gtx.Ops).Pop()
	}
	w := gtx.Constraints.Max.X
	padX, padY := unit.Dp(18), unit.Dp(16)
	macro := recorderBegin(gtx)
	inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, "REAL CAPACITY", 9, colDim, font.Bold)
					}),
					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return layout.Dimensions{Size: image.Pt(gtx.Constraints.Min.X, 0)}
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, fmt.Sprintf("%s written · %.1f MB/s · %s", sizeText(r.Tested), r.MBps, humanDuration(r.Seconds)), 11, colDim, font.Normal)
					}),
				)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, sizeText(r.Real), 30, verdictColor(*r), font.Bold)
					}),
					layout.Rigid(layout.Spacer{Width: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return a.lbl(gtx, fmt.Sprintf("of %s claimed · %d bad blocks", sizeText(r.Claimed), r.BadBlocks), 12, colMuted, font.Normal)
					}),
				)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(10)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.para(gtx, verifyVerdict(*r), 12, colText, font.Medium, 3)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				if len(r.Notes) == 0 {
					return layout.Dimensions{}
				}
				return layout.Inset{Top: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Vertical}.Layout(gtx, func() []layout.FlexChild {
						ch := make([]layout.FlexChild, 0, len(r.Notes))
						for _, n := range r.Notes {
							n := n
							ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return a.para(gtx, n, 11, colDim, font.Normal, 2)
							}))
						}
						return ch
					}()...)
				})
			}),
		)
	})
	return finishPanelColored(gtx, macro, w, inner.Size.Y, colPanel2, colLine)
}

// ---------------------------------------------------------------- log tab

func (a *App) logTab(gtx layout.Context) layout.Dimensions {
	return a.pageInsets(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, "LOG", 10, colDim, font.Bold)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				w := gtx.Constraints.Max.X
				h := gtx.Constraints.Max.Y
				panelBG(gtx, w, h)
				n := len(a.logs)
				return layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(14), Right: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return a.logList.Layout(gtx, n, func(gtx layout.Context, i int) layout.Dimensions {
						e := a.logs[n-1-i]
						col := colText
						switch e.Kind {
						case "ok":
							col = colGreen
						case "warn":
							col = colAmber
						case "err":
							col = colRed
						}
						return layout.Inset{Top: unit.Dp(5), Bottom: unit.Dp(5)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return fixedW(gtx, gtx.Dp(unit.Dp(74)), func(gtx layout.Context) layout.Dimensions {
										return a.lbl(gtx, e.At.Format("15:04:05"), 11, colDim, font.Normal)
									})
								}),
								layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
									return a.para(gtx, e.Text, 12, col, font.Normal, 3)
								}),
							)
						})
					})
				})
			}),
		)
	})
}

func (a *App) emptyPage(gtx layout.Context, title, sub string) layout.Dimensions {
	return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, title, 16, colText, font.Medium)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, sub, 12, colMuted, font.Normal)
			}),
		)
	})
}

// ---------------------------------------------------------------- dialog

func (a *App) dialog(gtx layout.Context) layout.Dimensions {
	max := gtx.Constraints.Max
	fillRect(gtx, image.Rectangle{Max: max}, color.NRGBA{0, 0, 0, 0xC8})
	cw := gtx.Dp(unit.Dp(580))
	padX, padY := unit.Dp(28), unit.Dp(24)

	// Measure the card content first, then paint the card behind it and place
	// the whole thing in the middle of the window.
	macro := recorderBegin(gtx)
	mgtx := gtx
	mgtx.Constraints.Min = image.Point{}
	mgtx.Constraints.Max.X = cw - 2*gtx.Dp(padX)
	inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(mgtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.para(gtx, a.confirm.Title, 19, colWhite, font.Bold, 2)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.para(gtx, a.confirm.Body, 13, colText, font.Normal, 5)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, "This cannot be undone.", 12, colRed, font.Medium)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(22)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if a.clkConfirmN.Clicked(gtx) {
							a.confirm = nil
						}
						return a.btn(gtx, &a.clkConfirmN, "Cancel", 130, 42, bGhost, true)
					}),
					layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if a.clkConfirmY.Clicked(gtx) {
							c := a.confirm
							a.confirm = nil
							if c != nil && c.Action != nil {
								a.later(c.Action)
							}
						}
						return a.btn(gtx, &a.clkConfirmY, "Yes, erase it", 170, 42, bDanger, true)
					}),
				)
			}),
		)
	})
	call := macro.Stop()

	ch := inner.Size.Y
	x := (max.X - cw) / 2
	y := (max.Y - ch) / 2
	if x < 0 {
		x = 0
	}
	if y < 0 {
		y = 0
	}
	defer op.Offset(image.Pt(x, y)).Push(gtx.Ops).Pop()
	r := image.Rect(0, 0, cw, ch)
	rad := gtx.Dp(unit.Dp(12))
	fillRR(gtx, r, rad, colPanel)
	strokeRR(gtx, r, rad, float32(gtx.Dp(unit.Dp(1))), alpha(colRed, 0xAA))
	call.Add(gtx.Ops)
	return layout.Dimensions{Size: max}
}
