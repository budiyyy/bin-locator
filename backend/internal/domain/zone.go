package domain

import (
	"strings"
	"time"
)

// GridMax adalah indeks sel terbesar di grid denah (api-contract.md §2.6: 0–199).
const GridMax = 199

// GridArea adalah persegi di grid denah, dalam sel.
type GridArea struct {
	X, Y, W, H int
}

// Contains bernilai true bila sel (x, y) berada di dalam area.
func (a GridArea) Contains(x, y int) bool {
	return x >= a.X && x < a.X+a.W && y >= a.Y && y < a.Y+a.H
}

// Overlaps bernilai true bila dua area berbagi minimal satu sel.
func (a GridArea) Overlaps(b GridArea) bool {
	return a.X < b.X+b.W && b.X < a.X+a.W && a.Y < b.Y+b.H && b.Y < a.Y+a.H
}

// Zone adalah zona gudang (docs/erd.md §2.3).
type Zone struct {
	ID        int64
	Code      string
	Name      string
	Area      GridArea
	RackCount int
	CreatedAt time.Time
	UpdatedAt time.Time
}

// Ref mengembalikan ringkasan zona untuk objek Location/Rack.
func (z Zone) Ref() ZoneRef { return ZoneRef{ID: z.ID, Code: z.Code, Name: z.Name} }

// ZoneRef adalah ringkasan zona yang disematkan di objek lain.
type ZoneRef struct {
	ID   int64
	Code string
	Name string
}

// ZoneInput berisi field zona dari POST/PUT /zones.
type ZoneInput struct {
	Code string
	Name string
	Area GridArea
}

// Clean: kode 1–5 karakter A-Z 0-9 (huruf besar), nama 1–100, grid_x/y 0–199,
// grid_w/h 1–200 dan area tidak melewati sel 199 (AC-F7-02).
func (in ZoneInput) Clean() (ZoneInput, error) {
	in.Code = strings.ToUpper(strings.TrimSpace(in.Code))
	in.Name = strings.TrimSpace(in.Name)

	errs := FieldErrors{}
	checkText(errs, "code", "Kode zona", in.Code, 5)
	if in.Code != "" && !isUpperAlnum(in.Code) {
		errs.Add("code", "Kode zona hanya boleh huruf A-Z dan angka")
	}
	checkText(errs, "name", "Nama zona", in.Name, 100)
	checkGrid(errs, "grid_x", in.Area.X)
	checkGrid(errs, "grid_y", in.Area.Y)
	checkSize(errs, "grid_w", "Lebar", in.Area.W, in.Area.X)
	checkSize(errs, "grid_h", "Tinggi", in.Area.H, in.Area.Y)
	return in, errs.Err()
}

func checkGrid(errs FieldErrors, field string, v int) {
	if v < 0 || v > GridMax {
		errs.Add(field, "Posisi harus 0–199")
	}
}

func checkSize(errs FieldErrors, field, label string, size, start int) {
	switch {
	case size < 1 || size > GridMax+1:
		errs.Add(field, label+" harus 1–200")
	case start >= 0 && start+size-1 > GridMax:
		errs.Add(field, "Area tidak boleh melewati sel 199")
	}
}
