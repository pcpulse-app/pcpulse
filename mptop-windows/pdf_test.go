package main

import (
	"os"
	"path/filepath"
	"testing"
)

func picsFrom(t *testing.T, dir string) []ImgFile {
	ents, err := os.ReadDir(dir)
	if err != nil {
		t.Skip("no test pictures")
	}
	var fs []ImgFile
	for _, e := range ents {
		if !e.IsDir() && isImagePath(e.Name()) {
			f := makeImgFile(filepath.Join(dir, e.Name()))
			if f.Err != "" {
				t.Fatalf("%s: %s", f.Name, f.Err)
			}
			fs = append(fs, f)
		}
	}
	sortFiles(fs)
	return fs
}

func TestBuildPDFEveryFormat(t *testing.T) {
	fs := picsFrom(t, "/tmp/pics")
	if len(fs) < 10 {
		t.Skip("no test pictures")
	}
	for _, a4 := range []bool{true, false} {
		out := "/tmp/test-a4.pdf"
		if !a4 {
			out = "/tmp/test-img.pdf"
		}
		res, err := buildPDF(out, fs, a4, nil, nil)
		if err != nil {
			t.Fatal(err)
		}
		if res.Pages != len(fs) {
			t.Fatalf("pages %d want %d", res.Pages, len(fs))
		}
		if len(res.Skip) != 0 {
			t.Fatalf("skipped: %v", res.Skip)
		}
	}
}

func TestBuildPDFGIF(t *testing.T) {
	fs := picsFrom(t, "/tmp/gifs")
	if len(fs) == 0 {
		t.Skip("no gifs")
	}
	res, err := buildPDF("/tmp/test-gif.pdf", fs, true, nil, nil)
	if err != nil {
		t.Fatal(err)
	}
	if res.Pages != len(fs) {
		t.Fatalf("pages %d want %d", res.Pages, len(fs))
	}
}

func TestBuildPDFMany(t *testing.T) {
	fs := picsFrom(t, "/tmp/many")
	if len(fs) < 140 {
		t.Skip("no many pictures")
	}
	res, err := buildPDF("/tmp/test-140.pdf", fs, true, nil, nil)
	if err != nil {
		t.Fatal(err)
	}
	if res.Pages != len(fs) {
		t.Fatalf("pages %d want %d", res.Pages, len(fs))
	}
	if fs[0].Name != "img1.jpg" || fs[len(fs)-1].Name != "img140.jpg" {
		t.Fatalf("order %s .. %s", fs[0].Name, fs[len(fs)-1].Name)
	}
}

func TestCancel(t *testing.T) {
	fs := picsFrom(t, "/tmp/many")
	if len(fs) < 10 {
		t.Skip("no pictures")
	}
	stop := false
	_, err := buildPDF("/tmp/test-cancel.pdf", fs, true, func(done, total int) {
		if done > 2 {
			stop = true
		}
	}, func() bool { return stop })
	if err == nil {
		t.Fatal("expected cancel")
	}
	if _, statErr := os.Stat("/tmp/test-cancel.pdf"); statErr == nil {
		t.Fatal("a cancelled build must not leave a PDF behind")
	}
}
