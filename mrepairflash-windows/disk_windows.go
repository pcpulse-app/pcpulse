//go:build windows

package main

import (
	"errors"
	"fmt"
	"os"
	"os/exec"
	"strings"
	"syscall"
	"time"
	"unsafe"

	"golang.org/x/sys/windows"
	"golang.org/x/sys/windows/registry"
)

var (
	modkernel32               = windows.NewLazySystemDLL("kernel32.dll")
	procSetFilePointerEx      = modkernel32.NewProc("SetFilePointerEx")
	procGetDriveTypeW         = modkernel32.NewProc("GetDriveTypeW")
	procGetVolumeInformationW = modkernel32.NewProc("GetVolumeInformationW")
)

const (
	driveRemovable = 2

	ioctlDiskGetLengthInfo      = 0x0007405C
	ioctlDiskIsWritable         = 0x00070024
	ioctlStorageGetDeviceNumber = 0x002D1080
	ioctlStorageQueryProperty   = 0x002D1400
	ioctlDiskSetDiskAttributes  = 0x0007C0F4
	ioctlVolumeGetDiskExtents   = 0x00560000

	fsctlLockVolume     = 0x00090018
	fsctlDismountVolume = 0x00090020

	storageDeviceProperty = 0
	propertyStandardQuery = 0

	diskAttributeReadOnly = 2
)

type storageDeviceNumber struct {
	DeviceType      uint32
	DeviceNumber    uint32
	PartitionNumber uint32
}

type diskLengthInfo struct {
	Length int64
}

type storagePropertyQuery struct {
	PropertyId uint32
	QueryType  uint32
}

type storageDeviceDescriptor struct {
	Version               uint32
	Size                  uint32
	DeviceType            byte
	DeviceTypeModifier    byte
	RemovableMedia        byte
	CommandQueueing       byte
	VendorIDOffset        uint32
	ProductIDOffset       uint32
	ProductRevisionOffset uint32
	SerialNumberOffset    uint32
	BusType               uint32
	RawPropertiesLength   uint32
}

type diskExtent struct {
	DiskNumber     uint32
	StartingOffset int64
	ExtentLength   int64
}

type volumeDiskExtents struct {
	NumberOfDiskExtents uint32
	Extents             [8]diskExtent
}

type setDiskAttributes struct {
	Version    uint32
	Persist    byte
	Attributes uint32
	Mask       uint32
}

type winBackend struct{}

func newBackend() Backend { return winBackend{} }

func structBytes(p unsafe.Pointer, n int) []byte {
	return unsafe.Slice((*byte)(p), n)
}

func openPath(path string, write bool) (windows.Handle, error) {
	access := uint32(windows.GENERIC_READ)
	if write {
		access |= windows.GENERIC_WRITE
	}
	p, err := windows.UTF16PtrFromString(path)
	if err != nil {
		return 0, err
	}
	return windows.CreateFile(p, access,
		windows.FILE_SHARE_READ|windows.FILE_SHARE_WRITE|windows.FILE_SHARE_DELETE,
		nil, windows.OPEN_EXISTING, 0, 0)
}

func devIoctl(h windows.Handle, code uint32, in, out []byte) (uint32, error) {
	var ret uint32
	var inP, outP *byte
	if len(in) > 0 {
		inP = &in[0]
	}
	if len(out) > 0 {
		outP = &out[0]
	}
	err := windows.DeviceIoControl(h, code, inP, uint32(len(in)), outP, uint32(len(out)), &ret, nil)
	return ret, err
}

func seekTo(h windows.Handle, off int64) error {
	var np int64
	r, _, e := procSetFilePointerEx.Call(uintptr(h), uintptr(off), uintptr(unsafe.Pointer(&np)), 0)
	if r == 0 {
		return e
	}
	return nil
}

func readAt(h windows.Handle, off int64, buf []byte) error {
	if err := seekTo(h, off); err != nil {
		return err
	}
	var got uint32
	return windows.ReadFile(h, buf, &got, nil)
}

func writeAt(h windows.Handle, off int64, buf []byte) error {
	if err := seekTo(h, off); err != nil {
		return err
	}
	var done uint32
	return windows.WriteFile(h, buf, &done, nil)
}

