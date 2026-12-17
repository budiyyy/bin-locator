package usecase

import (
	"context"
	"testing"

	"bin-locator/backend/internal/domain"
)

func newItemServiceForTest() (*ItemService, *memStore, domain.Rack, domain.Rack) {
	m := newMemStore()
	_, _, a03, b01 := seedLocations(m)
	return NewItemService(fakeItemRepo{m}, fakeRackRepo{m}, fakeTx{}, fixedClock{testNow}), m, a03, b01
}

func intp(n int) *int { return &n }

func TestItemService_Search(t *testing.T) {
	svc, m, a03, b01 := newItemServiceForTest()
	seedItem(m, "MKN-0012", "Mi Instan Goreng 85g", "8991234567890", a03.ID, 2)
	seedItem(m, "MKN-0013", "Mi Instan Kuah 75g", "8991234567891", a03.ID, 3)
	seedItem(m, "MNM-0001", "Teh Botol 350ml", "8990000000001", b01.ID, 1)
	ctx := context.Background()

	t.Run("SKU persis di urutan pertama (AC-F2-02)", func(t *testing.T) {
		got, err := svc.Search(ctx, "mkn-0012", nil)
		if err != nil || len(got) == 0 || got[0].Item.SKU != "MKN-0012" || got[0].Score != 100 {
			t.Fatalf("dapat %+v, %v", got, err)
		}
	})
	t.Run("skor sama urut nama (AC-F2-06)", func(t *testing.T) {
		got, _ := svc.Search(ctx, "mi instan", nil)
		if len(got) != 2 || got[0].Item.Name != "Mi Instan Goreng 85g" {
			t.Fatalf("dapat %+v", got)
		}
	})
	t.Run("salah ketik tetap ketemu (AC-F2-05)", func(t *testing.T) {
		got, _ := svc.Search(ctx, "mi instn goreng", nil)
		if len(got) != 1 || got[0].Item.SKU != "MKN-0012" {
			t.Fatalf("dapat %+v", got)
		}
	})
	t.Run("tidak cocok = daftar kosong (AC-F2-07)", func(t *testing.T) {
		got, err := svc.Search(ctx, "sabun", nil)
		if err != nil || got == nil || len(got) != 0 {
			t.Fatalf("dapat %+v, %v", got, err)
		}
	})
	t.Run("limit membatasi hasil", func(t *testing.T) {
		got, _ := svc.Search(ctx, "mkn", intp(1))
		if len(got) != 1 {
			t.Fatalf("dapat %d", len(got))
		}
	})
	t.Run("q kosong atau limit salah = VALIDATION (AC-F2-09)", func(t *testing.T) {
		_, err := svc.Search(ctx, "  ", nil)
		wantCode(t, err, domain.CodeValidation, "")
		_, err = svc.Search(ctx, "mi", intp(51))
		wantCode(t, err, domain.CodeValidation, "")
	})
}

func TestItemService_GetByBarcodePersis(t *testing.T) {
	svc, m, a03, _ := newItemServiceForTest()
	seedItem(m, "X-1", "Barang", "AbC123", a03.ID, 1)
	ctx := context.Background()
	if it, err := svc.GetByBarcode(ctx, "AbC123"); err != nil || it.Location.Code() != "A-03-1" {
		t.Fatalf("dapat %+v, %v", it, err)
	}
	_, err := svc.GetByBarcode(ctx, "abc123")
	wantCode(t, err, domain.CodeNotFound, "Barang dengan barcode abc123 tidak ditemukan")
}

func TestItemService_GetTidakAda(t *testing.T) {
	svc, _, _, _ := newItemServiceForTest()
	_, err := svc.Get(context.Background(), 99)
	wantCode(t, err, domain.CodeNotFound, msgItemNotFound)
}

