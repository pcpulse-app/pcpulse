package main

import "strconv"

func strconvF(f float64, prec int) string {
	return strconv.FormatFloat(f, 'f', prec, 64)
}
