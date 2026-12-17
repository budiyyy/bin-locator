package domain

import "testing"

func TestRackInputClean(t *testing.T) {
	t.Run("kode huruf besar, nol di depan dipertahankan", func(t *testing.T) {
		got, err := RackInput{ZoneID: 1, Code: " 03a ", X: 2, Y: 1}.Clean()
		if err != nil || got.Code != "03A" {
			t.Fatalf("dapat %+v, %v", got, err)
		}
	})

	invalid := []struct {
		name  string
		in    RackInput
		field string
	}{
		{"zona kosong", RackInput{Code: "01"}, "zone_id"},
		{"kode kosong", RackInput{ZoneID: 1}, "code"},
		{"kode > 10", RackInput{ZoneID: 1, Code: "ABCDEFGHIJK"}, "code"},
		{"kode bersimbol", RackInput{ZoneID: 1, Code: "0-3"}, "code"},
		{"grid_x > 199", RackInput{ZoneID: 1, Code: "01", X: 200}, "grid_x"},
		{"grid_y negatif", RackInput{ZoneID: 1, Code: "01", Y: -1}, "grid_y"},
	}
	for _, tt := range invalid {
		t.Run(tt.name, func(t *testing.T) {
			_, err := tt.in.Clean()
			wantFieldErr(t, err, tt.field)
		})
	}
}

func TestRackLabel(t *testing.T) {
	if got := (Rack{Zone: ZoneRef{Code: "A"}, Code: "04"}).Label(); got != "A-04" {
		t.Fatalf("dapat %q", got)
	}
}
