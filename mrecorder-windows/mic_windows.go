//go:build windows

package main

import (
	"runtime"
	"syscall"
	"unsafe"

	"github.com/go-ole/go-ole"
	"github.com/moutend/go-wca/pkg/wca"
)

// CaptureDevice is one microphone Windows offers.
type CaptureDevice struct {
	ID   string
	Name string
}

// friendlyName is the name Windows shows for the endpoint.
func friendlyName(mmd *wca.IMMDevice) string {
	var ps *wca.IPropertyStore
	if err := mmd.OpenPropertyStore(wca.STGM_READ, &ps); err != nil {
		return ""
	}
	defer ps.Release()
	var pv wca.PROPVARIANT
	if err := ps.GetValue(&wca.PKEY_Device_FriendlyName, &pv); err != nil {
		return ""
	}
	return pv.String()
}

// listCaptureDevices lists the active recording endpoints (every microphone Windows knows about).
func listCaptureDevices() ([]CaptureDevice, error) {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	_ = ole.CoInitializeEx(0, ole.COINIT_APARTMENTTHREADED)
	defer ole.CoUninitialize()
	var mmde *wca.IMMDeviceEnumerator
	if err := wca.CoCreateInstance(wca.CLSID_MMDeviceEnumerator, 0, wca.CLSCTX_ALL, wca.IID_IMMDeviceEnumerator, &mmde); err != nil {
		return nil, err
	}
	defer mmde.Release()
	var col *wca.IMMDeviceCollection
	if err := mmde.EnumAudioEndpoints(uint32(wca.ECapture), wca.DEVICE_STATE_ACTIVE, &col); err != nil {
		return nil, err
	}
	defer col.Release()
	var n uint32
	if err := col.GetCount(&n); err != nil {
		return nil, err
	}
	var out []CaptureDevice
	for i := uint32(0); i < n; i++ {
		var mmd *wca.IMMDevice
		if err := col.Item(i, &mmd); err != nil || mmd == nil {
			continue
		}
		var id string
		if err := mmd.GetId(&id); err == nil && id != "" {
			out = append(out, CaptureDevice{ID: id, Name: friendlyName(mmd)})
		}
		mmd.Release()
	}
	return out, nil
}

// getDeviceByID is IMMDeviceEnumerator::GetDevice, which the wca package leaves unimplemented.
func getDeviceByID(mmde *wca.IMMDeviceEnumerator, id string) (*wca.IMMDevice, error) {
	sid, err := syscall.UTF16PtrFromString(id)
	if err != nil {
		return nil, err
	}
	var mmd *wca.IMMDevice
	hr, _, _ := syscall.Syscall(
		mmde.VTable().GetDevice,
		3,
		uintptr(unsafe.Pointer(mmde)),
		uintptr(unsafe.Pointer(sid)),
		uintptr(unsafe.Pointer(&mmd)))
	if hr != 0 {
		return nil, ole.NewError(hr)
	}
	return mmd, nil
}

// audioErrText turns the usual Windows audio failures into something the user can act on.
func audioErrText(what string, err error) string {
	if err == nil {
		return what
	}
	if oe, ok := err.(*ole.OleError); ok {
		switch uint32(oe.Code()) {
		case 0x80070005:
			return what + ": Windows is blocking microphone access. Settings > Privacy & security > Microphone: turn on microphone access and let desktop apps use it."
		case 0x8889000A:
			return what + ": the device is busy in exclusive mode. Sound settings > the device > Advanced: untick the exclusive mode boxes."
		case 0x88890004:
			return what + ": the device was removed or changed."
		case 0x80004005:
			return what + ": the device refused to start."
		}
	}
	return what + ": " + err.Error()
}
