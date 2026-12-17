package domain

import (
	"strings"
	"testing"
)

func TestZoneInputClean(t *testing.T) {
	t.Run("valid, di-trim, kode huruf besar", func(t *testing.T) {
		got, err := ZoneInput{Code: " a1 ", Name: " Makanan Kering ", Area: GridArea{0, 0, 6, 5}}.Clean()
		if err != nil || got.Code != "A1" || got.Name != "Makanan Kering" {
			t.Fatalf("dapat %+v, %v", got, err)
		}
	})
	t.Run("area tepat sampai sel 199 valid", func(t *testing.T) {
		if _, err := (ZoneInput{Code: "Z", Name: "Z", Area: GridArea{190, 0, 10, 200}}).Clean(); err != nil {
			t.Fatal(err)
		}
	})

	invalid := []struct {
		name  string
		in    ZoneInput
		field string
	}{
		{"kode kosong", ZoneInput{Name: "x", Area: GridArea{0, 0, 1, 1}}, "code"},
		{"kode > 5", ZoneInput{Code: "ABCDEF", Name: "x", Area: GridArea{0, 0, 1, 1}}, "code"},
		{"kode bersimbol", ZoneInput{Code: "A-1", Name: "x", Area: GridArea{0, 0, 1, 1}}, "code"},
		{"nama kosong", ZoneInput{Code: "A", Area: GridArea{0, 0, 1, 1}}, "name"},
		{"nama > 100", ZoneInput{Code: "A", Name: strings.Repeat("a", 101), Area: GridArea{0, 0, 1, 1}}, "name"},
		{"grid_x negatif", ZoneInput{Code: "A", Name: "x", Area: GridArea{-1, 0, 1, 1}}, "grid_x"},
		{"grid_y > 199", ZoneInput{Code: "A", Name: "x", Area: GridArea{0, 200, 1, 1}}, "grid_y"},
		{"lebar 0", ZoneInput{Code: "A", Name: "x", Area: GridArea{0, 0, 0, 1}}, "grid_w"},
		{"tinggi melewati 199", ZoneInput{Code: "A", Name: "x", Area: GridArea{0, 195, 1, 6}}, "grid_h"},
	}
	for _, tt := range invalid {
		t.Run(tt.name, func(t *testing.T) {
			_, err := tt.in.Clean()
			wantFieldErr(t, err, tt.field)
		})
	}
}

func TestGridArea(t *testing.T) {
	a := GridArea{X: 2, Y: 1, W: 3, H: 2}
	if !a.Contains(2, 1) || !a.Contains(4, 2) || a.Contains(5, 1) || a.Contains(2, 3) {
		t.Fatal("Contains salah")
	}
	zoneA := GridArea{0, 0, 6, 5}
	if !zoneA.Overlaps(GridArea{5, 4, 2, 2}) {
		t.Fatal("seharusnya bertumpuk")
	}
	if zoneA.Overlaps(GridArea{6, 0, 4, 5}) || zoneA.Overlaps(GridArea{0, 5, 6, 1}) {
		t.Fatal("bersebelahan bukan bertumpuk")
	}
}
