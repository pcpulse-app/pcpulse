//go:build windows

package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"syscall"
	"unsafe"

	"golang.org/x/sys/windows"
)

var (
	user32          = windows.NewLazySystemDLL("user32.dll")
	kernel32        = windows.NewLazySystemDLL("kernel32.dll")
	pRegisterHotKey = user32.NewProc("RegisterHotKey")
	pGetMessage     = user32.NewProc("GetMessageW")
	pCreateMutex    = kernel32.NewProc("CreateMutexW")
	pGetLastError   = kernel32.NewProc("GetLastError")
)

func hideWindow(cmd *exec.Cmd) {
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000}
}

func dataDir() string {
	b := os.Getenv("LOCALAPPDATA")
	if b == "" {
		b, _ = os.UserConfigDir()
	}
	return filepath.Join(b, "M Recorder")
}

func videosDir() string {
	if p, err := windows.KnownFolderPath(windows.FOLDERID_Videos, 0); err == nil && p != "" {
		return filepath.Join(p, "M Recorder")
	}
	h, _ := os.UserHomeDir()
	return filepath.Join(h, "Videos", "M Recorder")
}

func openFolder(p string) {
	os.MkdirAll(p, 0755)
	exec.Command("explorer.exe", p).Start()
}

func singleInstance() bool {
	name, _ := windows.UTF16PtrFromString("Global\\MRecorderMutex")
	r, _, _ := pCreateMutex.Call(0, 0, uintptr(unsafe.Pointer(name)))
	if r == 0 {
		return true
	}
	e, _, _ := pGetLastError.Call()
	return e != 183
}

// registerF9 sends on ch every time F9 is pressed anywhere in Windows.
func registerF9(ch chan<- struct{}) {
	go func() {
		runtime.LockOSThread()
		r, _, _ := pRegisterHotKey.Call(0, 1, 0x4000 /* MOD_NOREPEAT */, 0x78 /* VK_F9 */)
		if r == 0 {
			return
		}
		var msg [48]byte
		for {
			r, _, _ := pGetMessage.Call(uintptr(unsafe.Pointer(&msg[0])), 0, 0, 0)
			if int32(r) <= 0 {
				return
			}
			if *(*uint32)(unsafe.Pointer(&msg[8])) == 0x0312 { // WM_HOTKEY
				select {
				case ch <- struct{}{}:
				default:
				}
			}
		}
	}()
}

func screenSize() (int, int) {
	gm := user32.NewProc("GetSystemMetrics")
	w, _, _ := gm.Call(0)
	h, _, _ := gm.Call(1)
	return int(w), int(h)
}

// pickFolder opens the Windows folder dialog (through PowerShell, which every Windows 10/11 has) and returns the chosen folder, or "".
func pickFolder(start string) string {
	script := "[Console]::OutputEncoding=[Text.Encoding]::UTF8;" +
		"Add-Type -AssemblyName System.Windows.Forms;" +
		"$f=New-Object System.Windows.Forms.FolderBrowserDialog;" +
		"$f.Description='Choose where M Recorder saves recordings';$f.ShowNewFolderButton=$true;" +
		"if($env:MREC_START){$f.SelectedPath=$env:MREC_START};" +
		"$o=New-Object System.Windows.Forms.Form;$o.TopMost=$true;" +
		"if($f.ShowDialog($o) -eq 'OK'){[Console]::Out.Write($f.SelectedPath)}"
	cmd := exec.Command("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-Command", script)
	cmd.Env = append(os.Environ(), "MREC_START="+start)
	hideWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return ""
	}
	return strings.TrimSpace(string(out))
}
