package domain

import (
	"strings"
	"testing"
)

func TestLocationCode(t *testing.T) {
	l := Location{Zone: ZoneRef{Code: "A"}, Rack: RackRef{Code: "03"}, Level: 2}
	if got := l.Code(); got != "A-03-2" {
		t.Fatalf("ingin A-03-2, dapat %q", got)
	}
}

func TestItemInputClean(t *testing.T) {
	valid := ItemInput{SKU: " MKN-0012 ", Name: " Mi Instan ", Barcode: " 899 ", RackID: 5, Level: 2}
	got, err := valid.Clean()
	if err != nil || got.SKU != "MKN-0012" || got.Name != "Mi Instan" || got.Barcode != "899" {
		t.Fatalf("dapat %+v, %v", got, err)
	}

	invalid := []struct {
		name  string
		in    ItemInput
		field string
	}{
		{"sku kosong", ItemInput{Name: "x", Barcode: "1", RackID: 1, Level: 1}, "sku"},
		{"sku berspasi", ItemInput{SKU: "MKN 1", Name: "x", Barcode: "1", RackID: 1, Level: 1}, "sku"},
		{"sku > 50", ItemInput{SKU: strings.Repeat("a", 51), Name: "x", Barcode: "1", RackID: 1, Level: 1}, "sku"},
		{"nama > 200", ItemInput{SKU: "A", Name: strings.Repeat("a", 201), Barcode: "1", RackID: 1, Level: 1}, "name"},
		{"barcode berspasi", ItemInput{SKU: "A", Name: "x", Barcode: "1 2", RackID: 1, Level: 1}, "barcode"},
		{"barcode > 64", ItemInput{SKU: "A", Name: "x", Barcode: strings.Repeat("1", 65), RackID: 1, Level: 1}, "barcode"},
		{"rak kosong", ItemInput{SKU: "A", Name: "x", Barcode: "1", Level: 1}, "rack_id"},
		{"level 0", ItemInput{SKU: "A", Name: "x", Barcode: "1", RackID: 1}, "level"},
		{"level 100", ItemInput{SKU: "A", Name: "x", Barcode: "1", RackID: 1, Level: 100}, "level"},
	}
	for _, tt := range invalid {
		t.Run(tt.name, func(t *testing.T) {
			_, err := tt.in.Clean()
			wantFieldErr(t, err, tt.field)
		})
	}
}

func TestSearchQueryClean(t *testing.T) {
	q, err := SearchQuery{Q: "  mi  "}.Clean(false)
	if err != nil || q.Q != "mi" || q.Limit != SearchDefaultLimit {
		t.Fatalf("dapat %+v, %v", q, err)
	}
	_, err = SearchQuery{Q: "   "}.Clean(false)
	wantFieldErr(t, err, "q")
	_, err = SearchQuery{Q: strings.Repeat("a", 101)}.Clean(false)
	wantFieldErr(t, err, "q")
	_, err = SearchQuery{Q: "mi", Limit: 51}.Clean(true)
	wantFieldErr(t, err, "limit")
	_, err = SearchQuery{Q: "mi", Limit: 0}.Clean(true)
	wantFieldErr(t, err, "limit")
}

func TestPageRequestClean(t *testing.T) {
	p, err := PageRequest{}.Clean(false, false)
	if err != nil || p.Page != 1 || p.PerPage != 50 || p.Offset() != 0 {
		t.Fatalf("dapat %+v, %v", p, err)
	}
	p, _ = PageRequest{Page: 3, PerPage: 20}.Clean(true, true)
	if p.Offset() != 40 {
		t.Fatalf("offset ingin 40, dapat %d", p.Offset())
	}
	_, err = PageRequest{Page: 0}.Clean(true, false)
	wantFieldErr(t, err, "page")
	_, err = PageRequest{PerPage: 101}.Clean(false, true)
	wantFieldErr(t, err, "per_page")
}
