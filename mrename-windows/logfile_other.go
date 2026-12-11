//go:build !windows

package main

import (
	"fmt"
	"os"
)

// logf prints to stderr on the preview build, so a click that does nothing can
// be seen in the run log.
func logf(format string, args ...any) {
	fmt.Fprintf(os.Stderr, format+"\n", args...)
}
