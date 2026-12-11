package main

import (
	"os"
	"path/filepath"
	"strconv"
	"testing"
)

func mkdir(t *testing.T, names ...string) string {
	t.Helper()
	dir := t.TempDir()
	for _, n := range names {
		if err := os.WriteFile(filepath.Join(dir, n), []byte("x"), 0644); err != nil {
			t.Fatal(err)
		}
	}
	return dir
}

func itemsIn(dir string) []FileItem {
	ents, _ := os.ReadDir(dir)
	var out []FileItem
	for _, e := range ents {
		if !e.IsDir() {
			out = append(out, makeFileItem(filepath.Join(dir, e.Name())))
		}
	}
	sortFiles(out)
	return out
}

func TestNaturalSort(t *testing.T) {
	in := []FileItem{{Name: "p10.jpg"}, {Name: "p2.jpg"}, {Name: "p001.jpg"}, {Name: "IMG_0001.JPG"}, {Name: "a.jpg"}}
	sortFiles(in)
	var got []string
	for _, f := range in {
		got = append(got, f.Name)
	}
	want := []string{"a.jpg", "IMG_0001.JPG", "p001.jpg", "p2.jpg", "p10.jpg"}
	for i := range want {
		if got[i] != want[i] {
			t.Fatalf("sort = %v, want %v", got, want)
		}
	}
}

func TestNameFor(t *testing.T) {
	cases := []struct {
		s    Settings
		num  int
		ext  string
		want string
	}{
		{Settings{Base: "Holiday", Sep: " ", From: 1, To: 12, Pad: true}, 3, ".jpg", "Holiday 03.jpg"},
		{Settings{Base: "Holiday", Sep: "-", From: 1, To: 140, Pad: true}, 7, ".png", "Holiday-007.png"},
		{Settings{Base: "Holiday", Sep: "_", From: 1, To: 5, Pad: true}, 5, ".txt", "Holiday_5.txt"},
		{Settings{Base: "Song", Sep: "", From: 90, To: 100, Pad: true}, 100, ".mp3", "Song100.mp3"},
		{Settings{Base: "Song", Sep: " ", From: 1, To: 12, Pad: false}, 4, ".mp3", "Song 4.mp3"},
		{Settings{Base: "No ext", Sep: " ", From: 1, To: 1, Pad: true}, 1, "", "No ext 1"},
	}
	for _, c := range cases {
		if got := c.s.nameFor(c.num, c.ext); got != c.want {
			t.Errorf("nameFor(%d, %q) with %+v = %q, want %q", c.num, c.ext, c.s, got, c.want)
		}
	}
}

func TestPlanPastLastNumber(t *testing.T) {
	dir := mkdir(t, "a.txt", "b.txt", "c.txt")
	items := plan(itemsIn(dir), Settings{Base: "X", Sep: " ", From: 1, To: 2, Pad: true})
	if len(items) != 3 {
		t.Fatalf("got %d items", len(items))
	}
	if items[0].New != "X 1.txt" || items[1].New != "X 2.txt" {
		t.Fatalf("first two = %q %q", items[0].New, items[1].New)
	}
	if items[2].Skip != "past the last number" {
		t.Fatalf("third skip = %q", items[2].Skip)
	}
}

func TestPlanBadNumber(t *testing.T) {
	dir := mkdir(t, "a.txt")
	items := plan(itemsIn(dir), Settings{Base: "X", Sep: " ", From: 5, To: 1, Bad: "the last number is smaller than the first"})
	if items[0].Skip == "" {
		t.Fatal("expected the file to be left alone")
	}
}

func TestRenameAndUndo(t *testing.T) {
	dir := mkdir(t, "b.txt", "a.txt")
	files := itemsIn(dir)
	items := plan(files, Settings{Base: "Holiday", Sep: " ", From: 1, To: 2, Pad: true})
	res, stopped := runRename(files, items, nil, nil)
	if stopped || res.Done != 2 || len(res.Skipped) != 0 {
		t.Fatalf("rename: done=%d skipped=%v stopped=%v", res.Done, res.Skipped, stopped)
	}
	for _, n := range []string{"Holiday 1.txt", "Holiday 2.txt"} {
		if _, err := os.Stat(filepath.Join(dir, n)); err != nil {
			t.Fatalf("%s missing: %v", n, err)
		}
	}
	n, skipped := runUndo(res.Ops)
	if n != 2 || len(skipped) != 0 {
		t.Fatalf("undo: %d %v", n, skipped)
	}
	for _, n := range []string{"a.txt", "b.txt"} {
		if _, err := os.Stat(filepath.Join(dir, n)); err != nil {
			t.Fatalf("%s missing after undo: %v", n, err)
		}
	}
}

