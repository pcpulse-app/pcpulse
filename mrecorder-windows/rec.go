package main

import (
	"bytes"
	"compress/gzip"
	_ "embed"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"strings"
	"sync"
	"time"
)

const (
	Version    = "1.0.8"
	UpdateRepo = "pcpulse-app/pcpulse"
	TagPrefix  = "mrecorder-windows-v"
	ffmpegSize = 110590976 // size of the bundled ffmpeg.exe, used to detect a missing or damaged copy
)

//go:embed ffmpeg.exe.gz
var ffmpegGz []byte

// ---------- settings ----------

type Config struct {
	FPS    int    `json:"fps"`
	Mic    string `json:"mic"`    // "" = off, otherwise the microphone is recorded
	MicDev string `json:"micDev"` // WASAPI endpoint id; "" = the Windows default microphone
	Sound  bool   `json:"sound"`  // record what the PC plays
	Dir    string `json:"dir"`    // where recordings are saved, "" = Videos\M Recorder
	Grab   int    `json:"grab"`   // index of the screen-capture method that worked last time
}

// micDefault is stored in Config.Mic when the microphone is on; Config.MicDev says which input
// device ("" = the Windows default one).
const micDefault = "default"

var (
	cfg   = Config{FPS: 30, Sound: true}
	cfgMu sync.Mutex
)

func cfgPath() string { return filepath.Join(dataDir(), "config.json") }

func loadConfig() {
	b, err := os.ReadFile(cfgPath())
	if err != nil {
		return
	}
	cfgMu.Lock()
	defer cfgMu.Unlock()
	json.Unmarshal(b, &cfg)
	if cfg.FPS != 60 {
		cfg.FPS = 30
	}
}

func saveConfig() {
	cfgMu.Lock()
	b, _ := json.Marshal(cfg)
	cfgMu.Unlock()
	os.MkdirAll(dataDir(), 0755)
	os.WriteFile(cfgPath(), b, 0644)
}

// ---------- bundled ffmpeg ----------

// ensureFFmpeg unpacks the bundled ffmpeg next to the settings the first time (and again if it is damaged).
func ensureFFmpeg() (string, error) {
	p := filepath.Join(dataDir(), "ffmpeg.exe")
	if st, err := os.Stat(p); err == nil && st.Size() == ffmpegSize {
		return p, nil
	}
	if err := os.MkdirAll(dataDir(), 0755); err != nil {
		return "", err
	}
	zr, err := gzip.NewReader(bytes.NewReader(ffmpegGz))
	if err != nil {
		return "", err
	}
	tmp := p + ".tmp"
	f, err := os.Create(tmp)
	if err != nil {
		return "", err
	}
	n, err := io.Copy(f, zr)
	f.Close()
	if err != nil || n != ffmpegSize {
		os.Remove(tmp)
		return "", errors.New("could not unpack the recorder engine")
	}
	os.Remove(p)
	if err := os.Rename(tmp, p); err != nil {
		return "", err
	}
	return p, nil
}

// ---------- recording ----------

type Options struct {
	FPS       int
	Sound     []string      // input arguments of the PC-sound stream (see startCapture), nil = none
	MicIn     []string      // input arguments of the microphone stream (see startCapture), nil = none
	OnExit    func()        // called when ffmpeg has ended, before last-recording.log is written
	StopAudio func()        // ends the audio streams; used when ffmpeg does not finish after "q" because it waits for audio data
	LogExtra  func() string // extra lines for last-recording.log: which audio inputs were really used
	Out       string        // output .mp4
	VideoIn   []string      // test hook: replaces the screen input
	Grab      int           // which screen-capture method to use, see grabName
}

const grabCount = 5

func grabName(g int) string {
	return []string{"gdigrab", "gdigrab fixed size", "ddagrab", "gdigrab queued", "gdigrab basic"}[g%grabCount]
}

// grabArgs lists the ways ffmpeg can read the screen on Windows; the recorder tries them in turn.
func grabArgs(g, fps int) []string {
	f := strconv.Itoa(fps)
	switch g % grabCount {
	case 1:
		w, h := screenSize()
		a := []string{"-f", "gdigrab", "-framerate", f, "-offset_x", "0", "-offset_y", "0"}
		if w > 0 && h > 0 {
			a = append(a, "-video_size", fmt.Sprintf("%dx%d", w, h))
		}
		return append(a, "-i", "desktop")
	case 2:
		return []string{"-f", "lavfi", "-i", "ddagrab=0:framerate=" + f + ":draw_mouse=1,hwdownload,format=bgra"}
	case 3:
		return []string{"-thread_queue_size", "512", "-f", "gdigrab", "-framerate", f, "-draw_mouse", "1", "-i", "desktop"}
	case 4:
		return []string{"-f", "gdigrab", "-i", "desktop"}
	}
	return []string{"-f", "gdigrab", "-framerate", f, "-draw_mouse", "1", "-i", "desktop"}
}

