//go:build windows

package main

import (
	"errors"
	"fmt"
	"net"
	"runtime"
	"sync"
	"time"
	"unsafe"

	"github.com/go-ole/go-ole"
	"github.com/moutend/go-wca/pkg/wca"
)

// Loopback records everything the PC plays (WASAPI loopback of the default output device) and streams it
// to ffmpeg as raw PCM over a local socket. WASAPI sends nothing while the PC is silent, so the stream is
// padded with silence against the wall clock to keep the audio the same length as the video.
type Loopback struct {
	ln   net.Listener
	stop chan struct{}
	done chan struct{}
	once sync.Once
}

type pcmFmt struct {
	rate, ch, bits, block int
	float                 bool
}

func (p pcmFmt) ffmpegName() string {
	if p.float {
		return "f32le"
	}
	return fmt.Sprintf("s%dle", p.bits)
}

func layoutName(ch int) string {
	switch ch {
	case 1:
		return "mono"
	case 2:
		return "stereo"
	}
	return fmt.Sprintf("%dc", ch)
}

func startLoopback() ([]string, *Loopback, error) {
	ln, err := net.Listen("tcp4", "127.0.0.1:0")
	if err != nil {
		return nil, nil, err
	}
	lb := &Loopback{ln: ln, stop: make(chan struct{}), done: make(chan struct{})}
	rc := make(chan lbRes, 1)
	connCh := make(chan net.Conn, 1)
	go func() {
		c, err := ln.Accept()
		if err == nil {
			connCh <- c
		}
	}()
	go lb.run(func(v lbRes) { rc <- v }, connCh)
	select {
	case r := <-rc:
		if r.err != nil {
			lb.Close()
			return nil, nil, r.err
		}
		args := []string{"-f", r.f.ffmpegName(), "-sample_rate", fmt.Sprint(r.f.rate), "-ch_layout", layoutName(r.f.ch),
			"-i", "tcp://" + ln.Addr().String()}
		return args, lb, nil
	case <-time.After(5 * time.Second):
		lb.Close()
		return nil, nil, errors.New("the sound device did not answer")
	}
}

type lbRes struct {
	f   pcmFmt
	err error
}

func (lb *Loopback) Close() {
	lb.once.Do(func() {
		close(lb.stop)
		lb.ln.Close()
	})
}

func (lb *Loopback) Wait() {
	select {
	case <-lb.done:
	case <-time.After(3 * time.Second):
	}
}

func (lb *Loopback) run(report func(lbRes), connCh chan net.Conn) {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	defer close(lb.done)
	type res = lbRes
	fail := func(msg string, err error) {
		if err != nil {
			msg = msg + ": " + err.Error()
		}
		report(res{err: errors.New(msg)})
	}
	if err := ole.CoInitializeEx(0, ole.COINIT_APARTMENTTHREADED); err != nil {
		// S_FALSE (already initialised) is fine; any other error is reported below if COM then fails
		_ = err
	}
	defer ole.CoUninitialize()

	var mmde *wca.IMMDeviceEnumerator
	if err := wca.CoCreateInstance(wca.CLSID_MMDeviceEnumerator, 0, wca.CLSCTX_ALL, wca.IID_IMMDeviceEnumerator, &mmde); err != nil {
		fail("no audio system", err)
		return
	}
	defer mmde.Release()
	var mmd *wca.IMMDevice
	if err := mmde.GetDefaultAudioEndpoint(wca.ERender, wca.EConsole, &mmd); err != nil {
		fail("no sound output device", err)
		return
	}
	defer mmd.Release()
	var ac *wca.IAudioClient
	if err := mmd.Activate(wca.IID_IAudioClient, wca.CLSCTX_ALL, 0, &ac); err != nil {
		fail("cannot open the sound device", err)
		return
	}
	defer ac.Release()
	var wfx *wca.WAVEFORMATEX
	if err := ac.GetMixFormat(&wfx); err != nil {
		fail("cannot read the sound format", err)
		return
	}
	f := pcmFmt{rate: int(wfx.NSamplesPerSec), ch: int(wfx.NChannels), bits: int(wfx.WBitsPerSample), block: int(wfx.NBlockAlign)}
	tag := wfx.WFormatTag
	if tag == 0xFFFE && wfx.CbSize >= 22 { // WAVEFORMATEXTENSIBLE: the real tag is the first word of the sub-format GUID
		tag = *(*uint16)(unsafe.Pointer(uintptr(unsafe.Pointer(wfx)) + 24))
	}
	switch {
	case tag == 3 && f.bits == 32:
		f.float = true
	case tag == 1 && (f.bits == 16 || f.bits == 24 || f.bits == 32):
	default:
		fail(fmt.Sprintf("unsupported sound format (tag %d, %d bit)", tag, f.bits), nil)
		return
	}
	if err := ac.Initialize(wca.AUDCLNT_SHAREMODE_SHARED, wca.AUDCLNT_STREAMFLAGS_LOOPBACK, wca.REFERENCE_TIME(10000000), 0, wfx, nil); err != nil {
		fail("cannot start sound capture", err)
		return
	}
	var acc *wca.IAudioCaptureClient
	if err := ac.GetService(wca.IID_IAudioCaptureClient, &acc); err != nil {
		fail("cannot get the sound stream", err)
		return
	}
	defer acc.Release()
	report(res{f: f})

	var conn net.Conn
	select {
	case conn = <-connCh:
	case <-lb.stop:
		return
	case <-time.After(20 * time.Second):
		return
	}
	defer conn.Close()
	if err := ac.Start(); err != nil {
		return
	}
	defer ac.Stop()

	t0 := time.Now()
	var written int64
	zeros := make([]byte, f.block*f.rate) // one second of silence
	tick := time.NewTicker(10 * time.Millisecond)
	defer tick.Stop()
	for {
		select {
		case <-lb.stop:
			return
		case <-tick.C:
		}
		for {
			var n uint32
			if err := acc.GetNextPacketSize(&n); err != nil || n == 0 {
				break
			}
			var data *byte
			var frames, flags uint32
			var pos, qpc uint64
			if err := acc.GetBuffer(&data, &frames, &flags, &pos, &qpc); err != nil {
				break
			}
			size := int(frames) * f.block
			var werr error
			if flags&wca.AUDCLNT_BUFFERFLAGS_SILENT != 0 || data == nil {
				for left := size; left > 0 && werr == nil; {
					c := left
					if c > len(zeros) {
						c = len(zeros)
					}
					_, werr = conn.Write(zeros[:c])
					left -= c
				}
			} else {
				_, werr = conn.Write(unsafe.Slice(data, size))
			}
			acc.ReleaseBuffer(frames)
			if werr != nil {
				return
			}
			written += int64(frames)
		}
		expected := int64(time.Since(t0).Seconds() * float64(f.rate))
		if gap := expected - written; gap > int64(f.rate/50) { // more than 20 ms of nothing: fill with silence
			for left := int(gap) * f.block; left > 0; {
				c := left
				if c > len(zeros) {
					c = len(zeros)
				}
				if _, err := conn.Write(zeros[:c]); err != nil {
					return
				}
				left -= c
			}
			written = expected
		}
	}
}
