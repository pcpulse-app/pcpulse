package main

import (
	"archive/zip"
	"bytes"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"os"
	"os/exec"
	"strings"
	"sync"
	"time"
)

const Version = appVersion

var updateState struct {
	sync.Mutex
	Checking, Applying bool
	Latest, AssetURL   string
	Err                string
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

func updateAvailable() (string, bool) {
	updateState.Lock()
	defer updateState.Unlock()
	return updateState.Latest, updateState.Latest != "" && updateState.AssetURL != "" && verNewer(updateState.Latest, Version)
}

func updateStatusText() string {
	updateState.Lock()
	defer updateState.Unlock()
	switch {
	case updateState.Applying:
		return "Downloading the update"
	case updateState.Checking:
		return "Checking for updates"
	case updateState.Err != "":
		return updateState.Err
	case updateState.Latest != "" && !verNewer(updateState.Latest, Version):
		return "You have the newest version"
	}
	return ""
}

func getJSON(cli *http.Client, url string, v any) bool {
	resp, err := cli.Get(url)
	if err != nil {
		return false
	}
	defer resp.Body.Close()
	return resp.StatusCode == 200 && json.NewDecoder(resp.Body).Decode(v) == nil
}

// checkUpdateAsync reads the tag list, then the newest tag's release.
func checkUpdateAsync() {
	updateState.Lock()
	if updateState.Checking {
		updateState.Unlock()
		return
	}
	updateState.Checking = true
	updateState.Err = ""
	updateState.Unlock()
	go func() {
		tag, asset := "", ""
		cli := &http.Client{Timeout: 10 * time.Second}
		api := "https://api.github.com/repos/" + UpdateRepo
		var refs []struct {
			Ref string `json:"ref"`
		}
		if getJSON(cli, api+"/git/matching-refs/tags/"+TagPrefix, &refs) {
			for _, r := range refs {
				i := strings.Index(r.Ref, TagPrefix)
				if i < 0 {
					continue
				}
				v := r.Ref[i+len(TagPrefix):]
				if tag == "" || verNewer(v, tag) {
					tag = v
				}
			}
		}
		if tag != "" {
			var d struct {
				Assets []struct {
					Name string `json:"name"`
					URL  string `json:"browser_download_url"`
				} `json:"assets"`
			}
			if getJSON(cli, api+"/releases/tags/"+TagPrefix+tag, &d) {
				for _, a := range d.Assets {
					if strings.HasSuffix(strings.ToLower(a.Name), ".zip") && strings.Contains(strings.ToLower(a.Name), "mrename") {
						asset = a.URL
					}
				}
			}
		}
		updateState.Lock()
		updateState.Checking = false
		updateState.Latest, updateState.AssetURL = tag, asset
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
		cli := &http.Client{Timeout: 10 * time.Minute}
		resp, err := cli.Get(url)
		if err != nil || resp.StatusCode != 200 {
			fail("Could not download the update")
			return
		}
		data, err := io.ReadAll(resp.Body)
		resp.Body.Close()
		if err != nil {
			fail("Download interrupted")
			return
		}
		zr, err := zip.NewReader(bytes.NewReader(data), int64(len(data)))
		if err != nil {
			fail("Update file is corrupt")
			return
		}
		var exeData []byte
		for _, f := range zr.File {
			if strings.HasSuffix(strings.ToLower(f.Name), "mrename.exe") {
				if rc, err := f.Open(); err == nil {
					exeData, _ = io.ReadAll(rc)
					rc.Close()
				}
			}
		}
		if len(exeData) < 3000000 {
			fail("Update file is incomplete")
			return
		}
		exe, err := os.Executable()
		if err != nil {
			fail("Could not locate the program")
			return
		}
		newPath, oldPath := exe+".new", exe+".old"
		if err := os.WriteFile(newPath, exeData, 0755); err != nil {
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
		if err := exec.Command(exe, "--after-update").Start(); err != nil {
			os.Remove(exe)
			os.Rename(oldPath, exe)
			fail("Could not start the new version")
			return
		}
		os.Exit(0)
	}()
}