func buildArgs(o Options) []string {
	a := []string{"-hide_banner", "-y"}
	if len(o.VideoIn) > 0 {
		a = append(a, o.VideoIn...)
	} else {
		a = append(a, grabArgs(o.Grab, o.FPS)...)
	}
	n := 0
	if len(o.Sound) > 0 {
		a = append(a, o.Sound...)
		n++
	}
	if len(o.MicIn) > 0 {
		a = append(a, o.MicIn...)
		n++
	}
	a = append(a, "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2")
	// every audio input is forced to the same format before mixing, because the microphone and the
	// PC-sound loopback rarely arrive in the same sample rate or channel layout
	const fmtA = "aformat=sample_rates=48000:channel_layouts=stereo"
	switch n {
	case 1:
		a = append(a, "-map", "0:v", "-map", "1:a", "-af", fmtA+",aresample=async=1000")
	case 2:
		a = append(a, "-filter_complex",
			"[1:a]"+fmtA+"[a1];[2:a]"+fmtA+"[a2];[a1][a2]amix=inputs=2:duration=longest:normalize=0,alimiter=limit=0.95,aresample=async=1000[a]",
			"-map", "0:v", "-map", "[a]")
	}
	a = append(a, "-c:v", "libx264", "-preset", "ultrafast", "-crf", "20", "-pix_fmt", "yuv420p")
	if n > 0 {
		a = append(a, "-c:a", "aac", "-b:a", "192k")
	}
	a = append(a, o.Out)
	return a
}

type tail struct {
	mu sync.Mutex
	b  []byte
}

func (t *tail) Write(p []byte) (int, error) {
	t.mu.Lock()
	t.b = append(t.b, p...)
	if len(t.b) > 20000 {
		t.b = t.b[len(t.b)-20000:]
	}
	t.mu.Unlock()
	return len(p), nil
}

func (t *tail) text() string {
	t.mu.Lock()
	defer t.mu.Unlock()
	return string(t.b)
}

// last returns the last two meaningful lines of ffmpeg's messages (the reason is usually in the line before the final one).
func (t *tail) last() string {
	lines := strings.Split(strings.TrimSpace(strings.ReplaceAll(t.text(), "\r", "\n")), "\n")
	var out []string
	for i := len(lines) - 1; i >= 0 && len(out) < 2; i-- {
		if s := strings.TrimSpace(lines[i]); s != "" && !strings.HasPrefix(s, "frame=") {
			out = append([]string{s}, out...)
		}
	}
	return strings.Join(out, " | ")
}

func logPath() string { return filepath.Join(dataDir(), "last-recording.log") }

type Recorder struct {
	mu        sync.Mutex
	cmd       *exec.Cmd
	stdin     io.WriteCloser
	errTail   *tail
	done      chan struct{}
	Running   bool
	Started   time.Time
	Path      string // file being written / last file
	Err       string // last problem, shown on screen
	Saved     string // last finished recording
	stopped   bool
	stopAudio func()
}

var rec = &Recorder{}

func (r *Recorder) IsRunning() bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.Running
}

func (r *Recorder) Elapsed() time.Duration {
	r.mu.Lock()
	defer r.mu.Unlock()
	if !r.Running {
		return 0
	}
	return time.Since(r.Started)
}

func (r *Recorder) Start(ff string, o Options) error {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.Running {
		return nil
	}
	if err := os.MkdirAll(filepath.Dir(o.Out), 0755); err != nil {
		r.Err = "Cannot create the folder: " + err.Error()
		return err
	}
	cmd := exec.Command(ff, buildArgs(o)...)
	hideWindow(cmd)
	in, err := cmd.StdinPipe()
	if err != nil {
		r.Err = err.Error()
		return err
	}
	et := &tail{}
	cmd.Stderr = et
	if err := cmd.Start(); err != nil {
		r.Err = "Could not start the recorder engine"
		return err
	}
	r.cmd, r.stdin, r.errTail = cmd, in, et
	r.done = make(chan struct{})
	r.Running, r.Started, r.Path, r.Err, r.stopped = true, time.Now(), o.Out, "", false
	r.stopAudio = o.StopAudio
	go func(c *exec.Cmd, done chan struct{}) {
		werr := c.Wait()
		if o.OnExit != nil {
			o.OnExit() // closes the audio streams, so their statistics are final
		}
		extra := ""
		if o.LogExtra != nil {
			extra = o.LogExtra() + "\n"
		}
		os.MkdirAll(filepath.Dir(logPath()), 0755)
		os.WriteFile(logPath(), []byte(strings.Join(c.Args, " ")+"\n"+extra+"\n"+r.errTail.text()), 0644)
		r.mu.Lock()
		r.Running = false
		st, serr := os.Stat(r.Path)
		if r.stopped && serr == nil && st.Size() > 1000 {
			r.Saved = r.Path
		} else if !r.stopped || serr != nil || st.Size() <= 1000 {
			msg := r.errTail.last()
			if msg == "" && werr != nil {
				msg = werr.Error()
			}
			r.Err = "Recording failed: " + msg
		}
		r.mu.Unlock()
		close(done)
	}(cmd, r.done)
	return nil
}

// Stop asks ffmpeg to finish the file properly, and only kills it if it does not answer.
func (r *Recorder) Stop() {
	r.mu.Lock()
	if !r.Running {
		r.mu.Unlock()
		return
	}
	r.stopped = true
	in, cmd, done := r.stdin, r.cmd, r.done
	r.mu.Unlock()
	io.WriteString(in, "q\n")
	in.Close()
	select {
	case <-done:
		return
	case <-time.After(2 * time.Second):
	}
	r.mu.Lock()
	sa := r.stopAudio
	r.mu.Unlock()
	if sa != nil {
		sa()
	}
	select {
	case <-done:
	case <-time.After(15 * time.Second):
		cmd.Process.Kill()
		<-done
	}
}

func fmtDur(d time.Duration) string {
	s := int(d.Seconds())
	return fmt.Sprintf("%02d:%02d:%02d", s/3600, s/60%60, s%60)
}

func saveDir() string {
	cfgMu.Lock()
	d := cfg.Dir
	cfgMu.Unlock()
	if d == "" {
		return videosDir()
	}
	return d
}

func newOutPath() string {
	return filepath.Join(saveDir(), "M Recorder "+time.Now().Format("2006-01-02 15-04-05")+".mp4")
}
