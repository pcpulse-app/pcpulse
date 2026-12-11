package main

import (
	"bufio"
	"bytes"
	"errors"
	"fmt"
	"image"
	"image/color"
	"image/draw"
	"image/jpeg"
	"io"
	"os"
	"path/filepath"
	"strings"
	"time"

	_ "image/gif"
	_ "image/png"

	_ "golang.org/x/image/bmp"
	_ "golang.org/x/image/tiff"
	_ "golang.org/x/image/webp"
)

const (
	a4W = 595.28
	a4H = 841.89
)

// BuildResult describes a finished PDF.
type BuildResult struct {
	Path  string
	Pages int
	Bytes int64
	Skip  []string
}

type imgSrc struct {
	data []byte // JPEG bytes ready to embed
	w, h int
	gray bool
}

// countingWriter keeps the byte position so the cross reference table can be
// written without holding the whole file in memory.
type countingWriter struct {
	pos int64
}

type pdfDoc struct {
	bw   *bufio.Writer
	cw   *countingWriter
	offs []int64
}

func newPDFDoc(w io.Writer, objects int) *pdfDoc {
	bw := bufio.NewWriterSize(w, 1<<16)
	return &pdfDoc{bw: bw, cw: &countingWriter{}, offs: make([]int64, objects+1)}
}

func (d *pdfDoc) s(str string) error {
	n, err := d.bw.WriteString(str)
	d.cw.pos += int64(n)
	return err
}

func (d *pdfDoc) raw(b []byte) error {
	n, err := d.bw.Write(b)
	d.cw.pos += int64(n)
	return err
}

// begin marks the offset of object n.
func (d *pdfDoc) begin(n int) error {
	d.offs[n] = d.cw.pos
	return d.s(fmt.Sprintf("%d 0 obj\n", n))
}

func (d *pdfDoc) end() error { return d.s("endobj\n") }

// finish writes the cross reference table and the trailer.
func (d *pdfDoc) finish(root, info int) error {
	start := d.cw.pos
	if err := d.s("xref\n"); err != nil {
		return err
	}
	if err := d.s(fmt.Sprintf("0 %d\n", len(d.offs))); err != nil {
		return err
	}
	if err := d.s("0000000000 65535 f \n"); err != nil {
		return err
	}
	for i := 1; i < len(d.offs); i++ {
		if err := d.s(fmt.Sprintf("%010d 00000 n \n", d.offs[i])); err != nil {
			return err
		}
	}
	if err := d.s(fmt.Sprintf("trailer\n<< /Size %d /Root %d 0 R /Info %d 0 R >>\nstartxref\n%d\n%%%%EOF\n", len(d.offs), root, info, start)); err != nil {
		return err
	}
	return d.bw.Flush()
}

