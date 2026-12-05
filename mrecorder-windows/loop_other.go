//go:build !windows

package main

import "errors"

type Capture struct{}

func startCapture(name string, loopback bool) ([]string, *Capture, error) {
	return nil, nil, errors.New("sound capture needs Windows")
}
func (lb *Capture) Close()        {}
func (lb *Capture) Wait()         {}
func (lb *Capture) Stats() string { return "" }
