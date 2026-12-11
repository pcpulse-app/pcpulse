//go:build windows

package main

import (
	"fmt"
	"os"
	"path/filepath"
	"time"
)

func logPath() string {
	b := os.Getenv("LOCALAPPDATA")
	if b == "" {
		b, _ = os.UserConfigDir()
	}
	dir := filepath.Join(b, "M P to P")
	os.MkdirAll(dir, 0755)
	return filepath.Join(dir, "log.txt")
}

// logf appends one line to the program's own log, so a report from the user
// can be checked against what actually happened.
func logf(format string, args ...any) {
	f, err := os.OpenFile(logPath(), os.O_CREATE|os.O_WRONLY|os.O_APPEND, 0644)
	if err != nil {
		return
	}
	defer f.Close()
	fmt.Fprintf(f, "%s  %s\n", time.Now().Format("2006-01-02 15:04:05"), fmt.Sprintf(format, args...))
}
