//go:build windows

package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"sync"
	"syscall"
	"time"
	"unsafe"

	"golang.org/x/sys/windows"
)

var (
	user32   = windows.NewLazySystemDLL("user32.dll")
	shell32  = windows.NewLazySystemDLL("shell32.dll")
	comdlg32 = windows.NewLazySystemDLL("comdlg32.dll")

	pGetOpenFileNameW         = comdlg32.NewProc("GetOpenFileNameW")
	pGetSaveFileNameW         = comdlg32.NewProc("GetSaveFileNameW")
	pDragAcceptFiles          = shell32.NewProc("DragAcceptFiles")
	pDragQueryFileW           = shell32.NewProc("DragQueryFileW")
	pDragFinish               = shell32.NewProc("DragFinish")
	pShellExecuteW            = shell32.NewProc("ShellExecuteW")
	pEnumWindows              = user32.NewProc("EnumWindows")
	pGetWindowTextW           = user32.NewProc("GetWindowTextW")
	pGetWindowThreadProcessId = user32.NewProc("GetWindowThreadProcessId")
	pSetWindowLongPtrW        = user32.NewProc("SetWindowLongPtrW")
	pGetWindowLongPtrW        = user32.NewProc("GetWindowLongPtrW")
	pCallWindowProcW          = user32.NewProc("CallWindowProcW")
)

const (
	ofnOverwrite      = 0x00000002
	ofnNoChangeDir    = 0x00000008
	ofnAllowMulti     = 0x00000200
	ofnFileMustExist  = 0x00001000
	ofnPathMustExist  = 0x00000800
	ofnHideReadOnly   = 0x00000004
	ofnExplorer       = 0x00080000
	gwlpWndProc       = ^uintptr(15) // -16
	wmDropFiles       = 0x0233
	swShowNormal      = 1
	maxDialogPathSize = 32768
)

type openFileName struct {
	lStructSize       uint32
	hwndOwner         uintptr
	hInstance         uintptr
	lpstrFilter       *uint16
	lpstrCustomFilter *uint16
	nMaxCustFilter    uint32
	nFilterIndex      uint32
	lpstrFile         *uint16
	nMaxFile          uint32
	lpstrFileTitle    *uint16
	nMaxFileTitle     uint32
	lpstrInitialDir   *uint16
	lpstrTitle        *uint16
	flags             uint32
	nFileOffset       uint16
	nFileExtension    uint16
	lpstrDefExt       *uint16
	lCustData         uintptr
	lpfnHook          uintptr
	lpTemplateName    *uint16
	pvReserved        unsafe.Pointer
	dwReserved        uint32
	flagsEx           uint32
}

// findWindow returns this program's own top level window, or 0.
var (
	enumMu     sync.Mutex
	enumTitle  string
	enumPid    uint32
	enumFound  uintptr
	enumCbOnce sync.Once
	enumCbPtr  uintptr
)

func enumProc(h uintptr, l uintptr) uintptr {
	var buf [512]uint16
	n, _, _ := pGetWindowTextW.Call(h, uintptr(unsafe.Pointer(&buf[0])), uintptr(len(buf)))
	if n == 0 {
		return 1
	}
	if syscall.UTF16ToString(buf[:n]) != enumTitle {
		return 1
	}
	var pid uint32
	pGetWindowThreadProcessId.Call(h, uintptr(unsafe.Pointer(&pid)))
	if pid != enumPid {
		return 1
	}
	enumFound = h
	return 0
}

func findWindow(title string) uintptr {
	enumMu.Lock()
	defer enumMu.Unlock()
	enumCbOnce.Do(func() { enumCbPtr = syscall.NewCallback(enumProc) })
	enumTitle = title
	enumPid = uint32(os.Getpid())
	enumFound = 0
	pEnumWindows.Call(enumCbPtr, 0)
	return enumFound
}

func ownerWindow() uintptr { return findWindow(appName) }

// filterString builds the double NUL terminated filter list a file dialog wants.
func filterString(pairs [][2]string) []uint16 {
	var out []uint16
	for _, p := range pairs {
		for _, s := range []string{p[0], p[1]} {
			u, err := syscall.UTF16FromString(s)
			if err != nil {
				continue
			}
			out = append(out, u[:len(u)-1]...)
			out = append(out, 0)
		}
	}
	out = append(out, 0, 0)
	return out
}

