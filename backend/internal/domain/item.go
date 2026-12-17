package domain

import (
	"strconv"
	"strings"
	"time"
)

// RackRef adalah ringkasan rak di objek Location.
type RackRef struct {
	ID   int64
	Code string
}

// Location adalah lokasi picking: zona – rak – level (docs/erd.md §1).
type Location struct {
	Zone  ZoneRef
	Rack  RackRef
	Level int
}

// Code mengembalikan kode lokasi, mis. "A-03-2". Nol di depan kode rak tetap ada (AC-F4-02).
func (l Location) Code() string {
	return l.Zone.Code + "-" + l.Rack.Code + "-" + strconv.Itoa(l.Level)
}

// Item adalah barang dengan tepat satu lokasi picking (docs/erd.md §2.5).
type Item struct {
	ID        int64
	SKU       string
	Name      string
	Barcode   string
	Location  Location
	CreatedAt time.Time
	UpdatedAt time.Time
}

// ItemInput berisi field barang dari POST/PUT /items.
type ItemInput struct {
	SKU     string
	Name    string
	Barcode string
	RackID  int64
	Level   int
}

// Clean: SKU 1–50 tanpa spasi, nama 1–200, barcode 1–64 tanpa spasi, rak wajib, level 1–99 (AC-F6-05).
func (in ItemInput) Clean() (ItemInput, error) {
	in.SKU = strings.TrimSpace(in.SKU)
	in.Name = strings.TrimSpace(in.Name)
	in.Barcode = strings.TrimSpace(in.Barcode)

	errs := FieldErrors{}
	checkText(errs, "sku", "SKU", in.SKU, 50)
	checkNoSpace(errs, "sku", "SKU", in.SKU)
	checkText(errs, "name", "Nama barang", in.Name, 200)
	checkText(errs, "barcode", "Barcode", in.Barcode, 64)
	checkNoSpace(errs, "barcode", "Barcode", in.Barcode)
	if in.RackID < 1 {
		errs.Add("rack_id", "Rak wajib dipilih")
	}
	switch {
	case in.Level < 1:
		errs.Add("level", "Level minimal 1")
	case in.Level > 99:
		errs.Add("level", "Level maksimal 99")
	}
	return in, errs.Err()
}

// ScoredItem adalah hasil pencarian fuzzy beserta skornya.
type ScoredItem struct {
	Item  Item
	Score int
}

// Pencarian & daftar (api-contract.md §5–6).
const (
	SearchDefaultLimit = 20
	SearchMaxLimit     = 50
	SearchMaxQuery     = 100
	PageDefaultSize    = 50
	PageMaxSize        = 100
)

// SearchQuery adalah parameter GET /items/search. Limit 0 = default.
type SearchQuery struct {
	Q     string
	Limit int
}

// Clean: q 1–100 karakter setelah di-trim, limit 1–50 (default 20) (AC-F2-09).
// limitSet = false bila parameter limit tidak dikirim.
func (q SearchQuery) Clean(limitSet bool) (SearchQuery, error) {
	q.Q = strings.TrimSpace(q.Q)
	errs := FieldErrors{}
	checkText(errs, "q", "Kata kunci", q.Q, SearchMaxQuery)
	if !limitSet {
		q.Limit = SearchDefaultLimit
	} else if q.Limit < 1 || q.Limit > SearchMaxLimit {
		errs.Add("limit", "Limit harus 1–50")
	}
	return q, errs.Err()
}

// ItemFilter adalah filter GET /items (admin).
type ItemFilter struct {
	Query  string
	ZoneID int64
	RackID int64
}

// PageRequest adalah halaman yang diminta. Nilai 0 = default.
type PageRequest struct {
	Page    int
	PerPage int
}

// Clean: page ≥ 1 (default 1), per_page 1–100 (default 50).
func (p PageRequest) Clean(pageSet, perPageSet bool) (PageRequest, error) {
	errs := FieldErrors{}
	if !pageSet {
		p.Page = 1
	} else if p.Page < 1 {
		errs.Add("page", "Halaman minimal 1")
	}
	if !perPageSet {
		p.PerPage = PageDefaultSize
	} else if p.PerPage < 1 || p.PerPage > PageMaxSize {
		errs.Add("per_page", "Jumlah per halaman harus 1–100")
	}
	return p, errs.Err()
}

// Offset mengembalikan baris pertama halaman ini.
func (p PageRequest) Offset() int { return (p.Page - 1) * p.PerPage }

// ItemPage adalah satu halaman daftar barang.
type ItemPage struct {
	Items   []Item
	Page    int
	PerPage int
	Total   int
}
