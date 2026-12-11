//go:build !windows

package main

import (
	"os"
	"os/exec"
	"path/filepath"
)

// pickImages is the preview build's stand-in for the Windows file picker.
func pickImages() ([]string, error) {
	dir := os.Getenv("MPTP_PICK_DIR")
	if dir == "" {
		return nil, nil
	}
	ents, err := os.ReadDir(dir)
	if err != nil {
		return nil, nil
	}
	var out []string
	for _, e := range ents {
		if !e.IsDir() && isImagePath(e.Name()) {
			out = append(out, filepath.Join(dir, e.Name()))
		}
	}
	return out, nil
}

func savePDFAs(def string) (string, error) {
	if p := os.Getenv("MPTP_SAVE"); p != "" {
		return p, nil
	}
	return def, nil
}

func openPath(p string)   { exec.Command("xdg-open", p).Start() }
func revealPath(p string) { exec.Command("xdg-open", filepath.Dir(p)).Start() }
func startDropHook(ch chan []string) {}
