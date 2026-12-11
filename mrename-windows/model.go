package main

import (
	"os"
	"path/filepath"
	"sort"
	"strconv"
	"strings"
	"time"
)

// sepList are the four ways to join the name and the number. The first is a
// space, which is what a plain rename reads like: "Holiday 001.jpg".
var sepList = []string{" ", "_", "-", ""}

var sepNames = []string{"Space", "Underscore", "Dash", "None"}

// The two things a file can be renamed with: a name the user types, with the
// numbers filled in beside it, or the numbers alone.
const (
	modeText = iota
	modeNumbers
)

type FileItem struct {
	Path string
	Dir  string
	Name string
	Ext  string
	Size int64
	Mod  time.Time
}

func makeFileItem(p string) FileItem {
	f := FileItem{Path: p, Dir: filepath.Dir(p), Name: filepath.Base(p), Ext: filepath.Ext(p)}
	if st, err := os.Stat(p); err == nil {
		f.Size = st.Size()
		f.Mod = st.ModTime()
	}
	return f
}

func isAnyFile(p string) bool {
	st, err := os.Stat(p)
	return err == nil && !st.IsDir()
}

// PlanItem is one file and the name it would get.
type PlanItem struct {
	From string // the name it has now
	To   string // the full path it would get
	New  string // the file name it would get
	Num  int    // the number used, 0 when the file is left alone
	Skip string // why this file is left alone, empty when it will be renamed
}

// Settings is what the mode, the fields and the two switches say right now.
type Settings struct {
	Mode int
	Base string
	Sep  string
	From int
	To   int
	Pad  bool
	Bad  string // what stops the rename, empty when it can go
}

func (s Settings) width() int {
	if !s.Pad {
		return 0
	}
	w := len(strconv.Itoa(s.From))
	if t := len(strconv.Itoa(s.To)); t > w {
		w = t
	}
	return w
}

func (s Settings) numbersOnly() bool { return s.Mode == modeNumbers }

// nameFor builds the name one file gets: the name, the separator, the number
// (padded when asked) and the extension it already had. In numbers mode there
// is no name and no separator, only the number.
func (s Settings) nameFor(num int, ext string) string {
	n := strconv.Itoa(num)
	if w := s.width(); w > len(n) {
		n = strings.Repeat("0", w-len(n)) + n
	}
	if s.numbersOnly() {
		return n + ext
	}
	return s.Base + s.Sep + n + ext
}

// plan works out the new name of every file. Files that have no number left in
// the range, or that cannot be named, are marked and keep their names.
func plan(files []FileItem, s Settings) []PlanItem {
	out := make([]PlanItem, len(files))
	for i, f := range files {
		it := PlanItem{From: f.Name}
		num := s.From + i
		switch {
		case s.Bad != "":
			it.Skip = s.Bad
		case !s.numbersOnly() && s.Base == "":
			it.Skip = "no name"
		case num > s.To:
			it.Skip = "past the last number"
		default:
			it.Num = num
			it.New = s.nameFor(num, f.Ext)
			it.To = filepath.Join(f.Dir, it.New)
		}
		out[i] = it
	}
	return out
}

// naturalLess orders names the way a person reads them: 2 before 10, and
// IMG_9 before IMG_10.
func naturalLess(a, b string) bool {
	ia, ib := 0, 0
	for ia < len(a) && ib < len(b) {
		ca, cb := a[ia], b[ib]
		da := ca >= '0' && ca <= '9'
		db := cb >= '0' && cb <= '9'
		if da && db {
			ja, jb := ia, ib
			for ja < len(a) && a[ja] >= '0' && a[ja] <= '9' {
				ja++
			}
			for jb < len(b) && b[jb] >= '0' && b[jb] <= '9' {
				jb++
			}
			na, _ := strconv.Atoi(a[ia:ja])
			nb, _ := strconv.Atoi(b[ib:jb])
			if na != nb {
				return na < nb
			}
			ia, ib = ja, jb
			continue
		}
		la, lb := strings.ToLower(string(ca)), strings.ToLower(string(cb))
		if la != lb {
			return la < lb
		}
		ia++
		ib++
	}
	return len(a) < len(b)
}

func sortFiles(files []FileItem) {
	sort.SliceStable(files, func(i, j int) bool { return naturalLess(files[i].Name, files[j].Name) })
}

func plural(n int, word string) string {
	if n == 1 {
		return "1 " + word
	}
	return strconv.Itoa(n) + " " + word + "s"
}
