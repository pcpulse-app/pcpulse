package main

import (
	"fmt"
	"image"
	_ "image/gif"
	_ "image/jpeg"
	_ "image/png"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"unicode/utf16"

	_ "golang.org/x/image/bmp"
	_ "golang.org/x/image/tiff"
	_ "golang.org/x/image/webp"
)

// ImgFile is one picture waiting to go into the PDF.
type ImgFile struct {
	Path  string
	Name  string
	Dir   string
	Size  int64
	W, H  int
	Err   string
	Reads int // number of pictures that share this number in the name, unused
}

var imgExts = map[string]bool{
	".jpg": true, ".jpeg": true, ".jpe": true, ".jfif": true,
	".png": true, ".webp": true, ".bmp": true, ".gif": true,
	".tif": true, ".tiff": true,
}

func isImagePath(p string) bool {
	return imgExts[strings.ToLower(filepath.Ext(p))]
}

// imageFilter is the Windows file dialog filter string.
func imageFilter() [][2]string {
	return [][2]string{
		{"Images", "*.jpg;*.jpeg;*.jpe;*.jfif;*.png;*.webp;*.bmp;*.gif;*.tif;*.tiff"},
		{"JPEG pictures", "*.jpg;*.jpeg;*.jpe;*.jfif"},
		{"PNG pictures", "*.png"},
		{"WebP pictures", "*.webp"},
		{"All files", "*.*"},
	}
}

// makeImgFile reads what the app needs to know about one picture.
func makeImgFile(p string) ImgFile {
	f := ImgFile{Path: p, Name: filepath.Base(p), Dir: filepath.Dir(p)}
	if st, err := os.Stat(p); err == nil {
		f.Size = st.Size()
	}
	cfg, _, err := image.DecodeConfig(mustOpen(p))
	if err != nil {
		f.Err = "cannot be read as a picture"
	} else {
		f.W, f.H = cfg.Width, cfg.Height
	}
	return f
}

func mustOpen(p string) *os.File {
	f, err := os.Open(p)
	if err != nil {
		return nil
	}
	return f
}

// naturalLess orders names the way a person reads them: the number in the name
// counts as a number, so 2 comes before 10 and 9.jpg before 10.jpg. Zero
// padding makes no difference: 1, 01, 001 and 0001 all count as the same one.
func naturalLess(a, b string) bool {
	ra, rb := []rune(strings.ToLower(a)), []rune(strings.ToLower(b))
	i, j := 0, 0
	for i < len(ra) && j < len(rb) {
		da, db := isDigit(ra[i]), isDigit(rb[j])
		switch {
		case da && db:
			si, sj := i, j
			for i < len(ra) && isDigit(ra[i]) {
				i++
			}
			for j < len(rb) && isDigit(rb[j]) {
				j++
			}
			na, nb := strings.TrimLeft(string(ra[si:i]), "0"), strings.TrimLeft(string(rb[sj:j]), "0")
			if len(na) != len(nb) {
				return len(na) < len(nb)
			}
			if na != nb {
				return na < nb
			}
			// same number, different padding: the shorter run comes first
			if i-si != j-sj {
				return i-si < j-sj
			}
		case da != db:
			// a digit sorts before a letter at the same place
			return da
		default:
			if ra[i] != rb[j] {
				return ra[i] < rb[j]
			}
			i++
			j++
		}
	}
	return len(ra)-i < len(rb)-j
}

func isDigit(r rune) bool { return r >= '0' && r <= '9' }

// sortFiles puts the pictures in reading order: by the number in the name.
func sortFiles(fs []ImgFile) {
	sort.SliceStable(fs, func(i, j int) bool {
		if naturalLess(fs[i].Name, fs[j].Name) {
			return true
		}
		if naturalLess(fs[j].Name, fs[i].Name) {
			return false
		}
		if fs[i].Dir != fs[j].Dir {
			return naturalLess(fs[i].Dir, fs[j].Dir)
		}
		return fs[i].Path < fs[j].Path
	})
}

// plural gives "1 picture" / "3 pictures".
func plural(n int, word string) string {
	if n == 1 {
		return "1 " + word
	}
	return fmt.Sprintf("%d %ss", n, word)
}

func totalBytes(fs []ImgFile) int64 {
	var n int64
	for _, f := range fs {
		n += f.Size
	}
	return n
}

func sizeText(n int64) string {
	switch {
	case n >= 1<<30:
		return trimFloat(float64(n)/(1<<30)) + " GB"
	case n >= 1<<20:
		return trimFloat(float64(n)/(1<<20)) + " MB"
	case n >= 1<<10:
		return trimFloat(float64(n)/(1<<10)) + " KB"
	}
	return trimFloat(float64(n)) + " B"
}

func trimFloat(f float64) string {
	s := strings.TrimRight(strings.TrimRight(strconvF(f, 1), "0"), ".")
	if s == "" {
		return "0"
	}
	return s
}

func utf16ToString(u []uint16) string { return string(utf16.Decode(u)) }
