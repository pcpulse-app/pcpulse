# M Recorder (Windows)

Simple screen recorder. Black background, red buttons, same look as M Clipboard / MD Player.
Designed by Mohamed Ibrahim © 2027.

- Gio UI, Go, no cgo. Records with a bundled ffmpeg (gdigrab + libx264 ultrafast, CRF 20), microphone via dshow, PC sound via built-in WASAPI loopback (loop_windows.go, go-wca, pure Go): PCM is streamed to ffmpeg over a local TCP socket and padded with silence against the wall clock (WASAPI sends nothing while silent). Screen capture tries gdigrab, gdigrab fixed size, ddagrab, gdigrab queued, gdigrab basic in turn; the one that works is remembered. ffmpeg messages are shown on screen and saved to %LOCALAPPDATA%\M Recorder\last-recording.log.
- F9 starts/stops from anywhere (RegisterHotKey). Window minimizes when recording starts.
- Output: Videos\M Recorder\M Recorder <date time>.mp4. Settings: %LOCALAPPDATA%\M Recorder.
- Self-update: tags list `mrecorder-windows-v*` in pcpulse-app/pcpulse, asset MRecorder-Windows-X.zip.
- Build: copy ffmpeg.exe (gyan.dev essentials 9.1, 110590976 bytes, sha256 ed8f66cb877087a96f5bbb40a2944f0e764f2ad8870d5cb647360d912e62bc07) gzipped to ffmpeg.exe.gz, then
  `GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build -ldflags "-H windowsgui -s -w" -o MRecorder.exe .`
- ffmpeg.exe(.gz) is not in the repo (size). ffmpeg is GPL: https://ffmpeg.org
- Not tested on a real Windows machine. Engine logic tested on Linux with a synthetic video source.
