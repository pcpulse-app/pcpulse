// M Image Grabber - download the page images of a site, chapter by chapter
// Designed by Mohamed Ibrahim © 2027
package main

import (
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"sync"
	"sync/atomic"
	"time"
	"unsafe"

	"gioui.org/widget"
	"golang.org/x/sys/windows"
)

const (
	Version    = "1.0.0"
	UpdateRepo = "pcpulse-app/pcpulse"
	TagPrefix  = "mimagegrabber-v"
	AssetName  = "MImageGrabber.exe"
)

// ---------- clipboard (read only) ----------

var (
	user32          = windows.NewLazySystemDLL("user32.dll")
	kernel32        = windows.NewLazySystemDLL("kernel32.dll")
	pOpenClipboard  = user32.NewProc("OpenClipboard")
	pCloseClipboard = user32.NewProc("CloseClipboard")
	pGetCBData      = user32.NewProc("GetClipboardData")
	pGlobalLock     = kernel32.NewProc("GlobalLock")
	pGlobalUnlock   = kernel32.NewProc("GlobalUnlock")
	pGlobalSize     = kernel32.NewProc("GlobalSize")
)

func getClipboardText() string {
	for i := 0; i < 5; i++ {
		r, _, _ := pOpenClipboard.Call(0)
		if r != 0 {
			break
		}
		time.Sleep(60 * time.Millisecond)
		if i == 4 {
			return ""
		}
	}
	defer pCloseClipboard.Call()
	h, _, _ := pGetCBData.Call(13)
	if h == 0 {
		return ""
	}
	size, _, _ := pGlobalSize.Call(h)
	if size == 0 {
		return ""
	}
	p, _, _ := pGlobalLock.Call(h)
	if p == 0 {
		return ""
	}
	defer pGlobalUnlock.Call(h)
	n := int(size) / 2
	buf := make([]uint16, n)
	for i := 0; i < n; i++ {
		c := *(*uint16)(unsafe.Pointer(uintptr(p) + uintptr(2*i)))
		if c == 0 {
			buf = buf[:i]
			break
		}
		buf[i] = c
	}
	return windows.UTF16ToString(buf)
}

// ---------- app state ----------

type Row struct {
	Ch     *Chapter
	Sel    widget.Bool
	Status string
	Kind   int // 0 none, 1 ok, 2 warn, 3 error
}

type App struct {
	mu      sync.Mutex
	series  *Series
	rows    []*Row
	loading bool
	msg     string
	busy    bool
	stop    atomic.Bool
	oDone   int
	oTotal  int
	cDone   int
	cTotal  int
	cName   string
	summary string
}

func (a *App) setMsg(s string) { a.mu.Lock(); a.msg = s; a.mu.Unlock() }

func (a *App) load(link, lang string, done func()) {
	a.mu.Lock()
	if a.loading || a.busy {
		a.mu.Unlock()
		return
	}
	a.loading = true
	a.msg = "Loading..."
	a.summary = ""
	a.mu.Unlock()
	go func() {
		s, err := LoadSeries(link, lang)
		a.mu.Lock()
		a.loading = false
		if err != nil {
			a.msg = errText(err)
		} else {
			a.series = s
			a.rows = nil
			for _, c := range s.Chapters {
				r := &Row{Ch: c}
				r.Sel.Value = true
				a.rows = append(a.rows, r)
			}
			a.msg = fmt.Sprintf("Found %d chapters/pages", len(s.Chapters))
		}
		a.mu.Unlock()
		done()
	}()
}

func errText(err error) string {
	if err == ErrProtected {
		return "This site shows a \"checking your browser\" page to programs. M Image Grabber will not get around it. Open the chapter in your browser, save it (Ctrl+S, \"Webpage, HTML only\") and paste the saved file path here instead."
	}
	return err.Error()
}

