# M Rename (Batch File Renamer) - build notes

Windows 64-bit desktop app, Go + Gio (gioui.org v0.10.3), no cgo on Windows.
Source of release `mrename-windows-v1.0.0`.

## Windows exe (cross-compiled from Linux, no cgo)

    go install github.com/tc-hib/go-winres@latest
    ~/go/bin/go-winres make --in winres.json --out rsrc --arch amd64
    GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build \
      -ldflags "-H windowsgui -s -w" -o MRename.exe .

winres.json carries the icon, the version info and a per-monitor-v2 DPI
manifest. The app writes only where the user points it, and its log goes to
%LOCALAPPDATA%.

## Preview build + screenshots (Linux, needs the Gio cgo deps)

Same sysroot recipe as `mrepairflash-windows/BUILD.md` (jammy dev debs into
/tmp/sysroot). Then:

    go build -tags preview -o /tmp/mrename-preview .
    go test ./...        # natural sort, naming, plan, rename, no-overwrite, undo

`preview.go` (build tag `preview`) loads files from a folder, fills the fields
and can force a display scale, so every screen can be captured:
MRN_DEMO_DIR, MRN_NAME, MRN_FROM, MRN_TO, MRN_SEP, MRN_NOPAD, MRN_SIZE,
MRN_SCALE, MRN_NO_UPDATE.

## Layout

- `main.go` window, app state, add/remove/clear, start rename, undo
- `ui.go` header, settings row, toolbar, list, bottom bar, footer
- `model.go` settings, naming, plan, natural sort
- `rename.go` the rename itself, skip rules, undo
- `files_windows.go` file picker, reveal, drag and drop hook
- `update.go` self update from tags `mrename-windows-v*` in pcpulse-app/pcpulse

## Release

Token: vault item "GitHub PCPulse release token" (sandbox copy via
`tools vault write-file`), then POST to
https://api.github.com/repos/pcpulse-app/pcpulse/releases and upload the asset
to uploads.github.com. Zip = mrename/MRename.exe + mrename/README.txt.
Never delete a release the user already has a link for; publish a new tag.
