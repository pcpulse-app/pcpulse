//go:build preview

package main

import (
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"time"
)

// demoSize lets the preview build open at another size, so the layout can be
// checked at the smallest window the program allows.
var demoSize *struct{ X, Y int }

// The preview build loads files from a folder and fills the fields so every
// screen can be captured for review; it is not part of the Windows build.
func init() {
	if s := os.Getenv("MRN_SIZE"); s != "" {
		if i := strings.IndexByte(s, 'x'); i > 0 {
			w, _ := strconv.Atoi(s[:i])
			h, _ := strconv.Atoi(s[i+1:])
			if w > 200 && h > 200 {
				demoSize = &struct{ X, Y int }{w, h}
			}
		}
	}
	skipUpdateCheck = os.Getenv("MRN_NO_UPDATE") != ""
	if v := os.Getenv("MRN_SCALE"); v != "" {
		if f, err := strconv.ParseFloat(v, 32); err == nil && f >= 0.5 && f <= 4 {
			demoScale = float32(f)
		}
	}
	setupDemo = func(a *App) {
		if os.Getenv("MRN_MODE") == "numbers" {
			a.mode = modeNumbers
		}
		if n := os.Getenv("MRN_NAME"); n != "" {
			a.edName.SetText(n)
		}
		if f := os.Getenv("MRN_FROM"); f != "" {
			a.edFrom.SetText(f)
		}
		if t := os.Getenv("MRN_TO"); t != "" {
			a.autoTo = false
			a.edTo.SetText(t)
		}
		if s := os.Getenv("MRN_SEP"); s != "" {
			if i, err := strconv.Atoi(s); err == nil && i >= 0 && i < len(sepNames) {
				a.sepIdx = i
			}
		}
		if os.Getenv("MRN_NOPAD") != "" {
			a.pad = false
		}
		dir := os.Getenv("MRN_DEMO_DIR")
		if dir != "" {
			ents, _ := os.ReadDir(dir)
			var paths []string
			for _, e := range ents {
				if !e.IsDir() {
					paths = append(paths, filepath.Join(dir, e.Name()))
				}
			}
			if len(paths) > 0 {
				a.addPaths(paths)
			}
		}
		switch os.Getenv("MRN_DEMO") {
		case "done":
			go func() {
				time.Sleep(1200 * time.Millisecond)
				a.startRename()
			}()
		}
	}
}
