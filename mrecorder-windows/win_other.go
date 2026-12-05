//go:build !windows

package main

import (
	"os"
	"os/exec"
	"path/filepath"
)

func hideWindow(cmd *exec.Cmd)      {}
func dataDir() string               { return filepath.Join(os.TempDir(), "mrecorder-test") }
func videosDir() string             { return filepath.Join(os.TempDir(), "mrecorder-test", "Videos") }
func openFolder(p string)           {}
func singleInstance() bool          { return true }
func registerF9(ch chan<- struct{}) {}
func screenSize() (int, int)        { return 0, 0 }

func pickFolder(start string) string { return "" }

func setAppIcon() bool { return false }
