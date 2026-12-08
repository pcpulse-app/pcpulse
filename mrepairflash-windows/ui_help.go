package main

import (
	"fmt"
	"image"

	"gioui.org/font"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
)

// helpTab is the built-in instructions, so he can follow the steps on screen
// while he works.
func (a *App) helpTab(gtx layout.Context) layout.Dimensions {
	steps := []struct{ title, body string }{
		{"Plug the stick in", "Wait for Windows to make its sound, then press Refresh at the top. The stick appears in the list with its letter, its model and the size it claims."},
		{"Pick it and read the diagnosis", "The panel under the list names the fault in plain words: RAW, damaged partition table, write-protected, unreadable volume, or fake capacity."},
		{"Still need the files? Check first", "Check filesystem repairs the filesystem without erasing anything, and it still works when Windows says the drive is not accessible. Only rebuild when the check cannot read it."},
		{"Rebuild it", "Open Repair, choose FAT32, exFAT or NTFS, keep the three boxes ticked, then press Erase and rebuild. Read the warning: it names the letter and the size of the stick it will wipe."},
		{"Let it test itself", "After the rebuild M Repair Flash writes a pattern over the whole stick and reads it back. That test is what proves the stick is fixed, and it reports the real capacity."},
		{"Read the result", "Green means the whole capacity stored and returned the pattern. Red with bad blocks means the memory itself is failing: replace the stick, no program can repair dead cells."},
	}
	return a.pageInsets(gtx, func(gtx layout.Context) layout.Dimensions {
		p := a.tabSlide()
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, "HOW TO USE", 10, colDim, font.Bold)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(14)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx, func() []layout.FlexChild {
					ch := make([]layout.FlexChild, 0, len(steps))
					for i, s := range steps {
						i, s := i, s
						ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							// Steps arrive one after another as the page opens.
							k := p*1.7 - float32(i)*0.11
							if k < 0 {
								k = 0
							}
							if k > 1 {
								k = 1
							}
							off := int(float32(gtx.Dp(unit.Dp(10))) * (1 - k))
							defer op.Offset(image.Pt(0, off)).Push(gtx.Ops).Pop()
							return layout.Inset{Bottom: unit.Dp(13)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
								return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										sz := gtx.Dp(unit.Dp(26))
										gtx.Constraints = layout.Exact(image.Pt(sz, sz))
										fillRR(gtx, image.Rect(0, 0, sz, sz), sz/2, alpha(colRed, 0x2E))
										c := gtx
										c.Constraints = layout.Exact(image.Pt(sz, sz))
										layout.Center.Layout(c, func(gtx layout.Context) layout.Dimensions {
											return a.lbl(gtx, fmt.Sprintf("%d", i+1), 12, colRed, font.Bold)
										})
										return layout.Dimensions{Size: image.Pt(sz, sz)}
									}),
									layout.Rigid(layout.Spacer{Width: unit.Dp(13)}.Layout),
									layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
										return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
											layout.Rigid(func(gtx layout.Context) layout.Dimensions {
												return a.lbl(gtx, s.title, 13, colWhite, font.Bold)
											}),
											layout.Rigid(layout.Spacer{Height: unit.Dp(3)}.Layout),
											layout.Rigid(func(gtx layout.Context) layout.Dimensions {
												return a.para(gtx, s.body, 12, colMuted, font.Normal, 3)
											}),
										)
									}),
								)
							})
						}))
					}
					return ch
				}()...)
			}),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.infoBox(gtx, "WHAT IT NEVER TOUCHES",
					"Only drives that Windows reports as removable are listed, and the disk Windows itself runs from is never touched. Every disk action is checked against the physical drive number before anything is written. M Repair Flash needs administrator rights because Windows only allows a raw disk write as an administrator.")
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.infoBox(gtx, "IF WINDOWS SAYS THE DRIVE IS IN USE",
					"Windows will not format a volume that another program is using. Close Explorer windows and anything showing that drive, then try again. A stick that Windows refuses to lock is usually still recoverable with the same repair after a reboot.")
			}),
		)
	})
}

func (a *App) infoBox(gtx layout.Context, title, body string) layout.Dimensions {
	w := gtx.Constraints.Max.X
	padX, padY := unit.Dp(16), unit.Dp(13)
	macro := recorderBegin(gtx)
	inner := layout.Inset{Top: padY, Bottom: padY, Left: padX, Right: padX}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.lbl(gtx, title, 9, colDim, font.Bold)
			}),
			layout.Rigid(layout.Spacer{Height: unit.Dp(7)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return a.para(gtx, body, 12, colText, font.Normal, 4)
			}),
		)
	})
	return finishPanel(gtx, macro, w, inner.Size.Y)
}
