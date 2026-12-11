package main

import (
	"path/filepath"
	"strings"
	"testing"
)

func TestNaturalOrder(t *testing.T) {
	in := []string{
		"p10.png", "p2.jpg", "p100.bmp", "p1.jpg", "p001.png", "p20.gif",
		"p101.tif", "p11.webp", "IMG_0001.JPG", "IMG_0002.JPG", "pic 1000.jpg", "shot one.png",
	}
	var fs []ImgFile
	for _, n := range in {
		fs = append(fs, ImgFile{Name: n, Path: "/x/" + n})
	}
	sortFiles(fs)
	want := []string{
		"IMG_0001.JPG", "IMG_0002.JPG", "p1.jpg", "p001.png", "p2.jpg", "p10.png",
		"p11.webp", "p20.gif", "p100.bmp", "p101.tif", "pic 1000.jpg", "shot one.png",
	}
	for i := range want {
		if fs[i].Name != want[i] {
			var got []string
			for _, f := range fs {
				got = append(got, f.Name)
			}
			t.Fatalf("order wrong at %d: got %v", i, got)
		}
	}
}

func TestNumberPadding(t *testing.T) {
	cases := [][2]string{
		{"1.jpg", "01.jpg"}, {"01.jpg", "001.jpg"}, {"001.jpg", "0001.jpg"},
		{"9.jpg", "10.jpg"}, {"99.jpg", "100.jpg"}, {"2.jpg", "10.jpg"},
		{"page 9.png", "page 10.png"}, {"IMG_0099.JPG", "IMG_0100.JPG"},
		{"1.jpg", "2.jpg"}, {"0001.jpg", "0002.jpg"},
	}
	for _, c := range cases {
		if !naturalLess(c[0], c[1]) {
			t.Errorf("%q should sort before %q", c[0], c[1])
		}
		if naturalLess(c[1], c[0]) {
			t.Errorf("%q should not sort before %q", c[1], c[0])
		}
	}
}

func TestAllPaddingsShareOneNumber(t *testing.T) {
	// 1, 01, 001 and 0001 must all land together, in front of 2.
	names := []string{"0001.jpg", "001.jpg", "01.jpg", "1.jpg", "2.jpg", "10.jpg"}
	var fs []ImgFile
	for _, n := range names {
		fs = append(fs, ImgFile{Name: n})
	}
	sortFiles(fs)
	if fs[len(fs)-1].Name != "10.jpg" {
		t.Fatalf("10 should be last, got %v", fs)
	}
	if fs[len(fs)-2].Name != "2.jpg" {
		t.Fatalf("2 should be second to last, got %v", fs)
	}
}

func TestParseMultiFiles(t *testing.T) {
	enc := func(s string) []uint16 {
		var out []uint16
		for _, r := range s {
			out = append(out, uint16(r))
		}
		return append(out, 0)
	}
	// One file only.
	var buf []uint16
	buf = append(buf, enc("C:\\pics\\one.jpg")...)
	buf = append(buf, 0)
	got := parseMultiFiles(buf)
	if len(got) != 1 || got[0] != "C:\\pics\\one.jpg" {
		t.Fatalf("single: %v", got)
	}
	// Folder, then names.
	buf = nil
	buf = append(buf, enc("C:\\pics")...)
	buf = append(buf, enc("a.jpg")...)
	buf = append(buf, enc("b.png")...)
	buf = append(buf, 0)
	got = parseMultiFiles(buf)
	if len(got) != 2 {
		t.Fatalf("multi: %v", got)
	}
	if filepath.Base(got[0]) != "a.jpg" || filepath.Base(got[1]) != "b.png" {
		t.Fatalf("multi names: %v", got)
	}
	if !strings.Contains(got[0], "pics") {
		t.Fatalf("multi dir: %v", got)
	}
}
