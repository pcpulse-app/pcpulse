//go:build !windows

package main

import "errors"

type Capture struct{}

func startCapture(name string, loopback bool, devID string, monitor bool) ([]string, *Capture, error) {
	return nil, nil, errors.New("sound capture needs Windows")
}
func (lb *Capture) Close()             {}
func (lb *Capture) Wait()              {}
func (lb *Capture) Stats() string      { return "" }
func (lb *Capture) Peak() float64      { return 0 }
func (lb *Capture) TakePeak() float64  { return 0 }
func (lb *Capture) DeviceName() string { return "" }
func (lb *Capture) Alive() bool        { return false }
