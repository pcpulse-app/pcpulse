package main

import (
	_ "embed"
	"bytes"
	"image"
	"image/png"

	"gioui.org/font"
	"gioui.org/font/opentype"
	"gioui.org/op/paint"
)

//go:embed assets/Quicksand-Regular.ttf
var fontRegular []byte

//go:embed assets/Quicksand-Medium.ttf
var fontMedium []byte

//go:embed assets/Quicksand-Bold.ttf
var fontBold []byte

//go:embed assets/icon.png
var iconPNG []byte

const faceName = "Quicksand"

func fontCollection() []font.FontFace {
	var out []font.FontFace
	add := func(b []byte, weight font.Weight) {
		f, err := opentype.Parse(b)
		if err != nil {
			return
		}
		out = append(out, font.FontFace{
			Font: font.Font{Typeface: faceName, Weight: weight},
			Face: f,
		})
	}
	add(fontRegular, font.Normal)
	add(fontMedium, font.Medium)
	add(fontBold, font.Bold)
	return out
}

func loadIconOp() paint.ImageOp {
	img, err := png.Decode(bytes.NewReader(iconPNG))
	if err != nil {
		return paint.NewImageOp(image.NewRGBA(image.Rect(0, 0, 1, 1)))
	}
	return paint.NewImageOp(img)
}
