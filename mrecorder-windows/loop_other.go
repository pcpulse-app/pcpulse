//go:build !windows

package main

import "errors"

type Loopback struct{}

func startLoopback() ([]string, *Loopback, error) {
	return nil, nil, errors.New("PC sound capture needs Windows")
}
func (lb *Loopback) Close() {}
func (lb *Loopback) Wait()  {}
