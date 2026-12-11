package main

import (
	"path/filepath"
	"unicode/utf16"
)

func utf16ToString(b []uint16) string { return string(utf16.Decode(b)) }

// parseMultiFiles reads the buffer a multi select dialog leaves behind: the
// folder first, then the names picked inside it.
func parseMultiFiles(buf []uint16) []string {
	var parts []string
	start := 0
	for i, c := range buf {
		if c == 0 {
			if i == start {
				break
			}
			parts = append(parts, utf16ToString(buf[start:i]))
			start = i + 1
			continue
		}
	}
	if len(parts) == 0 {
		return nil
	}
	if len(parts) == 1 {
		return parts
	}
	dir := parts[0]
	var out []string
	for _, p := range parts[1:] {
		out = append(out, filepath.Join(dir, p))
	}
	return out
}
