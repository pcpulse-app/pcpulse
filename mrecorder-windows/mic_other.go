//go:build !windows

package main

// CaptureDevice is one microphone Windows offers; there are none off Windows.
type CaptureDevice struct {
	ID   string
	Name string
}

func listCaptureDevices() ([]CaptureDevice, error) { return nil, nil }

func audioErrText(what string, err error) string {
	if err == nil {
		return what
	}
	return what + ": " + err.Error()
}