func (a *App) start(dest, name string, pdf bool, wake func()) {
	a.mu.Lock()
	if a.busy || a.series == nil {
		a.mu.Unlock()
		return
	}
	var todo []*Row
	for i, r := range a.rows {
		if r.Sel.Value {
			todo = append(todo, r)
			_ = i
		}
	}
	if len(todo) == 0 {
		a.msg = "Select at least one chapter"
		a.mu.Unlock()
		return
	}
	a.busy = true
	a.stop.Store(false)
	a.oDone, a.oTotal = 0, len(todo)
	a.summary = ""
	s := a.series
	a.mu.Unlock()
	name = sanitize(name)
	if name == "" {
		name = "Images"
	}
	root := filepath.Join(dest, name)
	go func() {
		okN, skipN, failN := 0, 0, 0
		for _, r := range todo {
			if a.stop.Load() {
				break
			}
			idx := 0
			for i, x := range a.rows {
				if x == r {
					idx = i + 1
				}
			}
			folder := filepath.Join(root, chapterFolderName(r.Ch, idx))
			set := func(st string, k int) { a.mu.Lock(); r.Status, r.Kind = st, k; a.mu.Unlock(); wake() }
			a.mu.Lock()
			a.cName = chapterFolderName(r.Ch, idx)
			a.cDone, a.cTotal = 0, 0
			a.mu.Unlock()
			if fileExists(filepath.Join(folder, ".done")) {
				set("Already downloaded", 1)
				skipN++
				a.mu.Lock()
				a.oDone++
				a.mu.Unlock()
				continue
			}
			set("Finding pages...", 0)
			urls, err := ChapterImages(s, r.Ch)
			if err != nil {
				switch err {
				case ErrLocked:
					set("Locked, skipped", 2)
				case ErrProtected:
					set("Blocked by site check, skipped", 3)
				default:
					set("Skipped: "+err.Error(), 3)
				}
				failN++
				a.mu.Lock()
				a.oDone++
				a.mu.Unlock()
				time.Sleep(400 * time.Millisecond)
				continue
			}
			set(fmt.Sprintf("Downloading %d images...", len(urls)), 0)
			files, failed, err := DownloadChapter(urls, r.Ch.URL, folder, a.stop.Load, func(d, t int) {
				a.mu.Lock()
				a.cDone, a.cTotal = d, t
				a.mu.Unlock()
				wake()
			})
			if err != nil {
				if a.stop.Load() {
					set("Stopped", 2)
					break
				}
				set("Failed: "+err.Error(), 3)
				failN++
			} else {
				if pdf {
					if perr := MakePDF(files, filepath.Join(root, chapterFolderName(r.Ch, idx)+".pdf")); perr != nil {
						set(fmt.Sprintf("Saved %d pages (PDF failed)", len(files)), 2)
					}
				}
				os.WriteFile(filepath.Join(folder, ".done"), []byte("ok"), 0644)
				if failed > 0 {
					set(fmt.Sprintf("Done: %d pages, %d failed", len(files), failed), 2)
				} else {
					set(fmt.Sprintf("Done: %d pages", len(files)), 1)
				}
				okN++
			}
			a.mu.Lock()
			a.oDone++
			a.mu.Unlock()
			time.Sleep(500 * time.Millisecond)
		}
		a.mu.Lock()
		a.busy = false
		stopped := a.stop.Load()
		a.summary = fmt.Sprintf("Finished: %d done, %d already there, %d skipped or failed", okN, skipN, failN)
		if stopped {
			a.summary = "Stopped. " + a.summary
		}
		a.mu.Unlock()
		wake()
	}()
}

func openFolder(p string) {
	os.MkdirAll(p, 0755)
	exec.Command("explorer", p).Start()
}

func defaultDest() string {
	h, _ := os.UserHomeDir()
	return filepath.Join(h, "Downloads", "M Image Grabber")
}

// ---------- update ----------

