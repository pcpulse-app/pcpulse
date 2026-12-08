# M Repair Flash - build notes

Windows 64-bit desktop app, Go + Gio (gioui.org v0.10.3), no cgo on Windows.
Source of release mrepairflash-windows-v1.0.0.

## Windows exe (cross-compiled from Linux, no cgo)

    go install github.com/tc-hib/go-winres@latest
    ~/go/bin/go-winres make --in winres.json --out rsrc --arch amd64
    GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build \
      -ldflags "-H windowsgui -s -w" -o MRepairFlash.exe .

winres.json carries the icon, the version info and the requireAdministrator
manifest (the app must be elevated to write to a raw disk).

## Preview build + screenshots (Linux, needs the Gio cgo deps)

The sandbox has no X11/xkbcommon/wayland dev headers, so a sysroot is built by
downloading the jammy dev debs into /tmp/sysroot:

  libxkbcommon-dev, libxkbcommon-x11-dev, libwayland-dev, libx11-dev,
  libx11-xcb-dev, x11proto-dev, libvulkan-dev, libxcb1-dev, libxau-dev,
  libxdmcp-dev, libegl-dev, libgl-dev, libgles-dev, libxfixes-dev,
  libxcursor-dev, libxrender-dev, libxext-dev, libxrandr-dev
  (from http://archive.ubuntu.com/ubuntu/pool/...), then:

    for f in *.deb; do dpkg-deb -x "$f" /tmp/sysroot; done
    rm -f /tmp/sysroot/usr/lib/x86_64-linux-gnu/*.a
    mkdir -p /tmp/lib && cd /tmp/lib && \
      for d in /usr/lib/x86_64-linux-gnu/*.so.*; do b=$(basename "$d"); \
        ln -sf "$d" "${b%%.so*}.so"; done
    # fake .pc files (Version 1.14) for libffi, xcb-xkb, xcb-xinput,
    # xcb-randr, xcb-xfixes, xcb-shm, xkbcommon-x11 in /tmp/sysroot/pc

    export PKG_CONFIG_PATH=/tmp/sysroot/usr/lib/x86_64-linux-gnu/pkgconfig:/tmp/sysroot/usr/share/pkgconfig:/tmp/sysroot/pc
    export CGO_CFLAGS="-I/tmp/sysroot/usr/include -I/tmp/sysroot/usr/include/x86_64-linux-gnu"
    export CGO_LDFLAGS="-L/tmp/sysroot/usr/lib/x86_64-linux-gnu"
    go build -ldflags "-extldflags=-L/tmp/lib" -o mflash .
    go test -ldflags "-extldflags=-L/tmp/lib" -run "TestVerify|TestFast" -v .

Screenshots (no window manager needed; ImageMagick's import has no X11
delegate here, so capture with xwd and decode it with a small Python script):

    Xvfb :99 -screen 0 1240x820x24 &
    DISPLAY=:99 MFLASH_TAB=drives ./mflash &
    DISPLAY=:99 xwd -root -silent > shot.xwd   # then decode to PNG with PIL

The preview build answers with sample drives. Env switches:
MFLASH_TAB=drives|repair|verify|help|log and
MFLASH_DEMO=confirm|repairprogress|verifyprogress|verifyresult|checkfail.

## Release

Token: vault item "GitHub PCPulse release token" (sandbox copy via
`tools vault write-file`), then POST to
https://api.github.com/repos/pcpulse-app/pcpulse/releases and upload the asset
to uploads.github.com. Zip = MRepairFlash.exe + README.txt. Never delete a
release the user already has a link for; publish a new tag instead.
