package main

import (
	"image"
	"image/color"
	"time"

	"gioui.org/f32"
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

var (
	colBG     = color.NRGBA{0x0B, 0x0B, 0x0B, 0xFF}
	colPanel  = color.NRGBA{0x13, 0x13, 0x13, 0xFF}
	colPanel2 = color.NRGBA{0x1B, 0x1B, 0x1B, 0xFF}
	colPanel3 = color.NRGBA{0x22, 0x22, 0x22, 0xFF}
	colLine   = color.NRGBA{0x2B, 0x2B, 0x2B, 0xFF}
	colRed    = color.NRGBA{0xE1, 0x1D, 0x2E, 0xFF}
	colRedDark = color.NRGBA{0x2A, 0x0B, 0x0F, 0xFF}
	colWhite  = color.NRGBA{0xFF, 0xFF, 0xFF, 0xFF}
	colText   = color.NRGBA{0xE9, 0xE9, 0xE9, 0xFF}
	colMuted  = color.NRGBA{0x9B, 0x9B, 0x9B, 0xFF}
	colDim    = color.NRGBA{0x6C, 0x6C, 0x6C, 0xFF}
	colGreen  = color.NRGBA{0x46, 0xC2, 0x6A, 0xFF}
	colAmber  = color.NRGBA{0xE2, 0xA0, 0x33, 0xFF}
)

func alpha(c color.NRGBA, a uint8) color.NRGBA {
	c.A = a
	return c
}

func fillRR(gtx layout.Context, r image.Rectangle, rad int, c color.NRGBA) {
	defer clip.RRect{Rect: r, NW: rad, NE: rad, SE: rad, SW: rad}.Push(gtx.Ops).Pop()
	paint.Fill(gtx.Ops, c)
}

func strokeRR(gtx layout.Context, r image.Rectangle, rad int, w float32, c color.NRGBA) {
	p := clip.RRect{Rect: r, NW: rad, NE: rad, SE: rad, SW: rad}.Path(gtx.Ops)
	defer clip.Stroke{Path: p, Width: w}.Op().Push(gtx.Ops).Pop()
	paint.Fill(gtx.Ops, c)
}

func fillRect(gtx layout.Context, r image.Rectangle, c color.NRGBA) {
	defer clip.Rect(r).Push(gtx.Ops).Pop()
	paint.Fill(gtx.Ops, c)
}

// fixedRow lays out one row of a fixed height with its content centred
// vertically. Stack clears the minimum constraint, so a single-line label keeps
// its own height instead of being stretched to the row height and painted
// against the top edge of the row.
func fixedRow(gtx layout.Context, h int, w layout.Widget) layout.Dimensions {
	gtx.Constraints = layout.Exact(image.Pt(gtx.Constraints.Max.X, h))
	layout.Stack{Alignment: layout.W}.Layout(gtx, layout.Stacked(w))
	return layout.Dimensions{Size: image.Pt(gtx.Constraints.Max.X, h)}
}

// lbl draws one line of text, cut with an ellipsis if it does not fit.
func (a *App) lbl(gtx layout.Context, s string, size unit.Sp, c color.NRGBA, w font.Weight) layout.Dimensions {
	l := material.Label(a.th, size, s)
	l.Color = c
	l.Font.Typeface = faceName
	l.Font.Weight = w
	l.MaxLines = 1
	l.Truncator = "…"
	return l.Layout(gtx)
}

// para draws text that may wrap over maxLines.
func (a *App) para(gtx layout.Context, s string, size unit.Sp, c color.NRGBA, w font.Weight, maxLines int) layout.Dimensions {
	l := material.Label(a.th, size, s)
	l.Color = c
	l.Font.Typeface = faceName
	l.Font.Weight = w
	l.MaxLines = maxLines
	l.WrapPolicy = text.WrapWords
	l.Truncator = "…"
	return l.Layout(gtx)
}

func (a *App) lblAt(gtx layout.Context, s string, size unit.Sp, c color.NRGBA, w font.Weight, align text.Alignment) layout.Dimensions {
	l := material.Label(a.th, size, s)
	l.Color = c
	l.Font.Typeface = faceName
	l.Font.Weight = w
	l.Alignment = align
	l.MaxLines = 1
	l.Truncator = "…"
	return l.Layout(gtx)
}

type btnKind int

const (
	bPrimary btnKind = iota
	bGhost
	bQuiet
	bDanger
)

// btn draws a button. Width and height are in dp.
func (a *App) btn(gtx layout.Context, clk *widget.Clickable, label string, wDp, hDp float32, kind btnKind, enabled bool) layout.Dimensions {
	w, h := gtx.Dp(unit.Dp(wDp)), gtx.Dp(unit.Dp(hDp))
	rad := gtx.Dp(unit.Dp(7))
	return clk.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints = layout.Exact(image.Pt(w, h))
		r := image.Rect(0, 0, w, h)
		var bg, fg color.NRGBA
		var border color.NRGBA
		switch kind {
		case bPrimary:
			bg, fg = colRed, colWhite
		case bDanger:
			bg, fg = colRed, colWhite
		case bGhost:
			bg, fg, border = colPanel2, colText, colLine
		case bQuiet:
			bg, fg = color.NRGBA{}, colMuted
		}
		if !enabled {
			bg = colPanel
			fg = colDim
			border = colLine
		}
		if bg.A > 0 {
			fillRR(gtx, r, rad, bg)
		}
		if border.A > 0 {
			strokeRR(gtx, r, rad, float32(gtx.Dp(unit.Dp(1))), border)
		}
		if enabled && clk.Hovered() {
			fillRR(gtx, r, rad, color.NRGBA{0xFF, 0xFF, 0xFF, 0x10})
		}
		c := gtx
		c.Constraints = layout.Exact(image.Pt(w, h))
		layout.Center.Layout(c, func(gtx layout.Context) layout.Dimensions {
			return a.lbl(gtx, label, 13, fg, font.Medium)
		})
		return layout.Dimensions{Size: image.Pt(w, h)}
	})
}