func TestRenameNeverOverwrites(t *testing.T) {
	dir := mkdir(t, "a.txt", "b.txt", "Holiday 2.txt")
	files := itemsIn(dir)
	// a.txt and b.txt get 1 and 2; "Holiday 2.txt" is sorted first, so build the
	// plan by hand for the two files that must clash with the existing name.
	var two []FileItem
	for _, f := range files {
		if f.Name != "Holiday 2.txt" {
			two = append(two, f)
		}
	}
	items := plan(two, Settings{Base: "Holiday", Sep: " ", From: 1, To: 2, Pad: true})
	res, _ := runRename(two, items, nil, nil)
	if res.Done != 1 {
		t.Fatalf("done = %d, want 1", res.Done)
	}
	if len(res.Skipped) != 1 || res.Skipped[0].Reason != "the name is taken" {
		t.Fatalf("skipped = %+v", res.Skipped)
	}
	// The file that was already there is untouched, with its content.
	b, err := os.ReadFile(filepath.Join(dir, "Holiday 2.txt"))
	if err != nil || string(b) != "x" {
		t.Fatalf("existing file was damaged: %v", err)
	}
}

func TestRenameDuplicateTargets(t *testing.T) {
	dir := mkdir(t, "a.txt", "b.txt")
	files := itemsIn(dir)
	items := plan(files, Settings{Base: "X", Sep: "", From: 1, To: 1, Pad: false})
	// Force both to the same target by hand.
	items[0].To = filepath.Join(dir, "same.txt")
	items[1].To = filepath.Join(dir, "same.txt")
	res, _ := runRename(files, items, nil, nil)
	if res.Done != 1 || len(res.Skipped) != 1 {
		t.Fatalf("done=%d skipped=%+v", res.Done, res.Skipped)
	}
}

func TestCaseOnlyRename(t *testing.T) {
	dir := mkdir(t, "photo.JPG")
	files := itemsIn(dir)
	items := plan(files, Settings{Base: "photo", Sep: "", From: 1, To: 1, Pad: false})
	items[0].New = "photo.jpg"
	items[0].To = filepath.Join(dir, "photo.jpg")
	res, _ := runRename(files, items, nil, nil)
	if res.Done != 1 {
		t.Fatalf("case-only rename: done=%d skipped=%+v", res.Done, res.Skipped)
	}
}

func TestNameForNumbersOnly(t *testing.T) {
	cases := []struct {
		s    Settings
		num  int
		ext  string
		want string
	}{
		{Settings{Mode: modeNumbers, From: 1, To: 22, Pad: true}, 3, ".jpg", "03.jpg"},
		{Settings{Mode: modeNumbers, From: 1, To: 140, Pad: true}, 100, ".png", "100.png"},
		{Settings{Mode: modeNumbers, From: 1, To: 9, Pad: false}, 7, ".mp3", "7.mp3"},
		{Settings{Mode: modeNumbers, From: 5, To: 5, Pad: true}, 5, "", "5"},
	}
	for _, c := range cases {
		if got := c.s.nameFor(c.num, c.ext); got != c.want {
			t.Errorf("numbers-only nameFor(%d, %q) = %q, want %q", c.num, c.ext, got, c.want)
		}
	}
}

func TestPlanNumbersModeNeedsNoName(t *testing.T) {
	dir := mkdir(t, "a.jpg", "b.jpg", "c.jpg")
	items := plan(itemsIn(dir), Settings{Mode: modeNumbers, From: 1, To: 3, Pad: true})
	for i, it := range items {
		if it.Skip != "" {
			t.Fatalf("item %d skipped: %q", i, it.Skip)
		}
		want := []string{"1.jpg", "2.jpg", "3.jpg"}[i]
		if it.New != want {
			t.Fatalf("item %d = %q, want %q", i, it.New, want)
		}
	}
}

func TestPlanTextModeStillNeedsAName(t *testing.T) {
	dir := mkdir(t, "a.jpg")
	items := plan(itemsIn(dir), Settings{Mode: modeText, From: 1, To: 1, Pad: true})
	if items[0].Skip != "no name" {
		t.Fatalf("skip = %q, want no name", items[0].Skip)
	}
}

func TestTextModeNumberingFollowsTheFileCount(t *testing.T) {
	dir := mkdir(t, "a.jpg", "b.jpg", "c.jpg", "d.jpg")
	files := itemsIn(dir)
	s := Settings{Mode: modeText, Base: "Holiday", Sep: " ", From: 1, To: len(files), Pad: true}
	items := plan(files, s)
	want := []string{"Holiday 1.jpg", "Holiday 2.jpg", "Holiday 3.jpg", "Holiday 4.jpg"}
	for i := range want {
		if items[i].New != want[i] {
			t.Fatalf("item %d = %q, want %q", i, items[i].New, want[i])
		}
	}
	// And it actually renames and comes back.
	res, stopped := runRename(files, items, nil, nil)
	if stopped || res.Done != 4 {
		t.Fatalf("rename done=%d stopped=%v", res.Done, stopped)
	}
	if n, _ := runUndo(res.Ops); n != 4 {
		t.Fatalf("undo put back %d", n)
	}
}

func TestTextModePadsToTheFileCount(t *testing.T) {
	var names []string
	for i := 0; i < 22; i++ {
		names = append(names, "f"+strconv.Itoa(i)+".jpg")
	}
	dir := mkdir(t, names...)
	files := itemsIn(dir)
	s := Settings{Mode: modeText, Base: "Holiday", Sep: " ", From: 1, To: len(files), Pad: true}
	items := plan(files, s)
	if items[0].New != "Holiday 01.jpg" || items[21].New != "Holiday 22.jpg" {
		t.Fatalf("first %q last %q", items[0].New, items[21].New)
	}
}