var updateState struct {
	sync.Mutex
	Latest   string
	AssetURL string
	Checking bool
	Done     bool
	Applying bool
	Err      string
}

func verNewer(a, b string) bool {
	pa, pb := strings.Split(a, "."), strings.Split(b, ".")
	for i := 0; i < 3; i++ {
		var x, y int
		if i < len(pa) {
			fmt.Sscanf(pa[i], "%d", &x)
		}
		if i < len(pb) {
			fmt.Sscanf(pb[i], "%d", &y)
		}
		if x != y {
			return x > y
		}
	}
	return false
}

func updateAvailable() bool {
	updateState.Lock()
	defer updateState.Unlock()
	return updateState.Latest != "" && updateState.AssetURL != "" && verNewer(updateState.Latest, Version)
}

func checkUpdateAsync() {
	updateState.Lock()
	if updateState.Checking {
		updateState.Unlock()
		return
	}
	updateState.Checking = true
	updateState.Unlock()
	go func() {
		best, asset := "", ""
		cli := &http.Client{Timeout: 10 * time.Second}
		resp, err := cli.Get("https://api.github.com/repos/" + UpdateRepo + "/releases?per_page=50")
		if err == nil {
			defer resp.Body.Close()
			var rel []struct {
				TagName string `json:"tag_name"`
				Draft   bool   `json:"draft"`
				Assets  []struct {
					Name string `json:"name"`
					URL  string `json:"browser_download_url"`
				} `json:"assets"`
			}
			if json.NewDecoder(resp.Body).Decode(&rel) == nil {
				for _, r := range rel {
					if r.Draft || !strings.HasPrefix(r.TagName, TagPrefix) {
						continue
					}
					v := strings.TrimPrefix(r.TagName, TagPrefix)
					for _, a := range r.Assets {
						if strings.EqualFold(a.Name, AssetName) && (best == "" || verNewer(v, best)) {
							best, asset = v, a.URL
						}
					}
				}
			}
		}
		updateState.Lock()
		updateState.Checking = false
		updateState.Latest = best
		updateState.AssetURL = asset
		updateState.Done = true
		updateState.Unlock()
	}()
}

func applyUpdateAsync() {
	updateState.Lock()
	if updateState.Applying || updateState.AssetURL == "" {
		updateState.Unlock()
		return
	}
	updateState.Applying = true
	updateState.Err = ""
	url := updateState.AssetURL
	updateState.Unlock()
	go func() {
		fail := func(s string) {
			updateState.Lock()
			updateState.Applying = false
			updateState.Err = s
			updateState.Unlock()
		}
		cli := &http.Client{Timeout: 5 * time.Minute}
		resp, err := cli.Get(url)
		if err != nil || resp.StatusCode != 200 {
			fail("Could not download the update")
			return
		}
		data, err := io.ReadAll(resp.Body)
		resp.Body.Close()
		if err != nil || len(data) < 1000000 {
			fail("Update download is incomplete")
			return
		}
		exe, err := os.Executable()
		if err != nil {
			fail("Could not locate the program")
			return
		}
		newPath, oldPath := exe+".new", exe+".old"
		if err := os.WriteFile(newPath, data, 0755); err != nil {
			fail("Could not write to the program folder")
			return
		}
		os.Remove(oldPath)
		if err := os.Rename(exe, oldPath); err != nil {
			os.Remove(newPath)
			fail("Could not replace the program")
			return
		}
		if err := os.Rename(newPath, exe); err != nil {
			os.Rename(oldPath, exe)
			fail("Could not replace the program")
			return
		}
		if err := exec.Command(exe).Start(); err != nil {
			os.Remove(exe)
			os.Rename(oldPath, exe)
			fail("Could not start the new version")
			return
		}
		os.Exit(0)
	}()
}

func main() {
	if exe, err := os.Executable(); err == nil {
		os.Remove(exe + ".old")
	}
	runUI()
}
