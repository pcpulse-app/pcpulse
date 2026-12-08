package main

import (
	"fmt"
	"time"
)

// Drive is one removable physical disk, as the UI sees it.
type Drive struct {
	Phys      int      // physical drive number
	Letters   []string // mounted drive letters, e.g. ["E:"]
	Model     string   // vendor + product string from the controller
	Bus       string   // USB, SD, ...
	Reported  uint64   // capacity the drive claims, bytes
	Real      uint64   // capacity proven by a write/read test, 0 = not measured
	FS        string   // FAT32, exFAT, NTFS, RAW, or "" when there is no volume
	Label     string   //
	WriteProt bool     // the drive refuses writes
	Readable  bool     // Windows could open and read the drive at all
	Removable bool     // the controller reports removable media
	TableOK   bool     // a valid MBR/GPT signature was found
	BadBlocks int      // blocks that failed the last capacity test
	VolumeErr string   // what Windows said when the volume could not be read
	Tested    *time.Time
}

// Letter returns the first drive letter or a placeholder.
func (d Drive) Letter() string {
	if len(d.Letters) > 0 {
		return d.Letters[0]
	}
	return "no letter"
}

// SizeText renders a byte count the way Windows shows it on a stick.
func sizeText(n uint64) string {
	if n == 0 {
		return "unknown"
	}
	const gb = 1000 * 1000 * 1000
	const mb = 1000 * 1000
	if n >= gb {
		return fmt.Sprintf("%.1f GB", float64(n)/float64(gb))
	}
	return fmt.Sprintf("%.0f MB", float64(n)/float64(mb))
}

type RepairOptions struct {
	FS          string // FAT32, exFAT, NTFS
	Quick       bool   // quick format instead of full
	ClearWP     bool   // remove the read-only flag first
	Rebuild     bool   // rebuild the partition table
	VerifyAfter bool   // run the capacity test when the repair finishes
	VerifyMode  string // fast, full
}

type RepairProgress struct {
	Step   string
	Detail string
	Frac   float32 // negative means indeterminate
}

type RepairResult struct {
	Steps  []string
	Output string // raw tool output, for the log
	Final  Drive
	Verify *VerifyResult
}

// CheckResult is the outcome of a non-destructive filesystem check.
type CheckResult struct {
	Tool   string
	Output string
	OK     bool
	Fixed  bool
	Err    string
	Final  Drive
}

type VerifyOptions struct {
	Mode string // fast, full
}

type VerifyProgress struct {
	Phase string // Writing, Reading, Finished
	Done  uint64
	Total uint64
	Frac  float32
	MBps  float64
	ETA   string
}

type VerifyResult struct {
	Mode      string
	Claimed   uint64
	Real      uint64
	BadBlocks int
	FirstBad  uint64
	Tested    uint64 // bytes actually written
	Seconds   float64
	MBps      float64
	Notes     []string
	OK        bool
	When      time.Time
}

// RawDevice is a block device the capacity test can write to and read back.
type RawDevice interface {
	ReadAt(p []byte, off int64) (int, error)
	WriteAt(p []byte, off int64) (int, error)
	Flush() error
	Close() error
}

// Backend is the platform half of the app: Windows talks to real disks,
// the preview build answers with sample drives.
type Backend interface {
	List() ([]Drive, error)
	Admin() bool
	Relaunch() error
	Repair(d Drive, o RepairOptions, prog func(RepairProgress)) (RepairResult, error)
	Check(d Drive, prog func(RepairProgress)) (CheckResult, error)
	Verify(d Drive, o VerifyOptions, prog func(VerifyProgress)) (VerifyResult, error)
}

// DiagLine is one plain-language finding about a drive.
type DiagLine struct {
	Level string // ok, warn, bad
	Text  string
}

// Diagnosis turns the raw drive facts into sentences a person can act on.
func Diagnosis(d Drive) []DiagLine {
	var out []DiagLine
	if !d.Readable {
		out = append(out, DiagLine{"bad", "Windows cannot read this drive at all. The controller may be dead, or the stick may be failing. Try another USB port first."})
		return out
	}
	if d.VolumeErr != "" {
		out = append(out, DiagLine{"bad", fmt.Sprintf("The volume is there but Windows cannot read it: %s. That is a damaged filesystem on a drive Windows can still see, so the memory may be fine. Try Check filesystem first; rebuild only if the check cannot read it.", d.VolumeErr)})
	}
	if d.WriteProt {
		out = append(out, DiagLine{"warn", "Write-protected: the drive refuses every write. Nothing can be formatted until this is cleared. M Repair Flash clears it for you before repairing."})
	}
	raw := d.FS == "" || d.FS == "RAW"
	if raw {
		if len(d.Letters) == 0 {
			out = append(out, DiagLine{"bad", "RAW and unformatted: Windows sees no filesystem and gave the drive no letter. This is what a stick looks like after a failed copy or being pulled out mid-write."})
		} else {
			out = append(out, DiagLine{"bad", "RAW: Windows sees the drive but cannot read a filesystem on it. Nothing on it is reachable until it is rebuilt."})
		}
	}
	if !d.TableOK {
		out = append(out, DiagLine{"bad", "The partition table is missing or damaged, so the drive has no usable partition."})
	}
	if d.Real > 0 && d.Reported > 0 {
		if float64(d.Real) < float64(d.Reported)*0.95 {
			out = append(out, DiagLine{"bad", fmt.Sprintf("Fake capacity: the drive claims %s but only %s could be written and read back. Anything past %s is lost data.",
				sizeText(d.Reported), sizeText(d.Real), sizeText(d.Real))})
		} else if d.BadBlocks > 0 {
			out = append(out, DiagLine{"warn", fmt.Sprintf("%s of the drive is usable, but %d blocks failed the test. The drive is wearing out.", sizeText(d.Real), d.BadBlocks)})
		}
	}
	if !raw && d.TableOK && !d.WriteProt {
		if d.Real == 0 {
			out = append(out, DiagLine{"ok", "Readable and formatted: the partition table is valid and the drive accepts writes. Run the capacity test to prove every sector really stores data."})
		} else if len(out) == 0 {
			out = append(out, DiagLine{"ok", "Nothing wrong found: the partition table is valid, the filesystem is readable, and the whole claimed capacity stored and returned the test pattern."})
		}
	}
	if raw || !d.TableOK {
		out = append(out, DiagLine{"warn", "Capacity not tested yet. After the rebuild, M Repair Flash writes a pattern over the whole drive and reads it back, so you know how much of it is real."})
	}
	if len(out) == 0 {
		out = append(out, DiagLine{"ok", "Nothing wrong found on this drive."})
	}
	return out
}
