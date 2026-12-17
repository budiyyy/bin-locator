package domain

import "testing"

func TestBuildMap(t *testing.T) {
	zones := []Zone{
		{ID: 2, Code: "B", Name: "Minuman", Area: GridArea{6, 0, 4, 5}},
		{ID: 1, Code: "A", Name: "Kering", Area: GridArea{0, 0, 6, 7}},
	}
	racks := []Rack{
		{ID: 6, Zone: ZoneRef{ID: 1}, Code: "04", X: 3, Y: 1},
		{ID: 5, Zone: ZoneRef{ID: 1}, Code: "03", X: 2, Y: 1},
	}
	m := BuildMap(zones, racks)
	if m.Cols != 10 || m.Rows != 7 {
		t.Fatalf("grid ingin 10x7, dapat %dx%d", m.Cols, m.Rows)
	}
	if m.Zones[0].Code != "A" || m.Zones[0].Racks[0].Code != "03" || len(m.Zones[1].Racks) != 0 {
		t.Fatalf("urutan salah: %+v", m.Zones)
	}
	if m.Zones[1].Racks == nil {
		t.Fatal("rak kosong harus slice kosong, bukan nil")
	}
}

func TestBuildMapKosong(t *testing.T) {
	m := BuildMap(nil, nil)
	if m.Cols != 0 || m.Rows != 0 || m.Zones == nil {
		t.Fatalf("dapat %+v", m)
	}
}