// buildPDF writes one PDF holding every picture, one picture per page.
func buildPDF(dst string, files []ImgFile, a4 bool, prog func(done, total int), cancelled func() bool) (BuildResult, error) {
	res := BuildResult{Path: dst}

	// First pass: which pictures can be read at all. Only the header of each
	// file is read, so a hundred pictures cost almost nothing.
	items := make([]ImgFile, 0, len(files))
	for _, fl := range files {
		cfg, err := imageSize(fl.Path)
		if err != nil || cfg.Width <= 0 || cfg.Height <= 0 {
			res.Skip = append(res.Skip, fl.Name)
			continue
		}
		items = append(items, fl)
	}
	n := len(items)
	if n == 0 {
		return res, errors.New("none of these pictures could be read")
	}

	tmp := dst + ".part"
	f, err := os.Create(tmp)
	if err != nil {
		return res, errors.New("cannot write the PDF there. Pick another folder")
	}
	done := false
	defer func() {
		f.Close()
		if !done {
			os.Remove(tmp)
		}
	}()

	infoObj := 2 + 3*n + 1
	doc := newPDFDoc(f, infoObj)
	if err := doc.s("%PDF-1.7\n%\xe2\xe3\xcf\xd3\n"); err != nil {
		return res, err
	}

	if err := doc.begin(1); err != nil {
		return res, err
	}
	if err := doc.s("<< /Type /Catalog /Pages 2 0 R >>\n"); err != nil {
		return res, err
	}
	if err := doc.end(); err != nil {
		return res, err
	}

	var kids strings.Builder
	kids.WriteString(fmt.Sprintf("<< /Type /Pages /Count %d /Kids [", n))
	for i := 0; i < n; i++ {
		kids.WriteString(fmt.Sprintf("%d 0 R ", 3+3*i))
	}
	kids.WriteString("] >>\n")
	if err := doc.begin(2); err != nil {
		return res, err
	}
	if err := doc.s(kids.String()); err != nil {
		return res, err
	}
	if err := doc.end(); err != nil {
		return res, err
	}

	for i, fl := range items {
		if cancelled != nil && cancelled() {
			return res, errors.New("cancelled")
		}
		if prog != nil {
			prog(i, n)
		}
		src, err := loadForPDF(fl.Path)
		if err != nil {
			src = blankPage()
			res.Skip = append(res.Skip, fl.Name)
		}
		pageObj, contObj, imgObj := 3+3*i, 4+3*i, 5+3*i
		iw, ih := float64(src.w), float64(src.h)
		var pw, ph, dw, dh, x, y float64
		if a4 {
			if iw > ih {
				pw, ph = a4H, a4W
			} else {
				pw, ph = a4W, a4H
			}
			k := pw / iw
			if ih*k > ph {
				k = ph / ih
			}
			dw, dh = iw*k, ih*k
			x, y = (pw-dw)/2, (ph-dh)/2
		} else {
			pw, ph = iw, ih
			dw, dh = iw, ih
		}
		cs := "/DeviceRGB"
		if src.gray {
			cs = "/DeviceGray"
		}
		if err := doc.begin(pageObj); err != nil {
			return res, err
		}
		if err := doc.s(fmt.Sprintf("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %s %s] /Resources << /XObject << /Im0 %d 0 R >> >> /Contents %d 0 R >>\n",
			num(pw), num(ph), imgObj, contObj)); err != nil {
			return res, err
		}
		if err := doc.end(); err != nil {
			return res, err
		}
		content := fmt.Sprintf("q\n%s 0 0 %s %s %s cm\n/Im0 Do\nQ\n", num(dw), num(dh), num(x), num(y))
		if err := doc.begin(contObj); err != nil {
			return res, err
		}
		if err := doc.s(fmt.Sprintf("<< /Length %d >>\nstream\n", len(content))); err != nil {
			return res, err
		}
		if err := doc.s(content); err != nil {
			return res, err
		}
		if err := doc.s("endstream\n"); err != nil {
			return res, err
		}
		if err := doc.end(); err != nil {
			return res, err
		}
		if err := doc.begin(imgObj); err != nil {
			return res, err
		}
		if err := doc.s(fmt.Sprintf("<< /Type /XObject /Subtype /Image /Width %d /Height %d /ColorSpace %s /BitsPerComponent 8 /Filter /DCTDecode /Length %d >>\nstream\n",
			src.w, src.h, cs, len(src.data))); err != nil {
			return res, err
		}
		if err := doc.raw(src.data); err != nil {
			return res, err
		}
		if err := doc.s("\nendstream\n"); err != nil {
			return res, err
		}
		if err := doc.end(); err != nil {
			return res, err
		}
	}

	if err := doc.begin(infoObj); err != nil {
		return res, err
	}
	if err := doc.s(fmt.Sprintf("<< /Producer (M P to P %s) /Creator (M P to P %s) /CreationDate (D:%s) >>\n",
		appVersion, appVersion, time.Now().Format("20060102150405"))); err != nil {
		return res, err
	}
	if err := doc.end(); err != nil {
		return res, err
	}
	if err := doc.finish(1, infoObj); err != nil {
		return res, err
	}
	if prog != nil {
		prog(n, n)
	}
	if err := f.Close(); err != nil {
		return res, err
	}
	if err := os.Rename(tmp, dst); err != nil {
		return res, errors.New("cannot save the PDF there. Pick another folder")
	}
	st, _ := os.Stat(dst)
	res.Pages = n
	res.Bytes = st.Size()
	done = true
	return res, nil
}

// imageSize reads only the header of a picture.
func imageSize(path string) (image.Config, error) {
	f, err := os.Open(path)
	if err != nil {
		return image.Config{}, err
	}
	defer f.Close()
	cfg, _, err := image.DecodeConfig(f)
	return cfg, err
}

// blankPage keeps the page count right when a picture passes the header check
// but cannot be decoded.
func blankPage() *imgSrc {
	var buf bytes.Buffer
	img := image.NewRGBA(image.Rect(0, 0, 8, 8))
	draw.Draw(img, img.Bounds(), &image.Uniform{color.White}, image.Point{}, draw.Src)
	enc := jpeg.Options{Quality: 80}
	jpeg.Encode(&buf, img, &enc)
	return &imgSrc{data: buf.Bytes(), w: 8, h: 8}
}

func num(f float64) string {
	s := fmt.Sprintf("%.2f", f)
	s = strings.TrimRight(s, "0")
	s = strings.TrimRight(s, ".")
	if s == "" || s == "-" {
		return "0"
	}
	return s
}

