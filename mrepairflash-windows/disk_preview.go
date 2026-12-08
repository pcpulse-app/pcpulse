//go:build !windows

package main

import (
	"fmt"
	"os"
	"strings"
	"sync"
	"time"
)

// This build is the preview used to render and inspect the interface on a
// machine that has no removable drives. It answers with sample drives and
// simulated work so every screen can be checked; it never touches hardware.

type demoBackend struct {
	mu     sync.Mutex
	drives []Drive
}

func newBackend() Backend {
	now := time.Now()
	d := demoBackend{drives: []Drive{
		{
			Phys: 1, Letters: []string{"E:"}, Model: "SanDisk Cruzer Blade", Bus: "USB",
			Reported: 14500000000, Real: 14500000000, FS: "FAT32", Label: "USB DISK",
			Readable: true, Removable: true, TableOK: true, Tested: &now,
		},
		{
			Phys: 2, Letters: []string{"K:"}, Model: "Kingston DataTraveler 3.0", Bus: "USB",
			Reported: 29800000000, FS: "RAW", Readable: true, Removable: true,
			TableOK: true, VolumeErr: "Data error (cyclic redundancy check)",
		},
		{
			Phys: 3, Letters: []string{"G:"}, Model: "USB DISK 2.0", Bus: "USB",
			Reported: 59600000000, Real: 7400000000, FS: "exFAT", BadBlocks: 3,
			Readable: true, Removable: true, TableOK: true,
		},
	}}
	return &d
}

func (b *demoBackend) List() ([]Drive, error) {
	b.mu.Lock()
	defer b.mu.Unlock()
	return append([]Drive(nil), b.drives...), nil
}

func (b *demoBackend) Admin() bool { return os.Getenv("MFLASH_NOADMIN") == "" }

func (b *demoBackend) Relaunch() error { return nil }

func (b *demoBackend) Repair(d Drive, o RepairOptions, prog func(RepairProgress)) (RepairResult, error) {
	steps := []string{
		"Clearing write protection",
		"Locking the drive",
		"Wiping the partition table",
		"Rebuilding the partition table",
		"Checking the result",
	}
	res := RepairResult{}
	for i, s := range steps {
		res.Steps = append(res.Steps, s)
		if prog != nil {
			prog(RepairProgress{Step: s, Detail: "Working on " + d.Letter(), Frac: float32(i) / float32(len(steps))})
		}
		time.Sleep(900 * time.Millisecond)
	}
	res.Final = d
	res.Final.FS = o.FS
	res.Final.WriteProt = false
	res.Final.TableOK = true
	if len(res.Final.Letters) == 0 {
		res.Final.Letters = []string{"F:"}
	}
	res.Output = "diskpart: clean, create partition primary, format fs=" + strings.ToLower(o.FS)
	if o.VerifyAfter {
		vr, err := b.Verify(res.Final, VerifyOptions{Mode: o.VerifyMode}, nil)
		if err == nil {
			res.Verify = &vr
		}
	}
	b.mu.Lock()
	for i := range b.drives {
		if b.drives[i].Phys == d.Phys {
			b.drives[i] = res.Final
		}
	}
	b.mu.Unlock()
	return res, nil
}

func (b *demoBackend) Verify(d Drive, o VerifyOptions, prog func(VerifyProgress)) (VerifyResult, error) {
	blocks := 240
	if o.Mode == "full" {
		blocks = 1200
	}
	for i := 0; i <= blocks; i++ {
		if prog != nil {
			prog(VerifyProgress{
				Phase: "Writing the test pattern",
				Done:  uint64(i) * blockSize,
				Total: uint64(blocks) * blockSize,
				Frac:  float32(i) / float32(blocks*2),
				MBps:  18.4,
				ETA:   "6 min",
			})
		}
		time.Sleep(6 * time.Millisecond)
	}
	for i := 0; i <= blocks; i++ {
		if prog != nil {
			prog(VerifyProgress{
				Phase: "Reading it back",
				Done:  uint64(i) * blockSize,
				Total: uint64(blocks) * blockSize,
				Frac:  0.5 + float32(i)/float32(blocks*2),
				MBps:  21.7,
				ETA:   "3 min",
			})
		}
		time.Sleep(6 * time.Millisecond)
	}
	res := VerifyResult{
		Mode: o.Mode, Claimed: d.Reported, Real: d.Reported, Tested: d.Reported,
		Seconds: 402, MBps: 18.9, OK: true, When: time.Now(),
	}
	if d.Phys == 3 {
		res.Real = 7400000000
		res.BadBlocks = 3
		res.FirstBad = 7400000000
		res.OK = false
		res.Notes = append(res.Notes, fmt.Sprintf("The first block that did not come back correctly is at %s.", sizeText(7400000000)))
	}
	b.mu.Lock()
	for i := range b.drives {
		if b.drives[i].Phys == d.Phys {
			b.drives[i].Real = res.Real
			b.drives[i].BadBlocks = res.BadBlocks
			b.drives[i].Tested = &res.When
		}
	}
	b.mu.Unlock()
	return res, nil
}

func (b *demoBackend) Check(d Drive, prog func(RepairProgress)) (CheckResult, error) {
	if prog != nil {
		prog(RepairProgress{Step: "Checking the filesystem", Detail: "Running the Windows filesystem check on " + d.Letter(), Frac: -1})
	}
	time.Sleep(1200 * time.Millisecond)
	return CheckResult{
		Tool:   "chkdsk",
		Output: "The type of the file system is RAW.\nCHKDSK is not available for RAW drives.",
		Err:    "Windows cannot check a drive with no readable filesystem",
		Final:  d,
	}, nil
}

func init() {
	setupDemo = func(a *App) {
		switch os.Getenv("MFLASH_TAB") {
		case "repair":
			a.tab = 1
		case "verify":
			a.tab = 2
		case "help":
			a.tab = 3
		case "log":
			a.tab = 4
		}
		switch os.Getenv("MFLASH_DEMO") {
		case "confirm":
			a.tab = 1
			a.selected = 1
			a.confirm = &Confirm{
				Title: "Erase K: and rebuild it?",
				Body:  "This wipes K: (Kingston DataTraveler 3.0, 29.8 GB) and formats it as exFAT. Everything on it is lost.",
			}
		case "verifyprogress":
			a.tab = 2
			a.selected = 1
			a.busy = true
			a.busyStep = "Testing the drive"
			a.busyDetail = "Writing the test pattern"
			a.frac = 0.62
			a.live = VerifyProgress{Phase: "Writing the test pattern", Done: 18400000000, Total: 29800000000, Frac: 0.62, MBps: 18.4, ETA: "11 min"}
		case "verifyresult":
			a.tab = 2
			a.selected = 2
			now := time.Now()
			a.lastVerify = &VerifyResult{
				Mode: "fast", Claimed: 59600000000, Real: 7400000000, BadBlocks: 3,
				FirstBad: 7400000000, Tested: 59600000000, Seconds: 402, MBps: 18.9,
				When: now,
				Notes: []string{"The first block that did not come back correctly is at 7.4 GB. Everything past that point is not really there."},
			}
		case "repairprogress":
			a.tab = 1
			a.selected = 1
			a.busy = true
			a.busyStep = "Rebuilding the partition table"
			a.busyDetail = "Creating one partition and formatting it as exFAT"
			a.frac = 0.55
		case "checkfail":
			a.tab = 0
			a.selected = 1
			a.lastCheck = &CheckResult{Tool: "chkdsk", Err: "Windows cannot check a drive with no readable filesystem", Output: "CHKDSK is not available for RAW drives."}
		}
	}
}