// chip draws a small rounded status pill and returns its width.
func (a *App) chip(gtx layout.Context, label string, c color.NRGBA) layout.Dimensions {
	h := gtx.Dp(unit.Dp(21))
	pad := gtx.Dp(unit.Dp(9))
	macro := op.Record(gtx.Ops)
	mgtx := gtx
	mgtx.Constraints = layout.Constraints{Max: image.Pt(gtx.Constraints.Max.X, h)}
	d := a.lbl(mgtx, label, 10, c, font.Bold)
	call := macro.Stop()
	w := d.Size.X + 2*pad
	fillRR(gtx, image.Rect(0, 0, w, h), h/2, alpha(c, 0x24))
	defer op.Offset(image.Pt(pad, (h-d.Size.Y)/2)).Push(gtx.Ops).Pop()
	call.Add(gtx.Ops)
	return layout.Dimensions{Size: image.Pt(w, h)}
}

// checkGlyph draws a tick inside r.
func checkGlyph(gtx layout.Context, r image.Rectangle, c color.NRGBA) {
	var p clip.Path
	p.Begin(gtx.Ops)
	w, h := float32(r.Dx()), float32(r.Dy())
	x, y := float32(r.Min.X), float32(r.Min.Y)
	p.MoveTo(f32.Pt(x+w*0.22, y+h*0.52))
	p.LineTo(f32.Pt(x+w*0.43, y+h*0.72))
	p.LineTo(f32.Pt(x+w*0.79, y+h*0.29))
	defer clip.Stroke{Path: p.End(), Width: float32(gtx.Dp(unit.Dp(2)))}.Op().Push(gtx.Ops).Pop()
	paint.Fill(gtx.Ops, c)
}

// check draws a checkbox row with a label.
func (a *App) check(gtx layout.Context, clk *widget.Clickable, label string, on bool, enabled bool) layout.Dimensions {
	return clk.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		box := gtx.Dp(unit.Dp(18))
		gtx.Constraints.Min.Y = gtx.Dp(unit.Dp(26))
		return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints = layout.Exact(image.Pt(box, box))
				r := image.Rect(0, 0, box, box)
				rad := gtx.Dp(unit.Dp(4))
				if on {
					fillRR(gtx, r, rad, colRed)
					checkGlyph(gtx, r, colWhite)
				} else {
					strokeRR(gtx, r, rad, float32(gtx.Dp(unit.Dp(1))), colLine)
				}
				return layout.Dimensions{Size: image.Pt(box, box)}
			}),
			layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				c := colText
				if !enabled {
					c = colDim
				}
				return a.lbl(gtx, label, 13, c, font.Normal)
			}),
		)
	})
}

