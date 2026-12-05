//go:build windows

package main

import (
	"errors"
	"fmt"
	"io"
	"math"
	"net"
	"runtime"
	"sync"
	"sync/atomic"
	"time"
	"unsafe"

	"github.com/go-ole/go-ole"
	"github.com/moutend/go-wca/pkg/wca"
)

// Capture records one Windows audio source with WASAPI and streams it to ffmpeg as raw PCM over a local
// socket. loopback=true records everything the PC plays (default output device); loopback=false records the
// default microphone. WASAPI sends nothing while a source is silent, so the stream is padded with silence
// against the wall clock to keep the audio the same length as the video.
type Capture struct {
	name    string // "PC sound" or "Microphone"
	dev     string // friendly device name, when Windows gives it
	monitor bool   // true: only measure the level, no ffmpeg stream
	ln      net.Listener
	stop    chan struct{}
	done    chan struct{}
	once    sync.Once
	f       pcmFmt
	real    int64  // frames that came from the device (not padding)
	total   int64  // frames sent to ffmpeg
	peak    uint64 // loudest sample since the capture started, as math.Float64bits of 0..1
	peakNow uint64 // loudest sample since the meter last read it
	frames  int64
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

type capRes struct {
	f   pcmFmt
	dev string
	err error
}

func startCapture(name string, loopback bool, devID string, monitor bool) ([]string, *Capture, error) {
	var ln net.Listener
	if !monitor {
		var err error
		ln, err = net.Listen("tcp4", "127.0.0.1:0")
		if err != nil {
			return nil, nil, err
		}
	}
	lb := &Capture{name: name, ln: ln, monitor: monitor, stop: make(chan struct{}), done: make(chan struct{})}
	rc := make(chan capRes, 1)
	connCh := make(chan net.Conn, 1)
	if ln != nil {
		go func() {
			c, err := ln.Accept()
			if err == nil {
				connCh <- c
			}
		}()
	}
	go lb.run(loopback, devID, func(v capRes) { rc <- v }, connCh)
	select {
	case r := <-rc:
		if r.err != nil {
			lb.Close()
			return nil, nil, r.err
		}
		lb.f, lb.dev = r.f, r.dev
		if monitor {
			return nil, lb, nil
		}
		args := []string{"-f", r.f.ffmpegName(), "-sample_rate", fmt.Sprint(r.f.rate), "-ch_layout", layoutName(r.f.ch),
			"-i", "tcp://" + ln.Addr().String()}
		return args, lb, nil
	case <-time.After(5 * time.Second):
		lb.Close()
		return nil, nil, errors.New("the sound device did not answer")
	}
}

func (lb *Capture) Close() {
	lb.once.Do(func() {
		close(lb.stop)
		if lb.ln != nil {
			lb.ln.Close()
		}
	})
}

func (lb *Capture) Wait() {
	select {
	case <-lb.done:
	case <-time.After(3 * time.Second):
	}
}

// Stats says what was recorded, for last-recording.log: a mic that shows peak 0.000 delivered only silence.
func (lb *Capture) Stats() string {
	rate := float64(lb.f.rate)
	if rate == 0 {
		rate = 1
	}
	return fmt.Sprintf("%s via WASAPI (%s): device %q, %d Hz %d ch %d-bit float=%v, audio from device %.1f s of %.1f s sent, peak level %.3f",
		lb.name, map[bool]string{true: "loopback", false: "capture"}[lb.name == "PC sound"], lb.dev, lb.f.rate, lb.f.ch, lb.f.bits, lb.f.float,
		float64(atomic.LoadInt64(&lb.real))/rate, float64(atomic.LoadInt64(&lb.total))/rate,
		math.Float64frombits(atomic.LoadUint64(&lb.peak)))
}

// Peak is the loudest sample since the capture started, 0..1.
func (lb *Capture) Peak() float64 {
	return math.Float64frombits(atomic.LoadUint64(&lb.peak))
}

// TakePeak is the loudest sample since the last call, for the live meter.
func (lb *Capture) TakePeak() float64 {
	return math.Float64frombits(atomic.SwapUint64(&lb.peakNow, 0))
}

// DeviceName is the Windows name of the endpoint that was opened.
func (lb *Capture) DeviceName() string { return lb.dev }

// Alive reports whether the capture is still running (a device can be unplugged mid-stream).
func (lb *Capture) Alive() bool {
	select {
	case <-lb.done:
		return false
	default:
		return true
	}
}

func (lb *Capture) notePeak(data []byte, f pcmFmt) {
	var pk float64
	switch {
	case f.float:
		n := len(data) / 4
		s := unsafe.Slice((*float32)(unsafe.Pointer(&data[0])), n)
		for _, v := range s {
			if a := math.Abs(float64(v)); a > pk {
				pk = a
			}
		}
	case f.bits == 16:
		n := len(data) / 2
		s := unsafe.Slice((*int16)(unsafe.Pointer(&data[0])), n)
		for _, v := range s {
			if a := math.Abs(float64(v)) / 32768; a > pk {
				pk = a
			}
		}
	default:
		return
	}
	if pk > math.Float64frombits(atomic.LoadUint64(&lb.peak)) {
		atomic.StoreUint64(&lb.peak, math.Float64bits(pk))
	}
	if pk > math.Float64frombits(atomic.LoadUint64(&lb.peakNow)) {
		atomic.StoreUint64(&lb.peakNow, math.Float64bits(pk))
	}
}

func (lb *Capture) run(loopback bool, devID string, report func(capRes), connCh chan net.Conn) {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	defer close(lb.done)
	fail := func(msg string, err error) {
		if err != nil {
			msg = msg + ": " + err.Error()
		}
		report(capRes{err: errors.New(lb.name + ": " + msg)})
	}
	failText := func(msg string) {
		report(capRes{err: errors.New(lb.name + ": " + msg)})
	}
	ole.CoInitializeEx(0, ole.COINIT_APARTMENTTHREADED)
	defer ole.CoUninitialize()

	var mmde *wca.IMMDeviceEnumerator
	if err := wca.CoCreateInstance(wca.CLSID_MMDeviceEnumerator, 0, wca.CLSCTX_ALL, wca.IID_IMMDeviceEnumerator, &mmde); err != nil {
		fail("no audio system", err)
		return
	}
	defer mmde.Release()
	flow := uint32(wca.ECapture)
	flags := uint32(0)
	if loopback {
		flow = wca.ERender
		flags = wca.AUDCLNT_STREAMFLAGS_LOOPBACK
	}
	var mmd *wca.IMMDevice
	if !loopback && devID != "" {
		d, derr := getDeviceByID(mmde, devID)
		if derr != nil || d == nil {
			// the saved device is gone (unplugged): use the default one instead of failing
			if err := mmde.GetDefaultAudioEndpoint(flow, wca.EConsole, &mmd); err != nil {
				failText(audioErrText("the chosen microphone is gone and Windows has no default microphone", derr))
				return
			}
		} else {
			mmd = d
		}
	} else if err := mmde.GetDefaultAudioEndpoint(flow, wca.EConsole, &mmd); err != nil {
		failText(audioErrText("no default sound device (check Windows sound settings)", err))
		return
	}
	defer mmd.Release()
	dev := friendlyName(mmd)
	var ac *wca.IAudioClient
	if err := mmd.Activate(wca.IID_IAudioClient, wca.CLSCTX_ALL, 0, &ac); err != nil {
		failText(audioErrText("cannot open the sound device", err))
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
	if err := ac.Initialize(wca.AUDCLNT_SHAREMODE_SHARED, flags, wca.REFERENCE_TIME(10000000), 0, wfx, nil); err != nil {
		failText(audioErrText("cannot start sound capture", err))
		return
	}
	var acc *wca.IAudioCaptureClient
	if err := ac.GetService(wca.IID_IAudioCaptureClient, &acc); err != nil {
		failText("cannot get the sound stream: " + err.Error())
		return
	}
	defer acc.Release()
	report(capRes{f: f, dev: dev})

	var w io.Writer = io.Discard
	if !lb.monitor {
		var conn net.Conn
		select {
		case conn = <-connCh:
		case <-lb.stop:
			return
		case <-time.After(20 * time.Second):
			return
		}
		defer conn.Close()
		w = conn
	}
	if err := ac.Start(); err != nil {
		return
	}
	defer ac.Stop()

	t0 := time.Now()
	zeros := make([]byte, f.block*f.rate) // one second of silence
	pad := func(frames int64) bool {
		for left := int(frames) * f.block; left > 0; {
			c := left
			if c > len(zeros) {
				c = len(zeros)
			}
			if _, err := w.Write(zeros[:c]); err != nil {
				return false
			}
			left -= c
		}
		atomic.AddInt64(&lb.total, frames)
		return true
	}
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
			var frames, pflags uint32
			var pos, qpc uint64
			if err := acc.GetBuffer(&data, &frames, &pflags, &pos, &qpc); err != nil {
				break
			}
			size := int(frames) * f.block
			ok := true
			if pflags&wca.AUDCLNT_BUFFERFLAGS_SILENT != 0 || data == nil || size == 0 {
				ok = pad(int64(frames))
			} else {
				buf := unsafe.Slice(data, size)
				lb.notePeak(buf, f)
				if _, err := w.Write(buf); err != nil {
					ok = false
				} else {
					atomic.AddInt64(&lb.real, int64(frames))
					atomic.AddInt64(&lb.total, int64(frames))
				}
			}
			acc.ReleaseBuffer(frames)
			if !ok {
				return
			}
		}
		expected := int64(time.Since(t0).Seconds() * float64(f.rate))
		if gap := expected - atomic.LoadInt64(&lb.total); gap > int64(f.rate/50) { // more than 20 ms of nothing: fill with silence
			if !pad(gap) {
				return
			}
		}
	}
}