func TestItemService_List(t *testing.T) {
	svc, m, a03, b01 := newItemServiceForTest()
	seedItem(m, "B-2", "Dua", "2", a03.ID, 1)
	seedItem(m, "A-1", "Satu", "1", b01.ID, 1)
	ctx := context.Background()

	page, err := svc.List(ctx, domain.ItemFilter{}, nil, nil)
	if err != nil || page.Page != 1 || page.PerPage != 50 || page.Total != 2 || page.Items[0].SKU != "A-1" {
		t.Fatalf("dapat %+v, %v", page, err)
	}
	page, _ = svc.List(ctx, domain.ItemFilter{ZoneID: a03.Zone.ID}, nil, nil)
	if page.Total != 1 || page.Items[0].SKU != "B-2" {
		t.Fatalf("filter zona: %+v", page)
	}
	_, err = svc.List(ctx, domain.ItemFilter{}, intp(0), nil)
	wantCode(t, err, domain.CodeValidation, "")
}

func TestItemService_Create(t *testing.T) {
	svc, m, a03, _ := newItemServiceForTest()
	ctx := context.Background()
	valid := domain.ItemInput{SKU: "MKN-0012", Name: "Mi", Barcode: "899", RackID: a03.ID, Level: 2}

	it, err := svc.Create(ctx, valid)
	if err != nil || it.Location.Code() != "A-03-2" {
		t.Fatalf("dapat %+v, %v", it, err)
	}

	t.Run("validasi tidak menyimpan", func(t *testing.T) {
		_, err := svc.Create(ctx, domain.ItemInput{})
		wantCode(t, err, domain.CodeValidation, "")
		if len(m.items) != 1 {
			t.Fatal("tidak boleh tersimpan")
		}
	})
	t.Run("rak tidak ada (AC-F6-06)", func(t *testing.T) {
		in := valid
		in.SKU, in.Barcode, in.RackID = "X", "X", 99
		_, err := svc.Create(ctx, in)
		wantCode(t, err, domain.CodeValidation, "Rak tidak ditemukan")
	})
	t.Run("SKU duplikat tidak peka huruf (AC-F6-07)", func(t *testing.T) {
		in := valid
		in.SKU, in.Barcode = "mkn-0012", "lain"
		_, err := svc.Create(ctx, in)
		wantCode(t, err, domain.CodeDuplicate, "SKU sudah dipakai")
	})
	t.Run("barcode duplikat", func(t *testing.T) {
		in := valid
		in.SKU = "LAIN"
		_, err := svc.Create(ctx, in)
		wantCode(t, err, domain.CodeDuplicate, "Barcode sudah dipakai barang lain")
	})
	t.Run("lokasi sama boleh dipakai beberapa barang (AC-F6-10)", func(t *testing.T) {
		in := valid
		in.SKU, in.Barcode = "LAIN", "LAIN"
		if _, err := svc.Create(ctx, in); err != nil {
			t.Fatal(err)
		}
	})
}

func TestItemService_UpdatePindahLokasi(t *testing.T) {
	svc, m, a03, b01 := newItemServiceForTest()
	it := seedItem(m, "MKN-1", "Mi", "899", a03.ID, 2)
	other := seedItem(m, "MKN-2", "Mi 2", "900", a03.ID, 2)
	ctx := context.Background()

	got, err := svc.Update(ctx, it.ID, domain.ItemInput{SKU: "MKN-1", Name: "Mi", Barcode: "899", RackID: b01.ID, Level: 4})
	if err != nil || got.Location.Code() != "B-01-4" {
		t.Fatalf("dapat %+v, %v", got, err)
	}
	if o, _ := svc.Get(ctx, other.ID); o.Location.Code() != "A-03-2" {
		t.Fatal("barang lain tidak boleh ikut pindah (AC-F6-09)")
	}
	_, err = svc.Update(ctx, 99, domain.ItemInput{SKU: "Z", Name: "Z", Barcode: "Z", RackID: a03.ID, Level: 1})
	wantCode(t, err, domain.CodeNotFound, msgItemNotFound)
}

func TestItemService_Delete(t *testing.T) {
	svc, m, a03, _ := newItemServiceForTest()
	it := seedItem(m, "MKN-1", "Mi", "899", a03.ID, 2)
	ctx := context.Background()
	if err := svc.Delete(ctx, it.ID); err != nil {
		t.Fatal(err)
	}
	wantCode(t, svc.Delete(ctx, it.ID), domain.CodeNotFound, msgItemNotFound)
}