type diskInfo struct {
	model     string
	bus       string
	removable bool
	size      uint64
	writable  bool
	tableOK   bool
	headerErr string
}

func busName(b uint32) string {
	switch b {
	case 1:
		return "SCSI"
	case 2:
		return "ATAPI"
	case 3:
		return "ATA"
	case 4:
		return "1394"
	case 6:
		return "Fibre"
	case 7:
		return "USB"
	case 8:
		return "RAID"
	case 9:
		return "iSCSI"
	case 10:
		return "SAS"
	case 11:
		return "SATA"
	case 12:
		return "SD"
	case 13:
		return "MMC"
	case 17:
		return "NVMe"
	}
	return ""
}

func probeDisk(n int) (*diskInfo, error) {
	path := fmt.Sprintf(`\\.\PhysicalDrive%d`, n)
	h, err := openPath(path, false)
	if err != nil {
		return nil, err
	}
	defer windows.CloseHandle(h)
	info := &diskInfo{writable: true}

	// Controller description: removable flag, vendor and product strings.
	buf := make([]byte, 1024)
	q := storagePropertyQuery{PropertyId: storageDeviceProperty, QueryType: propertyStandardQuery}
	if got, err := devIoctl(h, ioctlStorageQueryProperty, structBytes(unsafe.Pointer(&q), int(unsafe.Sizeof(q))), buf); err == nil && got >= 36 {
		desc := (*storageDeviceDescriptor)(unsafe.Pointer(&buf[0]))
		info.removable = desc.RemovableMedia != 0
		info.bus = busName(desc.BusType)
		vendor := ""
		product := ""
		if desc.VendorIDOffset > 0 && int(desc.VendorIDOffset) < len(buf) {
			vendor = cString(buf[desc.VendorIDOffset:])
		}
		if desc.ProductIDOffset > 0 && int(desc.ProductIDOffset) < len(buf) {
			product = cString(buf[desc.ProductIDOffset:])
		}
		info.model = strings.TrimSpace(vendor + " " + product)
	}
	if info.bus == "USB" || info.bus == "SD" || info.bus == "MMC" {
		info.removable = true
	}

	var li diskLengthInfo
	if _, err := devIoctl(h, ioctlDiskGetLengthInfo, nil, structBytes(unsafe.Pointer(&li), int(unsafe.Sizeof(li)))); err == nil {
		info.size = uint64(li.Length)
	}

	if _, err := devIoctl(h, ioctlDiskIsWritable, nil, nil); err != nil {
		info.writable = false
	}
	if policyWriteProtected() {
		info.writable = false
	}

	mbr := make([]byte, 512)
	if err := readAt(h, 0, mbr); err == nil {
		info.tableOK = mbr[510] == 0x55 && mbr[511] == 0xAA
	} else {
		info.headerErr = cleanErr(err)
	}
	return info, nil
}

func cString(b []byte) string {
	for i, c := range b {
		if c == 0 {
			return string(b[:i])
		}
	}
	return string(b)
}

// cleanErr turns a Windows error into the sentence a person reads.
func cleanErr(err error) string {
	if err == nil {
		return ""
	}
	var errno syscall.Errno
	if errors.As(err, &errno) {
		switch errno {
		case 23:
			return "Data error (cyclic redundancy check)"
		case 21:
			return "The device is not ready"
		case 19:
			return "The media is write protected"
		case 5:
			return "Access is denied"
		case 1117:
			return "The request could not be performed because of an I/O device error"
		}
		return errno.Error()
	}
	return err.Error()
}

func policyWriteProtected() bool {
	k, err := registry.OpenKey(registry.LOCAL_MACHINE, `SYSTEM\CurrentControlSet\Control\StorageDevicePolicies`, registry.QUERY_VALUE)
	if err != nil {
		return false
	}
	defer k.Close()
	v, _, err := k.GetIntegerValue("WriteProtect")
	return err == nil && v == 1
}

type volInfo struct {
	letter  string
	fs      string
	label   string
	errText string
}

