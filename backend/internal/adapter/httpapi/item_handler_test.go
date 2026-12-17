package httpapi

import (
	"context"
	"testing"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// fakeItemUseCase mencatat argumen dan mengembalikan data tetap; validasi memakai aturan domain asli.
type fakeItemUseCase struct {
	lastQ       string
	lastLimit   *int
	lastFilter  domain.ItemFilter
	lastPage    *int
	lastBarcode string
}

var _ ItemUseCase = (*fakeItemUseCase)(nil)

func (f *fakeItemUseCase) Search(_ context.Context, q string, limit *int) ([]domain.ScoredItem, error) {
	f.lastQ, f.lastLimit = q, limit
	if q == "kosong" {
		return []domain.ScoredItem{}, nil
	}
	return []domain.ScoredItem{{Item: testItem, Score: 90}}, nil
}

func (f *fakeItemUseCase) GetByBarcode(_ context.Context, b string) (domain.Item, error) {
	f.lastBarcode = b
	if b != testItem.Barcode {
		return domain.Item{}, domain.NotFound("Barang dengan barcode " + b + " tidak ditemukan")
	}
	return testItem, nil
}

func (f *fakeItemUseCase) Get(_ context.Context, id int64) (domain.Item, error) {
	if id != testItem.ID {
		return domain.Item{}, domain.NotFound(itemNotFoundMsg)
	}
	return testItem, nil
}

func (f *fakeItemUseCase) List(_ context.Context, flt domain.ItemFilter, page, _ *int) (domain.ItemPage, error) {
	f.lastFilter, f.lastPage = flt, page
	return domain.ItemPage{Items: []domain.Item{testItem}, Page: 1, PerPage: 50, Total: 1}, nil
}

func (f *fakeItemUseCase) Create(_ context.Context, in domain.ItemInput) (domain.Item, error) {
	if _, err := in.Clean(); err != nil {
		return domain.Item{}, err
	}
	if in.SKU == testItem.SKU {
		return domain.Item{}, domain.Duplicate("sku", "SKU sudah dipakai")
	}
	return testItem, nil
}

func (f *fakeItemUseCase) Update(ctx context.Context, id int64, in domain.ItemInput) (domain.Item, error) {
	if _, err := f.Get(ctx, id); err != nil {
		return domain.Item{}, err
	}
	return testItem, nil
}

func (f *fakeItemUseCase) Delete(ctx context.Context, id int64) error {
	_, err := f.Get(ctx, id)
	return err
}

func newItemApp() (*fiber.App, *fakeItemUseCase) {
	uc := &fakeItemUseCase{}
	return newHandlerApp(NewItemHandler(uc).Register), uc
}

func TestItemHandler_Search(t *testing.T) {
	app, uc := newItemApp()

	status, body := doAuth(t, app, "GET", "/api/v1/items/search?q=mi%20goreng&limit=5", "picker", "")
	wantStatus(t, status, 200, body)
	data := body["data"].([]any)[0].(map[string]any)
	loc := data["location"].(map[string]any)
	if data["score"] != float64(90) || loc["code"] != "A-03-2" || loc["rack"].(map[string]any)["code"] != "03" {
		t.Fatalf("bentuk JSON salah: %v", data)
	}
	if uc.lastQ != "mi goreng" || uc.lastLimit == nil || *uc.lastLimit != 5 {
		t.Fatalf("argumen: %q %v", uc.lastQ, uc.lastLimit)
	}

	status, body = doAuth(t, app, "GET", "/api/v1/items/search?q=kosong", "picker", "")
	if status != 200 || len(body["data"].([]any)) != 0 {
		t.Fatalf("tidak ada hasil harus 200 + [] (AC-F2-07): %d %v", status, body)
	}

	status, body = doAuth(t, app, "GET", "/api/v1/items/search?q=mi&limit=abc", "picker", "")
	wantErrCode(t, status, body, 400, "VALIDATION_ERROR")
}

func TestItemHandler_BarcodeDanDetail(t *testing.T) {
	app, uc := newItemApp()

	status, body := doAuth(t, app, "GET", "/api/v1/items/by-barcode/8991234567890", "picker", "")
	wantStatus(t, status, 200, body)

	status, body = doAuth(t, app, "GET", "/api/v1/items/by-barcode/A%2FB%201", "picker", "")
	e := wantErrCode(t, status, body, 404, "NOT_FOUND")
	if uc.lastBarcode != "A/B 1" || e["message"] != "Barang dengan barcode A/B 1 tidak ditemukan" {
		t.Fatalf("barcode di-decode: %q %v", uc.lastBarcode, e)
	}

	status, body = doAuth(t, app, "GET", "/api/v1/items/12", "picker", "")
	if status != 200 || body["data"].(map[string]any)["created_at"] != "2026-12-16T08:30:00Z" {
		t.Fatalf("detail: %d %v", status, body)
	}
	status, body = doAuth(t, app, "GET", "/api/v1/items/99", "picker", "")
	if e := wantErrCode(t, status, body, 404, "NOT_FOUND"); e["message"] != "Barang tidak ditemukan" {
		t.Fatalf("pesan: %v", e)
	}
}

func TestItemHandler_AdminList(t *testing.T) {
	app, uc := newItemApp()

	status, body := doAuth(t, app, "GET", "/api/v1/items", "picker", "")
	wantErrCode(t, status, body, 403, "FORBIDDEN")

	status, body = doAuth(t, app, "GET", "/api/v1/items?q=mi&zone_id=1&rack_id=5&page=2", "admin", "")
	wantStatus(t, status, 200, body)
	meta := body["meta"].(map[string]any)
	if meta["page"] != float64(1) || meta["per_page"] != float64(50) || meta["total"] != float64(1) {
		t.Fatalf("meta: %v", meta)
	}
	if uc.lastFilter != (domain.ItemFilter{Query: "mi", ZoneID: 1, RackID: 5}) || *uc.lastPage != 2 {
		t.Fatalf("filter: %+v %v", uc.lastFilter, uc.lastPage)
	}

	status, body = doAuth(t, app, "GET", "/api/v1/items?zone_id=x", "admin", "")
	wantErrCode(t, status, body, 400, "VALIDATION_ERROR")
}

func TestItemHandler_AdminTulis(t *testing.T) {
	app, _ := newItemApp()
	valid := `{"sku":"MKN-0099","name":"Mi","barcode":"899","rack_id":5,"level":2}`

	status, body := doAuth(t, app, "POST", "/api/v1/items", "admin", valid)
	wantStatus(t, status, 201, body)

	status, body = doAuth(t, app, "POST", "/api/v1/items", "admin", `{"sku":"","name":"Mi","barcode":"899","rack_id":5,"level":0}`)
	e := wantErrCode(t, status, body, 400, "VALIDATION_ERROR")
	fields := e["fields"].(map[string]any)
	if fields["sku"] == nil || fields["level"] == nil {
		t.Fatalf("fields: %v", fields)
	}

	status, body = doAuth(t, app, "POST", "/api/v1/items", "admin", `{"sku":"MKN-0012","name":"Mi","barcode":"1","rack_id":5,"level":2}`)
	if e := wantErrCode(t, status, body, 409, "DUPLICATE"); e["fields"].(map[string]any)["sku"] != "SKU sudah dipakai" {
		t.Fatalf("duplikat: %v", e)
	}

	status, body = doAuth(t, app, "POST", "/api/v1/items", "admin", `{rusak`)
	wantErrCode(t, status, body, 400, "VALIDATION_ERROR")

	status, body = doAuth(t, app, "PUT", "/api/v1/items/12", "admin", valid)
	wantStatus(t, status, 200, body)
	status, body = doAuth(t, app, "PUT", "/api/v1/items/99", "admin", valid)
	wantErrCode(t, status, body, 404, "NOT_FOUND")

	status, _ = doAuth(t, app, "DELETE", "/api/v1/items/12", "admin", "")
	if status != 204 {
		t.Fatalf("DELETE ingin 204, dapat %d", status)
	}
	status, body = doAuth(t, app, "DELETE", "/api/v1/items/12", "picker", "")
	wantErrCode(t, status, body, 403, "FORBIDDEN")
}
