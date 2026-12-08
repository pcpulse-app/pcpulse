package main

import (
	"bytes"
	"encoding/binary"
	"fmt"
	"time"
)

// blockSize is the unit the capacity test reads and writes. 4 MiB keeps the
// syscall count low while staying inside any drive's cache.
const blockSize = 4 << 20

// patternFill writes a block-unique pattern into b. The pattern depends only on
// the block offset, so a read can be compared without storing what was written.
// A drive that quietly wraps around past its real capacity returns another
// block's pattern, which is exactly what makes fake sticks detectable.
func patternFill(b []byte, off int64) {
	var seed [8]byte
	binary.LittleEndian.PutUint64(seed[:], uint64(off)^0xA5A5A5A5A5A5A5A5)
	copy(b, seed[:])
	filled := 8
	for filled < len(b) {
		n := copy(b[filled:], b[:filled])
		filled += n
	}
}

// offsetsFor returns the block offsets a test covers. Fast mode samples a
// spread of blocks across the whole drive; full mode touches every block.
func offsetsFor(size uint64, mode string) []int64 {
	total := size / blockSize
	if total == 0 {
		return nil
	}
	step := uint64(1)
	if mode != "full" && total > 256 {
		step = total / 256
	}
	var offs []int64
	for i := uint64(0); i < total; i += step {
		offs = append(offs, int64(i*blockSize))
	}
	// Always cover the very last block: that is where fake capacity shows up.
	last := int64((total - 1) * blockSize)
	if len(offs) == 0 || offs[len(offs)-1] != last {
		offs = append(offs, last)
	}
	return offs
}

// runVerify writes a pattern across the drive, reads it back and reports how
// much of the claimed capacity actually holds data.
func runVerify(dev RawDevice, size uint64, mode string, prog func(VerifyProgress)) VerifyResult {
	res := VerifyResult{Mode: mode, Claimed: size, When: time.Now()}
	offs := offsetsFor(size, mode)
	if len(offs) == 0 {
		res.Notes = append(res.Notes, "The drive reports no usable capacity, so there was nothing to test.")
		return res
	}
	buf := make([]byte, blockSize)
	exp := make([]byte, blockSize)
	start := time.Now()
	totalBlocks := len(offs)

	report := func(phase string, done int) {
		frac := float32(done) / float32(totalBlocks)
		el := time.Since(start).Seconds()
		mbps := 0.0
		if el > 0 {
			mbps = float64(uint64(done)*blockSize) / el / (1 << 20)
		}
		eta := ""
		if done > 0 && done < totalBlocks && mbps > 0.1 {
			left := float64(uint64(totalBlocks-done) * blockSize)
			secs := left / (mbps * (1 << 20))
			eta = humanDuration(secs)
		}
		if prog != nil {
			prog(VerifyProgress{
				Phase: phase,
				Done:  uint64(done) * blockSize,
				Total: uint64(totalBlocks) * blockSize,
				Frac:  frac,
				MBps:  mbps,
				ETA:   eta,
			})
		}
	}

	// Write pass.
	writeFailed := int64(-1)
	for i, off := range offs {
		patternFill(buf, off)
		if _, err := dev.WriteAt(buf, off); err != nil {
			writeFailed = off
			res.Notes = append(res.Notes, fmt.Sprintf("Write failed at %s: %v", sizeText(uint64(off)), err))
			break
		}
		res.Tested += blockSize
		if i%16 == 0 {
			dev.Flush()
			report("Writing the test pattern", i+1)
		}
	}
	dev.Flush()
	report("Writing the test pattern", totalBlocks)

	// Read-back pass.
	for _, off := range offs {
		if writeFailed >= 0 && off > writeFailed {
			break
		}
		patternFill(exp, off)
		n, err := dev.ReadAt(buf, off)
		bad := false
		if err != nil || n != len(buf) {
			bad = true
			if len(res.Notes) < 6 {
				if err != nil {
					res.Notes = append(res.Notes, fmt.Sprintf("Read failed at %s: %v", sizeText(uint64(off)), err))
				} else {
					res.Notes = append(res.Notes, fmt.Sprintf("Short read at %s", sizeText(uint64(off))))
				}
			}
		} else if !bytes.Equal(buf, exp) {
			bad = true
		}
		if bad {
			res.BadBlocks++
			if res.FirstBad == 0 {
				res.FirstBad = uint64(off)
			}
		}
	}
	report("Reading it back", totalBlocks)

	res.Seconds = time.Since(start).Seconds()
	if res.Seconds > 0 {
		res.MBps = float64(res.Tested) / res.Seconds / (1 << 20)
	}
	if res.FirstBad > 0 {
		res.Real = res.FirstBad
	} else if writeFailed > 0 {
		res.Real = uint64(writeFailed)
	} else {
		res.Real = size
	}
	res.OK = res.Real >= size && res.BadBlocks == 0
	if res.Real < size && res.BadBlocks > 0 {
		res.Notes = append(res.Notes, fmt.Sprintf("The first block that did not come back correctly is at %s. Everything past that point is not really there.", sizeText(res.Real)))
	}
	return res
}

func humanDuration(secs float64) string {
	d := time.Duration(secs * float64(time.Second))
	if d < time.Minute {
		return fmt.Sprintf("%d sec", int(d.Seconds()))
	}
	if d < time.Hour {
		return fmt.Sprintf("%d min", int(d.Minutes()))
	}
	return fmt.Sprintf("%d h %d min", int(d.Hours()), int(d.Minutes())%60)
}
