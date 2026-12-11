package main

import (
	"os"
	"path/filepath"
	"sort"
	"strings"
)

// RenameOp is one file that moved from one name to another, kept so the last
// rename can be undone.
type RenameOp struct {
	From string
	To   string
}

type SkipNote struct {
	Name   string
	Reason string
}

type RenameResult struct {
	Done    int
	Skipped []SkipNote
	Ops     []RenameOp
	Dir     string
}

// runRename moves every file to the name the plan gives it. A file whose new
// name is already taken is left alone and reported, never overwritten, and no
// file is ever touched twice.
func runRename(files []FileItem, items []PlanItem, prog func(done, total int), stop func() bool) (*RenameResult, bool) {
	res := &RenameResult{}
	seen := map[string]bool{}
	total := 0
	for _, it := range items {
		if it.Skip == "" {
			total++
		}
	}
	done := 0
	for i, it := range items {
		if stop != nil && stop() {
			return res, true
		}
		if it.Skip != "" {
			res.Skipped = append(res.Skipped, SkipNote{Name: it.From, Reason: it.Skip})
			continue
		}
		src := files[i].Path
		if res.Dir == "" {
			res.Dir = filepath.Dir(src)
		}
		key := strings.ToLower(it.To)
		if seen[key] {
			res.Skipped = append(res.Skipped, SkipNote{Name: it.From, Reason: "another file already takes that name"})
			continue
		}
		seen[key] = true
		if strings.EqualFold(src, it.To) {
			// Same file name in a different case: allowed, Windows keeps it.
			if src == it.To {
				continue
			}
		} else if _, err := os.Stat(it.To); err == nil {
			res.Skipped = append(res.Skipped, SkipNote{Name: it.From, Reason: "the name is taken"})
			continue
		}
		if err := os.Rename(src, it.To); err != nil {
			res.Skipped = append(res.Skipped, SkipNote{Name: it.From, Reason: "Windows would not rename it"})
			logf("rename %q -> %q failed: %v", src, it.To, err)
			continue
		}
		res.Ops = append(res.Ops, RenameOp{From: src, To: it.To})
		res.Done++
		done++
		if prog != nil {
			prog(done, total)
		}
	}
	return res, false
}

// runUndo puts the names from the last rename back, newest first.
func runUndo(ops []RenameOp) (int, []SkipNote) {
	n := 0
	var skipped []SkipNote
	for i := len(ops) - 1; i >= 0; i-- {
		op := ops[i]
		if _, err := os.Stat(op.To); err != nil {
			skipped = append(skipped, SkipNote{Name: filepath.Base(op.To), Reason: "it is no longer there"})
			continue
		}
		if _, err := os.Stat(op.From); err == nil && !strings.EqualFold(op.From, op.To) {
			skipped = append(skipped, SkipNote{Name: filepath.Base(op.To), Reason: "the old name is taken again"})
			continue
		}
		if err := os.Rename(op.To, op.From); err != nil {
			skipped = append(skipped, SkipNote{Name: filepath.Base(op.To), Reason: "Windows would not put it back"})
			continue
		}
		n++
	}
	return n, skipped
}

// firstReason turns the skip list into one short line for the user.
func firstReason(sk []SkipNote) string {
	if len(sk) == 0 {
		return ""
	}
	seen := map[string]bool{}
	var order []string
	for _, s := range sk {
		if !seen[s.Reason] {
			seen[s.Reason] = true
			order = append(order, s.Reason)
		}
	}
	sort.SliceStable(order, func(i, j int) bool { return false })
	return strings.Join(order, ", ")
}
