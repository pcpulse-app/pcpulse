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

// The preview build loads pictures from a folder so every screen can be
// captured for review; it is not part of the Windows build.
func init() {
	if s := os.Getenv("MPTP_SIZE"); s != "" {
		if i := strings.IndexByte(s, 'x'); i > 0 {
			w, _ := strconv.Atoi(s[:i])
			h, _ := strconv.Atoi(s[i+1:])
			if w > 200 && h > 200 {
				demoSize = &struct{ X, Y int }{w, h}
			}
		}
	}
	skipUpdateCheck = os.Getenv("MPTP_NO_UPDATE") != ""
	if v := os.Getenv("MPTP_SCALE"); v != "" {
		if f, err := strconv.ParseFloat(v, 32); err == nil && f >= 0.5 && f <= 4 {
			demoScale = float32(f)
		}
	}
	setupDemo = func(a *App) {
		dir := os.Getenv("MPTP_DEMO_DIR")
		if dir != "" {
			ents, _ := os.ReadDir(dir)
			var paths []string
			for _, e := range ents {
				if !e.IsDir() && isImagePath(e.Name()) {
					paths = append(paths, filepath.Join(dir, e.Name()))
				}
			}
			if len(paths) > 0 {
				a.addPaths(paths)
			}
		}
		if os.Getenv("MPTP_DEMO_BUILD") != "" {
			go func() {
				time.Sleep(1500 * time.Millisecond)
				a.startBuild()
			}()
		}
	}
}
