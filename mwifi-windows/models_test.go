package main

import "testing"

func TestModelOf(t *testing.T) {
	loadModels()
	cases := map[string]string{
		"SM-S911B":       "Samsung Galaxy S23",
		"Galaxy-A52":     "Samsung Galaxy A52",
		"Redmi-Note-10":  "Xiaomi Redmi Note 10",
		"Pixel-7":        "Google Pixel 7",
		"Johns-iPhone":   "Apple iPhone",
		"RMX3085":        "realme 8",
		"XT1570":         "Motorola Moto X Style",
		"CPH2451":        "OnePlus 11",
		"DESKTOP-ABC123": "",
		"":               "",
	}
	for in, want := range cases {
		if got := modelOf(in); got != want {
			t.Errorf("modelOf(%q) = %q, want %q", in, got, want)
		}
	}
	if len(mCodes) != 7061 {
		t.Errorf("codes %d, want 7061", len(mCodes))
	}
}