func volumeMap() map[int][]volInfo {
	out := map[int][]volInfo{}
	for c := 'A'; c <= 'Z'; c++ {
		letter := string(c) + ":"
		root := letter + `\`
		rt, err := syscall.UTF16PtrFromString(root)
		if err != nil {
			continue
		}
		r, _, _ := procGetDriveTypeW.Call(uintptr(unsafe.Pointer(rt)))
		if int(r) != driveRemovable {
			continue
		}
		vi := volInfo{letter: letter}
		fsBuf := make([]uint16, 64)
		labBuf := make([]uint16, 261)
		var vsn, maxLen, flags uint32
		ok, _, e := procGetVolumeInformationW.Call(
			uintptr(unsafe.Pointer(rt)),
			uintptr(unsafe.Pointer(&labBuf[0])), uintptr(len(labBuf)),
			uintptr(unsafe.Pointer(&vsn)), uintptr(unsafe.Pointer(&maxLen)), uintptr(unsafe.Pointer(&flags)),
			uintptr(unsafe.Pointer(&fsBuf[0])), uintptr(len(fsBuf)))
		if ok == 0 {
			vi.errText = cleanErr(e)
			// Read the volume header directly: a CRC error here is the
			// "K: is not accessible" case, and worth naming precisely.
			if vh, err := openPath(`\\.\`+letter, false); err == nil {
				head := make([]byte, 512)
				if err := readAt(vh, 0, head); err != nil {
					vi.errText = cleanErr(err)
				}
				windows.CloseHandle(vh)
			}
		} else {
			vi.fs = windows.UTF16ToString(fsBuf)
			vi.label = windows.UTF16ToString(labBuf)
		}
		if disk, err := diskOfVolume(letter); err == nil {
			out[disk] = append(out[disk], vi)
		}
	}
	return out
}

func diskOfVolume(letter string) (int, error) {
	h, err := openPath(`\\.\`+letter, false)
	if err != nil {
		return 0, err
	}
	defer windows.CloseHandle(h)
	buf := make([]byte, int(unsafe.Sizeof(volumeDiskExtents{})))
	n, err := devIoctl(h, ioctlVolumeGetDiskExtents, nil, buf)
	if err != nil {
		return 0, err
	}
	if n < 8 {
		return 0, errors.New("no disk extents")
	}
	ext := (*volumeDiskExtents)(unsafe.Pointer(&buf[0]))
	if ext.NumberOfDiskExtents < 1 {
		return 0, errors.New("no disk extents")
	}
	return int(ext.Extents[0].DiskNumber), nil
}

func systemDiskNumber() int {
	if n, err := diskOfVolume("C:"); err == nil {
		return n
	}
	return -1
}

func (winBackend) List() ([]Drive, error) {
	vols := volumeMap()
	sys := systemDiskNumber()
	var out []Drive
	for n := 0; n < 24; n++ {
		info, err := probeDisk(n)
		if err != nil {
			continue
		}
		if !info.removable {
			continue
		}
		if n == sys {
			continue
		}
		d := Drive{
			Phys:      n,
			Model:     info.model,
			Bus:       info.bus,
			Reported:  info.size,
			Removable: true,
			Readable:  true,
			TableOK:   info.tableOK,
			WriteProt: !info.writable,
			VolumeErr: info.headerErr,
		}
		if d.Model == "" {
			d.Model = "USB drive"
		}
		for _, v := range vols[n] {
			d.Letters = append(d.Letters, v.letter)
			if v.fs != "" {
				d.FS = v.fs
				d.Label = v.label
			}
			if v.errText != "" && d.VolumeErr == "" {
				d.VolumeErr = v.errText
			}
		}
		if d.FS == "" && len(d.Letters) > 0 {
			d.FS = "RAW"
		}
		out = append(out, d)
	}
	return out, nil
}

func (winBackend) Admin() bool {
	var sid *windows.SID
	err := windows.AllocateAndInitializeSid(&windows.SECURITY_NT_AUTHORITY, 2,
		windows.SECURITY_BUILTIN_DOMAIN_RID, windows.DOMAIN_ALIAS_RID_ADMINS,
		0, 0, 0, 0, 0, 0, &sid)
	if err != nil {
		return false
	}
	defer windows.FreeSid(sid)
	member, err := windows.GetCurrentProcessToken().IsMember(sid)
	return err == nil && member
}

func (winBackend) Relaunch() error {
	exe, err := os.Executable()
	if err != nil {
		return err
	}
	verb, _ := windows.UTF16PtrFromString("runas")
	file, _ := windows.UTF16PtrFromString(exe)
	return windows.ShellExecute(0, verb, file, nil, nil, windows.SW_SHOWNORMAL)
}

// lockVolumes locks and dismounts every mounted volume of the disk so raw
// writes to the physical drive are allowed. Windows refuses to format a volume
// that is in use, and refuses raw writes while a volume is mounted.
func lockVolumes(d Drive) ([]windows.Handle, error) {
	var handles []windows.Handle
	var firstErr error
	for _, letter := range d.Letters {
		h, err := openPath(`\\.\`+letter, true)
		if err != nil {
			if firstErr == nil {
				firstErr = fmt.Errorf("%s: %s", letter, cleanErr(err))
			}
			continue
		}
		if _, err := devIoctl(h, fsctlLockVolume, nil, nil); err != nil {
			if firstErr == nil {
				firstErr = fmt.Errorf("Windows is still using %s (%s). Close Explorer windows and any program showing that drive, then try again", letter, cleanErr(err))
			}
			windows.CloseHandle(h)
			continue
		}
		devIoctl(h, fsctlDismountVolume, nil, nil)
		handles = append(handles, h)
	}
	return handles, firstErr
}

func closeAll(hs []windows.Handle) {
	for _, h := range hs {
		windows.CloseHandle(h)
	}
}

func clearWriteProtect(d Drive) []string {
	var notes []string
	k, err := registry.OpenKey(registry.LOCAL_MACHINE, `SYSTEM\CurrentControlSet\Control\StorageDevicePolicies`, registry.SET_VALUE)
	if err == nil {
		if err := k.DeleteValue("WriteProtect"); err == nil {
			notes = append(notes, "Removed the Windows write-protect policy.")
		}
		k.Close()
	}
	h, err := openPath(fmt.Sprintf(`\\.\PhysicalDrive%d`, d.Phys), true)
	if err == nil {
		in := setDiskAttributes{Version: 1, Attributes: 0, Mask: diskAttributeReadOnly}
		if _, err := devIoctl(h, ioctlDiskSetDiskAttributes, structBytes(unsafe.Pointer(&in), int(unsafe.Sizeof(in))), nil); err == nil {
			notes = append(notes, "Cleared the read-only flag on the disk.")
		}
		windows.CloseHandle(h)
	}
	if len(notes) == 0 {
		notes = append(notes, "No write-protect flag was set that M Repair Flash could clear.")
	}
	return notes
}

func wipeDisk(d Drive, prog func(float32)) error {
	h, err := openPath(fmt.Sprintf(`\\.\PhysicalDrive%d`, d.Phys), true)
	if err != nil {
		return fmt.Errorf("cannot open the drive for writing: %s", cleanErr(err))
	}
	defer windows.CloseHandle(h)
	const chunk = 1 << 20
	zeros := make([]byte, chunk)
	if err := writeAt(h, 0, zeros); err != nil {
		return fmt.Errorf("could not clear the partition table: %s", cleanErr(err))
	}
	if prog != nil {
		prog(0.5)
	}
	if d.Reported > 2*chunk {
		if err := writeAt(h, int64(d.Reported)-chunk, zeros); err != nil {
			// The backup GPT lives at the end; a failure here is not fatal
			// because the rebuild below writes a fresh table anyway.
			_ = err
		}
	}
	windows.FlushFileBuffers(h)
	if prog != nil {
		prog(1)
	}
	return nil
}

func runTool(name string, args ...string) (string, error) {
	cmd := exec.Command(name, args...)
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	out, err := cmd.CombinedOutput()
	return string(out), err
}

func diskpartScript(disk int, o RepairOptions) string {
	var b strings.Builder
	fmt.Fprintf(&b, "select disk %d\n", disk)
	if o.Rebuild {
		b.WriteString("clean\n")
	}
	b.WriteString("create partition primary\n")
	if o.Quick {
		fmt.Fprintf(&b, "format fs=%s quick label=\"USB DISK\"\n", strings.ToLower(o.FS))
	} else {
		fmt.Fprintf(&b, "format fs=%s label=\"USB DISK\"\n", strings.ToLower(o.FS))
	}
	b.WriteString("assign\n")
	b.WriteString("exit\n")
	return b.String()
}

func runDiskpart(script string) (string, error) {
	f, err := os.CreateTemp("", "mflash-diskpart-*.txt")
	if err != nil {
		return "", err
	}
	name := f.Name()
	defer os.Remove(name)
	if _, err := f.WriteString(script); err != nil {
		f.Close()
		return "", err
	}
	f.Close()
	return runTool("diskpart.exe", "/s", name)
}

func (winBackend) Repair(d Drive, o RepairOptions, prog func(RepairProgress)) (RepairResult, error) {
	res := RepairResult{}
	step := func(s, det string) {
		res.Steps = append(res.Steps, s)
		if prog != nil {
			prog(RepairProgress{Step: s, Detail: det, Frac: -1})
		}
	}

	// Guards: only a removable disk, never the disk Windows runs from.
	if d.Phys < 0 {
		return res, errors.New("no drive selected")
	}
	if !d.Removable {
		return res, errors.New("that is not a removable drive, so M Repair Flash will not touch it")
	}
	if d.Phys == systemDiskNumber() {
		return res, errors.New("that disk holds Windows itself, so M Repair Flash will not touch it")
	}
	if o.FS == "FAT32" && d.Reported > 32*1000*1000*1000 {
		return res, errors.New("Windows cannot create a FAT32 volume larger than 32 GB. Choose exFAT or NTFS")
	}
	if d.Reported == 0 {
		return res, errors.New("the drive reports no capacity, so there is nothing to rebuild")
	}

	if o.ClearWP {
		step("Clearing write protection", "Removing the read-only flag and any Windows policy lock")
		notes := clearWriteProtect(d)
		res.Output += strings.Join(notes, "\n") + "\n"
	}

	step("Locking the drive", "Taking the volume away from Windows so it can be rewritten")
	locks, lockErr := lockVolumes(d)
	defer func() { closeAll(locks) }()

	step("Wiping the partition table", "Zeroing the first and last megabyte of the drive")
	if err := wipeDisk(d, func(f float32) {
		if prog != nil {
			prog(RepairProgress{Step: "Wiping the partition table", Detail: "Zeroing the first and last megabyte of the drive", Frac: f})
		}
	}); err != nil {
		if lockErr != nil {
			return res, fmt.Errorf("%v. %v", err, lockErr)
		}
		return res, err
	}
	closeAll(locks)
	locks = nil

	step("Rebuilding the partition table", "Creating one partition and formatting it as "+o.FS)
	out, err := runDiskpart(diskpartScript(d.Phys, o))
	res.Output += out
	if err != nil || strings.Contains(strings.ToLower(out), "failed") {
		// One retry with an explicit free letter: a stick whose old letter was
		// stuck can refuse the plain assign.
		step("Retrying with a new drive letter", "Windows did not assign the drive a letter the first time")
		o2 := o
		out2, err2 := runDiskpart(diskpartScript(d.Phys, o2) + "assign letter=Z\n")
		res.Output += out2
		if err2 == nil && !strings.Contains(strings.ToLower(out2), "failed") {
			err = nil
		}
	}
	if err != nil {
		return res, fmt.Errorf("Windows could not finish the rebuild. The tool said: %s", firstFailure(res.Output))
	}
	if strings.Contains(strings.ToLower(res.Output), "failed") {
		return res, fmt.Errorf("Windows could not finish the rebuild. The tool said: %s", firstFailure(res.Output))
	}

	step("Checking the result", "Reading the drive back from Windows")
	time.Sleep(1200 * time.Millisecond)
	if ds, err := (winBackend{}).List(); err == nil {
		for _, nd := range ds {
			if nd.Phys == d.Phys {
				res.Final = nd
				break
			}
		}
	}

	if o.VerifyAfter {
		step("Testing the drive", "Writing a pattern over the whole drive and reading it back")
		vr, verr := winBackend{}.Verify(res.Final, VerifyOptions{Mode: o.VerifyMode}, func(p VerifyProgress) {
			if prog != nil {
				prog(RepairProgress{Step: "Testing the drive", Detail: p.Phase, Frac: p.Frac})
			}
		})
		if verr == nil {
			res.Verify = &vr
		} else {
			res.Output += "test: " + verr.Error() + "\n"
		}
	}
	return res, nil
}

func firstFailure(out string) string {
	for _, line := range strings.Split(out, "\n") {
		l := strings.ToLower(line)
		if strings.Contains(l, "error") || strings.Contains(l, "failed") || strings.Contains(l, "denied") {
			return strings.TrimSpace(line)
		}
	}
	lines := strings.Split(strings.TrimSpace(out), "\n")
	if len(lines) > 0 {
		return strings.TrimSpace(lines[len(lines)-1])
	}
	return "no detail"
}

func (winBackend) Check(d Drive, prog func(RepairProgress)) (CheckResult, error) {
	res := CheckResult{Tool: "chkdsk"}
	if len(d.Letters) == 0 {
		return res, errors.New("Windows has not given this drive a letter, so there is no filesystem to check. Rebuild it instead")
	}
	if prog != nil {
		prog(RepairProgress{Step: "Checking the filesystem", Detail: "Running the Windows filesystem check on " + d.Letter(), Frac: -1})
	}
	out, err := runTool("chkdsk.exe", d.Letter(), "/f")
	res.Output = out
	lower := strings.ToLower(out)
	if err != nil && !strings.Contains(lower, "windows has scanned") && !strings.Contains(lower, "found") {
		res.Err = firstFailure(out)
		return res, nil
	}
	res.OK = !strings.Contains(lower, "errors") && !strings.Contains(lower, "corrupt")
	res.Fixed = strings.Contains(lower, "windows has made corrections") || strings.Contains(lower, "was repaired")
	if ds, lerr := (winBackend{}).List(); lerr == nil {
		for _, nd := range ds {
			if nd.Phys == d.Phys {
				res.Final = nd
				break
			}
		}
	}
	return res, nil
}

type winDevice struct {
	h windows.Handle
}

func (d winDevice) ReadAt(p []byte, off int64) (int, error) {
	if err := seekTo(d.h, off); err != nil {
		return 0, err
	}
	var got uint32
	if err := windows.ReadFile(d.h, p, &got, nil); err != nil {
		return int(got), err
	}
	return int(got), nil
}

func (d winDevice) WriteAt(p []byte, off int64) (int, error) {
	if err := seekTo(d.h, off); err != nil {
		return 0, err
	}
	var done uint32
	if err := windows.WriteFile(d.h, p, &done, nil); err != nil {
		return int(done), err
	}
	return int(done), nil
}

func (d winDevice) Flush() error { return windows.FlushFileBuffers(d.h) }
func (d winDevice) Close() error { return windows.CloseHandle(d.h) }

func (winBackend) Verify(d Drive, o VerifyOptions, prog func(VerifyProgress)) (VerifyResult, error) {
	if d.Phys < 0 {
		return VerifyResult{}, errors.New("no drive selected")
	}
	if !d.Removable {
		return VerifyResult{}, errors.New("that is not a removable drive, so M Repair Flash will not write to it")
	}
	if d.Phys == systemDiskNumber() {
		return VerifyResult{}, errors.New("that disk holds Windows itself, so M Repair Flash will not write to it")
	}
	if d.Reported == 0 {
		return VerifyResult{}, errors.New("the drive reports no capacity, so there is nothing to test")
	}
	h, err := openPath(fmt.Sprintf(`\\.\PhysicalDrive%d`, d.Phys), true)
	if err != nil {
		return VerifyResult{}, fmt.Errorf("Windows will not open the drive for writing: %s. If the drive is write-protected, clear that on the Repair tab first", cleanErr(err))
	}
	if _, err := devIoctl(h, ioctlDiskIsWritable, nil, nil); err != nil {
		windows.CloseHandle(h)
		return VerifyResult{}, errors.New("the drive is write-protected, so nothing can be written to it. Clear the flag on the Repair tab first")
	}
	locks, _ := lockVolumes(d)
	defer closeAll(locks)
	dev := winDevice{h: h}
	res := runVerify(dev, d.Reported, o.Mode, prog)
	dev.Close()
	return res, nil
}
