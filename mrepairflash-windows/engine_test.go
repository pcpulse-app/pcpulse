//go:build !windows

package main

import (
	"os"
	"testing"
)

// fileDevice is a plain file used as a stand-in for a stick.
type fileDevice struct{ f *os.File }

func (d fileDevice) ReadAt(p []byte, off int64) (int, error)  { return d.f.ReadAt(p, off) }
func (d fileDevice) WriteAt(p []byte, off int64) (int, error) { return d.f.WriteAt(p, off) }
func (d fileDevice) Flush() error                             { return d.f.Sync() }
func (d fileDevice) Close() error                             { return d.f.Close() }

// fakeCapacity drops every write past limit, the way a cheap stick that
// claims more space than it has behaves.
type fakeCapacity struct {
	fileDevice
	limit int64
}

func (d fakeCapacity) WriteAt(p []byte, off int64) (int, error) {
	if off >= d.limit {
		return len(p), nil
	}
	return d.fileDevice.WriteAt(p, off)
}

// corruptOnRead flips one byte of one block on the way back.
type corruptOnRead struct {
	fileDevice
	badAt int64
}

func (d corruptOnRead) ReadAt(p []byte, off int64) (int, error) {
	n, err := d.fileDevice.ReadAt(p, off)
	if off == d.badAt && n > 8 {
		p[5] ^= 0xFF
	}
	return n, err
}

func tempDev(t *testing.T, size int64) *os.File {
	t.Helper()
	f, err := os.CreateTemp("", "mflash-test-*")
	if err != nil {
		t.Fatal(err)
	}
	if err := f.Truncate(size); err != nil {
		t.Fatal(err)
	}
	return f
}

func TestVerifyHealthyDrive(t *testing.T) {
	const size = 48 << 20
	f := tempDev(t, size)
	defer os.Remove(f.Name())
	res := runVerify(fileDevice{f}, size, "full", nil)
	if !res.OK || res.Real != size || res.BadBlocks != 0 {
		t.Fatalf("healthy drive misreported: ok=%v real=%d bad=%d", res.OK, res.Real, res.BadBlocks)
	}
}

func TestVerifyDetectsFakeCapacity(t *testing.T) {
	const size = 48 << 20
	const limit = 16 << 20
	f := tempDev(t, size)
	defer os.Remove(f.Name())
	res := runVerify(fakeCapacity{fileDevice{f}, limit}, size, "full", nil)
	if res.OK {
		t.Fatal("a drive that drops writes past its real size was reported healthy")
	}
	if res.Real != limit {
		t.Fatalf("real capacity = %d, want %d", res.Real, limit)
	}
	if res.BadBlocks == 0 {
		t.Fatal("no bad blocks counted")
	}
}

func TestVerifyDetectsFailingCells(t *testing.T) {
	const size = 48 << 20
	const bad = 32 << 20
	f := tempDev(t, size)
	defer os.Remove(f.Name())
	res := runVerify(corruptOnRead{fileDevice{f}, bad}, size, "full", nil)
	if res.OK || res.BadBlocks != 1 || res.Real != bad {
		t.Fatalf("failing cell misreported: ok=%v bad=%d real=%d", res.OK, res.BadBlocks, res.Real)
	}
}

func TestFastModeCoversLastBlock(t *testing.T) {
	const size = 64 << 30
	offs := offsetsFor(size, "fast")
	if len(offs) < 200 || len(offs) > 300 {
		t.Fatalf("fast mode sampled %d blocks, want about 256", len(offs))
	}
	if last := offs[len(offs)-1]; last != int64(size-blockSize) {
		t.Fatalf("last sampled offset = %d, want %d", last, size-blockSize)
	}
}
