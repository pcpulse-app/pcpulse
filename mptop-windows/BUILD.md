# M P to P (Photos to PDF) - build notes

Windows 64-bit desktop app, Go + Gio (gioui.org v0.10.3), no cgo on Windows.
Source of release `mptop-windows-v1.0.0`.

## Windows exe (cross-compiled from Linux, no cgo)

    go install github.com/tc-hib/go-winres@latest
    ~/go/bin/go-winres make --in winres.json --out rsrc --arch amd64
    GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build \
      -ldflags "-H windowsgui -s -w" -o MPToP.exe .

winres.json carries the icon and the version info. No manifest needed: the app
writes only where the user points it and its log goes to %LOCALAPPDATA%.

## Preview build + screenshots (Linux, needs the Gio cgo deps)

Same sysroot recipe as `mrepairflash-windows/BUILD.md`. Then:

    go build -tags preview -o /tmp/mptop-preview .

`preview.go` (build tag `preview`) supplies the open/reveal helpers that the
Windows build gets from `files_windows.go`, and `logfile_other.go` /
`files_other.go` cover the non-Windows builds so `go vet ./...` and `go test`
work on Linux.

## Tests

    go test ./...        # natural sort, multi-select parsing, PDF writer, GIF, 140 pages, cancel

## Layout

- `main.go` window, drag and drop hook (WM_DROPFILES subclass), add/save dialogs
- `ui.go` layout, list, progress, saved state
- `model.go` natural sort and picture list
- `pdf.go` PDF writer (A4 or picture size, JPEG passthrough, EXIF orientation)
- `multi.go` parsing the folder+names buffer from the multi-select dialog
- `files_windows.go` / `files_other.go` open dialog, save dialog, open/reveal
- `update.go` self update from tags `mptop-windows-v*` in pcpulse-app/pcpulse