// pickImages shows the Windows file picker for pictures.
func pickImages() ([]string, error) {
	buf := make([]uint16, maxDialogPathSize)
	filter := filterString(imageFilter())
	title, _ := syscall.UTF16PtrFromString("Select the pictures")
	ofn := openFileName{
		hwndOwner:   ownerWindow(),
		lpstrFilter: &filter[0],
		lpstrFile:   &buf[0],
		nMaxFile:    uint32(len(buf)),
		lpstrTitle:  title,
		flags:       ofnExplorer | ofnAllowMulti | ofnFileMustExist | ofnPathMustExist | ofnHideReadOnly | ofnNoChangeDir,
	}
	ofn.lStructSize = uint32(unsafe.Sizeof(ofn))
	r, _, _ := pGetOpenFileNameW.Call(uintptr(unsafe.Pointer(&ofn)))
	if r == 0 {
		return nil, nil
	}
	return parseMultiFiles(buf), nil
}

// savePDFAs asks where to put the PDF. An empty name means the user cancelled.
func savePDFAs(def string) (string, error) {
	buf := make([]uint16, maxDialogPathSize)
	if u, err := syscall.UTF16FromString(def); err == nil && len(u) < len(buf) {
		copy(buf, u)
	}
	filter := filterString([][2]string{{"PDF file", "*.pdf"}})
	title, _ := syscall.UTF16PtrFromString("Save the PDF as")
	ext, _ := syscall.UTF16PtrFromString("pdf")
	dir, _ := syscall.UTF16PtrFromString(filepath.Dir(def))
	ofn := openFileName{
		hwndOwner:       ownerWindow(),
		lpstrFilter:     &filter[0],
		lpstrFile:       &buf[0],
		nMaxFile:        uint32(len(buf)),
		lpstrTitle:      title,
		lpstrDefExt:     ext,
		lpstrInitialDir: dir,
		flags:           ofnExplorer | ofnOverwrite | ofnPathMustExist | ofnNoChangeDir,
	}
	ofn.lStructSize = uint32(unsafe.Sizeof(ofn))
	r, _, _ := pGetSaveFileNameW.Call(uintptr(unsafe.Pointer(&ofn)))
	if r == 0 {
		return "", nil
	}
	return syscall.UTF16ToString(buf), nil
}

func openPath(p string) {
	f, _ := syscall.UTF16PtrFromString(p)
	pShellExecuteW.Call(0, 0, uintptr(unsafe.Pointer(f)), 0, 0, swShowNormal)
}

func revealPath(p string) {
	exec.Command("explorer.exe", "/select,"+p).Start()
}

// ---------------------------------------------------------------- drag and drop

var (
	dropMu       sync.Mutex
	dropTarget   chan []string
	dropPrevProc uintptr
	dropCb       uintptr
	dropDone     bool
)

// dropProc listens for dropped files and hands every other message straight
// back to the program's own window procedure.
func dropProc(h, msg, wp, lp uintptr) uintptr {
	if msg == wmDropFiles {
		hd := wp
		count, _, _ := pDragQueryFileW.Call(hd, ^uintptr(0), 0, 0)
		var out []string
		for i := uintptr(0); i < count; i++ {
			n, _, _ := pDragQueryFileW.Call(hd, i, 0, 0)
			if n == 0 {
				continue
			}
			buf := make([]uint16, n+1)
			pDragQueryFileW.Call(hd, i, uintptr(unsafe.Pointer(&buf[0])), n+1)
			out = append(out, syscall.UTF16ToString(buf))
		}
		pDragFinish.Call(hd)
		logf("dropped %d file(s)", len(out))
		if len(out) > 0 {
			dropMu.Lock()
			ch := dropTarget
			dropMu.Unlock()
			if ch != nil {
				select {
				case ch <- out:
				default:
				}
			}
		}
		return 0
	}
	r, _, _ := pCallWindowProcW.Call(dropPrevProc, h, msg, wp, lp)
	return r
}

// startDropHook waits for the window, then lets Windows send it dropped files.
// If the new procedure cannot be read back from the window it is taken out
// again, so a failed hook leaves input handling exactly as it was.
func startDropHook(ch chan []string) {
	dropMu.Lock()
	dropTarget = ch
	dropMu.Unlock()
	go func() {
		for i := 0; i < 200; i++ {
			time.Sleep(50 * time.Millisecond)
			hwnd := findWindow(appName)
			if hwnd == 0 {
				continue
			}
			dropMu.Lock()
			if dropDone {
				dropMu.Unlock()
				return
			}
			dropDone = true
			dropMu.Unlock()

			dropCb = syscall.NewCallback(dropProc)
			prev, _, _ := pSetWindowLongPtrW.Call(hwnd, gwlpWndProc, dropCb)
			if prev == 0 {
				return
			}
			got, _, _ := pGetWindowLongPtrW.Call(hwnd, gwlpWndProc)
			if got != dropCb {
				pSetWindowLongPtrW.Call(hwnd, gwlpWndProc, prev)
				logf("drag and drop hook did not take; left the window as it was")
				return
			}
			dropPrevProc = prev
			pDragAcceptFiles.Call(hwnd, 1)
			logf("drag and drop hooked on window %#x", hwnd)
			return
		}
	}()
}
