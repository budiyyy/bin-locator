package domain

import (
	"strings"
	"time"
)

// Rack adalah rak; menempati tepat satu sel grid di dalam area zonanya (docs/erd.md §2.4).
type Rack struct {
	ID        int64
	Zone      ZoneRef
	Code      string
	X, Y      int
	ItemCount int
	CreatedAt time.Time
	UpdatedAt time.Time
}

// Label mengembalikan kode lokasi rak, mis. "A-03".
func (r Rack) Label() string { return r.Zone.Code + "-" + r.Code }

// RackInput berisi field rak dari POST/PUT /racks.
type RackInput struct {
	ZoneID int64
	Code   string
	X, Y   int
}

// Clean: zona wajib, kode 1–10 karakter A-Z 0-9 (huruf besar, nol di depan dipertahankan),
// grid_x/y 0–199 (AC-F7-08). Keberadaan zona & posisi di dalam zona dicek di use case.
func (in RackInput) Clean() (RackInput, error) {
	in.Code = strings.ToUpper(strings.TrimSpace(in.Code))

	errs := FieldErrors{}
	if in.ZoneID < 1 {
		errs.Add("zone_id", "Zona wajib dipilih")
	}
	checkText(errs, "code", "Kode rak", in.Code, 10)
	if in.Code != "" && !isUpperAlnum(in.Code) {
		errs.Add("code", "Kode rak hanya boleh huruf A-Z dan angka")
	}
	checkGrid(errs, "grid_x", in.X)
	checkGrid(errs, "grid_y", in.Y)
	return in, errs.Err()
}