// seg draws a segmented control and reports the index the user picked, or -1.
func (a *App) seg(gtx layout.Context, clks []*widget.Clickable, labels []string, sel int, segW float32, enabled bool) int {
	picked := -1
	h := gtx.Dp(unit.Dp(34))
	layout.Flex{Axis: layout.Horizontal}.Layout(gtx, func() []layout.FlexChild {
		ch := make([]layout.FlexChild, 0, len(labels))
		for i := range labels {
			i := i
			ch = append(ch, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				w := gtx.Dp(unit.Dp(segW))
				d := clks[i].Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints = layout.Exact(image.Pt(w, h))
					r := image.Rect(0, 0, w, h)
					rad := gtx.Dp(unit.Dp(6))
					if i == sel {
						fillRR(gtx, r, rad, colRed)
					} else {
						fillRR(gtx, r, rad, colPanel2)
						if enabled && clks[i].Hovered() {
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
						return a.lbl(gtx, labels[i], 12, fg, font.Medium)
					})
					return layout.Dimensions{Size: image.Pt(w, h)}
				})
				return layout.Dimensions{Size: image.Pt(d.Size.X+gtx.Dp(unit.Dp(6)), d.Size.Y)}
			}))
		}
		return ch
	}()...)
	for i := range clks {
		if enabled && clks[i].Clicked(gtx) {
			picked = i
		}
	}
	return picked
}

// bar draws a progress bar with a light sweeping through the filled part, so
// progress reads as movement rather than a number.
func (a *App) bar(gtx layout.Context, frac float32, w, h int) layout.Dimensions {
	if frac < 0 {
		frac = 0
	}
	if frac > 1 {
		frac = 1
	}
	rad := h / 2
	fillRR(gtx, image.Rect(0, 0, w, h), rad, colPanel3)
	fw := int(float32(w) * frac)
	if fw > 2 {
		defer clip.RRect{Rect: image.Rect(0, 0, fw, h), NW: rad, NE: rad, SE: rad, SW: rad}.Push(gtx.Ops).Pop()
		paint.Fill(gtx.Ops, colRed)
		phase := float32(time.Now().UnixMilli()%1300) / 1300
		bandW := w / 5
		x := int(phase*float32(w+bandW)) - bandW
		fillRect(gtx, image.Rect(x, 0, x+bandW, h), color.NRGBA{0xFF, 0xFF, 0xFF, 0x26})
	}
	return layout.Dimensions{Size: image.Pt(w, h)}
}

// barIndet draws a bar for work whose length is not known yet.
func (a *App) barIndet(gtx layout.Context, w, h int) layout.Dimensions {
	rad := h / 2
	fillRR(gtx, image.Rect(0, 0, w, h), rad, colPanel3)
	phase := float32(time.Now().UnixMilli()%1400) / 1400
	segW := w / 4
	x := int(phase*float32(w+segW)) - segW
	defer clip.RRect{Rect: image.Rect(0, 0, w, h), NW: rad, NE: rad, SE: rad, SW: rad}.Push(gtx.Ops).Pop()
	fillRR(gtx, image.Rect(x, 0, x+segW, h), rad, colRed)
	return layout.Dimensions{Size: image.Pt(w, h)}
}

func widgetImage(op paint.ImageOp) widget.Image {
	return widget.Image{Src: op, Fit: widget.Contain}
}

func recorderBegin(gtx layout.Context) op.MacroOp { return op.Record(gtx.Ops) }

// finishPanel paints the panel behind content that was recorded first, so the
// panel can size itself to the content it holds.
func finishPanel(gtx layout.Context, macro op.MacroOp, w, h int) layout.Dimensions {
	call := macro.Stop()
	panelBG(gtx, w, h)
	call.Add(gtx.Ops)
	return layout.Dimensions{Size: image.Pt(w, h)}
}

func finishPanelColored(gtx layout.Context, macro op.MacroOp, w, h int, bg, border color.NRGBA) layout.Dimensions {
	call := macro.Stop()
	r := image.Rect(0, 0, w, h)
	rad := gtx.Dp(unit.Dp(10))
	fillRR(gtx, r, rad, bg)
	if border.A > 0 {
		strokeRR(gtx, r, rad, float32(gtx.Dp(unit.Dp(1))), border)
	}
	call.Add(gtx.Ops)
	return layout.Dimensions{Size: image.Pt(w, h)}
}

func panelBG(gtx layout.Context, w, h int) {
	r := image.Rect(0, 0, w, h)
	rad := gtx.Dp(unit.Dp(10))
	fillRR(gtx, r, rad, colPanel)
	strokeRR(gtx, r, rad, float32(gtx.Dp(unit.Dp(1))), colLine)
}

func fixedW(gtx layout.Context, w int, f layout.Widget) layout.Dimensions {
	gtx.Constraints.Min.X = w
	gtx.Constraints.Max.X = w
	return f(gtx)
}

func fixedH(gtx layout.Context, h int, f layout.Widget) layout.Dimensions {
	gtx.Constraints.Min.Y = h
	gtx.Constraints.Max.Y = h
	return f(gtx)
}
