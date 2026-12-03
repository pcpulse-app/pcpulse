package main

import (
	_ "embed"
	"encoding/binary"
	"regexp"
	"sort"
	"strings"
)

//go:embed models.dat
var modelsDat []byte

var mCodes []string
var mNames []string

func loadModels() {
	n := int(binary.BigEndian.Uint32(modelsDat[0:]))
	p := 4
	lens := make([]int, n)
	total := 0
	for i := 0; i < n; i++ {
		lens[i] = int(binary.BigEndian.Uint32(modelsDat[p:]))
		p += 4
		total += lens[i]
	}
	mCodes = make([]string, n)
	off := 0
	for i := 0; i < n; i++ {
		mCodes[i] = string(modelsDat[p+off : p+off+lens[i]])
		off += lens[i]
	}
	p += total
	offs := make([]int, n)
	for i := 0; i < n; i++ {
		offs[i] = int(binary.BigEndian.Uint32(modelsDat[p:]))
		p += 4
	}
	blob := modelsDat[p:]
	mNames = make([]string, n)
	for i := 0; i < n; i++ {
		s := offs[i]
		e := s
		for e < len(blob) && blob[e] != 0 {
			e++
		}
		mNames[i] = string(blob[s:e])
	}
}

func codeModel(code string) string {
	i := sort.SearchStrings(mCodes, code)
	if i < len(mCodes) && mCodes[i] == code {
		return mNames[i]
	}
	return ""
}

var wsRun = regexp.MustCompile(`\s+`)

func tailOf(host, key string) string {
	i := strings.Index(strings.ToLower(host), strings.ToLower(key))
	if i < 0 {
		return ""
	}
	rest := host[i+len(key):]
	rest = strings.NewReplacer("-", " ", "_", " ").Replace(rest)
	return strings.TrimSpace(wsRun.ReplaceAllString(rest, " "))
}

func modelOf(host string) string {
	if host == "" {
		return ""
	}
	up := strings.ToUpper(host)
	up = strings.NewReplacer("_", "-", ".", "-", " ", "-").Replace(up)
	parts := strings.FieldsFunc(up, func(r rune) bool { return r == '-' })
	for start := 0; start < len(parts); start++ {
		sb := ""
		for end := start; end < len(parts) && end < start+4; end++ {
			if sb != "" {
				sb += "-"
			}
			sb += parts[end]
			if m := codeModel(sb); m != "" {
				return m
			}
		}
	}
	return patternModel(host)
}

func patternModel(host string) string {
	h := strings.ToLower(host)
	with := func(name, key string) string {
		t := tailOf(host, key)
		if t == "" {
			return name
		}
		return name + " " + t
	}
	switch {
	case strings.Contains(h, "iphone"):
		return with("Apple iPhone", "iphone")
	case strings.Contains(h, "ipad"):
		return with("Apple iPad", "ipad")
	case strings.Contains(h, "macbook"):
		return "Apple MacBook"
	case strings.Contains(h, "imac"):
		return "Apple iMac"
	case strings.Contains(h, "galaxy"):
		return with("Samsung Galaxy", "galaxy")
	case strings.Contains(h, "redmi"):
		return with("Xiaomi Redmi", "redmi")
	case strings.Contains(h, "poco"):
		return with("Xiaomi POCO", "poco")
	case strings.Contains(h, "pixel"):
		return with("Google Pixel", "pixel")
	case strings.Contains(h, "oneplus"):
		return with("OnePlus", "oneplus")
	case strings.Contains(h, "huawei"):
		return with("Huawei", "huawei")
	case strings.Contains(h, "honor"):
		return with("Honor", "honor")
	case strings.Contains(h, "infinix"):
		return with("Infinix", "infinix")
	case strings.Contains(h, "tecno"):
		return with("TECNO", "tecno")
	case strings.Contains(h, "moto"):
		return with("Motorola", "moto")
	case strings.Contains(h, "nokia"):
		return with("Nokia", "nokia")
	case strings.Contains(h, "oppo"):
		return with("OPPO", "oppo")
	case strings.Contains(h, "vivo"):
		return with("vivo", "vivo")
	case strings.Contains(h, "realme"):
		return with("realme", "realme")
	}
	return ""
}
