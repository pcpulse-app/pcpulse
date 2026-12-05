# M Recorder (Windows)

Simple screen recorder. Black background, red buttons, same look as M Clipboard / MD Player.
Designed by Mohamed Ibrahim © 2027.

- Gio UI, Go, no cgo. Records with a bundled ffmpeg (gdigrab + libx264 ultrafast, CRF 20). Both audio inputs are WASAPI captures of the Windows default devices (loop_windows.go, go-wca, pure Go): PC sound is the default output device in loopback mode, the microphone is the default input device in capture mode. Each one streams raw PCM to ffmpeg over its own local TCP socket and is padded with silence against the wall clock (WASAPI sends nothing while silent). Both inputs are forced to 48 kHz stereo and mixed with amix + alimiter. No dshow device names are used, so a device name can never break the recording. Screen capture tries gdigrab, gdigrab fixed size, ddagrab, gdigrab queued, gdigrab basic in turn; the one that works is remembered. ffmpeg messages are shown on screen and saved to %LOCALAPPDATA%\M Recorder\last-recording.log.
- F9 starts/stops from anywhere (RegisterHotKey). Window minimizes when recording starts.
- Output: Videos\M Recorder\M Recorder <date time>.mp4. Settings: %LOCALAPPDATA%\M Recorder.
- Self-update: tags list `mrecorder-windows-v*` in pcpulse-app/pcpulse, asset MRecorder-Windows-X.zip.
- Build: copy ffmpeg.exe (gyan.dev essentials 9.1, 110590976 bytes, sha256 ed8f66cb877087a96f5bbb40a2944f0e764f2ad8870d5cb647360d912e62bc07) gzipped to ffmpeg.exe.gz, then
  `GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build -ldflags "-H windowsgui -s -w" -o MRecorder.exe .`
- Header logo: logo.png is the transparent wordmark (white M, red dot, "M Recorder" and its small SCREEN RECORDER line) drawn at 80dp wide, centred in the header row; the dot is the same red as the rest of the app (148,0,0).
- Icon: rsrc_windows_amd64.syso carries one RT_GROUP_ICON at ordinal 1 (winres.json key "#1") with the logo at 16/24/32/48/64/128/256 px, so Explorer and Gio both find it; win_windows.go also sends WM_SETICON to the window at start (setAppIcon) so the taskbar icon does not depend on that lookup.
- last-recording.log holds the ffmpeg command line, the audio-input report (device name, format, seconds of real audio vs silence sent, peak level) and the last ffmpeg messages.
- ffmpeg.exe(.gz) is not in the repo (size). ffmpeg is GPL: https://ffmpeg.org
- Not tested on a real Windows machine. Engine logic tested on Linux with a synthetic video source.