// loadForPDF returns JPEG bytes for one picture, without changing a JPEG that
// is already stored the right way up.
func loadForPDF(path string) (*imgSrc, error) {
	ext := strings.ToLower(filepath.Ext(path))
	if ext == ".jpg" || ext == ".jpeg" || ext == ".jpe" || ext == ".jfif" {
		data, err := os.ReadFile(path)
		if err == nil {
			cfg, err2 := jpeg.DecodeConfig(bytes.NewReader(data))
			if err2 == nil && exifOrientation(data) == 1 {
				gray := cfg.ColorModel == color.GrayModel || cfg.ColorModel == color.Gray16Model
				if gray || cfg.ColorModel == color.YCbCrModel {
					return &imgSrc{data: data, w: cfg.Width, h: cfg.Height, gray: gray}, nil
				}
			}
		}
	}
	img, err := decodeAny(path)
	if err != nil {
		return nil, err
	}
	if o := exifOrientationOfFile(path); o != 1 {
		img = orientImage(img, o)
	}
	// Transparency goes onto white, the way a printed page would look.
	b := img.Bounds()
	flat := image.NewRGBA(image.Rect(0, 0, b.Dx(), b.Dy()))
	draw.Draw(flat, flat.Bounds(), &image.Uniform{color.White}, image.Point{}, draw.Src)
	draw.Draw(flat, flat.Bounds(), img, b.Min, draw.Over)

	var buf bytes.Buffer
	enc := jpeg.Options{Quality: 92}
	if err := jpeg.Encode(&buf, flat, &enc); err != nil {
		return nil, err
	}
	return &imgSrc{data: buf.Bytes(), w: b.Dx(), h: b.Dy()}, nil
}

func decodeAny(path string) (image.Image, error) {
	f, err := os.Open(path)
	if err != nil {
		return nil, err
	}
	defer f.Close()
	img, _, err := image.Decode(f)
	return img, err
}

// exifOrientationOfFile reads the orientation tag from a JPEG file.
func exifOrientationOfFile(path string) int {
	data, err := os.ReadFile(path)
	if err != nil {
		return 1
	}
	return exifOrientation(data)
}

// exifOrientation finds the EXIF orientation tag in a JPEG. 1 means upright.
func exifOrientation(b []byte) int {
	if len(b) < 4 || b[0] != 0xFF || b[1] != 0xD8 {
		return 1
	}
	i := 2
	for i+4 <= len(b) {
		if b[i] != 0xFF {
			i++
			continue
		}
		marker := b[i+1]
		if marker == 0xD8 || marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7) {
			i += 2
			continue
		}
		if marker == 0xDA || marker == 0xD9 {
			break
		}
		segLen := int(b[i+2])<<8 | int(b[i+3])
		if segLen < 2 || i+2+segLen > len(b) {
			break
		}
		seg := b[i+4 : i+2+segLen]
		if marker == 0xE1 && len(seg) > 14 && string(seg[:6]) == "Exif\x00\x00" {
			if o := tiffOrientation(seg[6:]); o != 0 {
				return o
			}
			return 1
		}
		i += 2 + segLen
	}
	return 1
}

func tiffOrientation(t []byte) int {
	if len(t) < 8 {
		return 0
	}
	var bo binaryOrder
	switch {
	case t[0] == 'I' && t[1] == 'I':
		bo = little
	case t[0] == 'M' && t[1] == 'M':
		bo = big
	default:
		return 0
	}
	if bo.u16(t[2:]) != 42 {
		return 0
	}
	ifd := int(bo.u32(t[4:]))
	if ifd+2 > len(t) {
		return 0
	}
	count := int(bo.u16(t[ifd:]))
	for k := 0; k < count; k++ {
		off := ifd + 2 + k*12
		if off+12 > len(t) {
			return 0
		}
		if bo.u16(t[off:]) == 0x0112 {
			return int(bo.u16(t[off+8:]))
		}
	}
	return 0
}

type binaryOrder int

const (
	little binaryOrder = iota
	big
)

func (o binaryOrder) u16(b []byte) uint16 {
	if o == little {
		return uint16(b[0]) | uint16(b[1])<<8
	}
	return uint16(b[0])<<8 | uint16(b[1])
}

func (o binaryOrder) u32(b []byte) uint32 {
	if o == little {
		return uint32(b[0]) | uint32(b[1])<<8 | uint32(b[2])<<16 | uint32(b[3])<<24
	}
	return uint32(b[0])<<24 | uint32(b[1])<<16 | uint32(b[2])<<8 | uint32(b[3])
}

// orientImage turns a picture the way the EXIF tag asks.
func orientImage(img image.Image, o int) image.Image {
	if o < 2 || o > 8 {
		return img
	}
	b := img.Bounds()
	w, h := b.Dx(), b.Dy()
	sw, sh := w, h
	if o >= 5 {
		sw, sh = h, w
	}
	dst := image.NewRGBA(image.Rect(0, 0, sw, sh))
	for y := 0; y < h; y++ {
		for x := 0; x < w; x++ {
			var nx, ny int
			switch o {
			case 2:
				nx, ny = w-1-x, y
			case 3:
				nx, ny = w-1-x, h-1-y
			case 4:
				nx, ny = x, h-1-y
			case 5:
				nx, ny = y, x
			case 6:
				nx, ny = h-1-y, x
			case 7:
				nx, ny = h-1-y, w-1-x
			case 8:
				nx, ny = y, w-1-x
			}
			dst.Set(nx, ny, img.At(b.Min.X+x, b.Min.Y+y))
		}
	}
	return dst
}
