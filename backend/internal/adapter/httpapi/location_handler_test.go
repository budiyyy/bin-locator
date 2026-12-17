package httpapi

import (
	"context"
	"testing"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

var testZone = domain.Zone{ID: 1, Code: "A", Name: "Makanan Kering", Area: domain.GridArea{X: 0, Y: 0, W: 6, H: 5}, RackCount: 4, CreatedAt: testTime, UpdatedAt: testTime}

var testRack = domain.Rack{ID: 5, Zone: testZone.Ref(), Code: "03", X: 2, Y: 1, ItemCount: 7, CreatedAt: testTime, UpdatedAt: testTime}

// fakeZoneUseCase: zona id 1 punya rak (IN_USE), kode "B" bertumpuk.
type fakeZoneUseCase struct{}

func (fakeZoneUseCase) List(context.Context) ([]domain.Zone, error) {
	return []domain.Zone{testZone}, nil
}

func (fakeZoneUseCase) Create(_ context.Context, in domain.ZoneInput) (domain.Zone, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.Zone{}, err
	}
	if in.Code == "B" {
		return domain.Zone{}, domain.Conflict(domain.CodeGridConflict, "Area zona bertumpuk dengan zona A")
	}
	z := testZone
	z.Code, z.RackCount = in.Code, 0
	return z, nil
}

func (f fakeZoneUseCase) Update(ctx context.Context, id int64, in domain.ZoneInput) (domain.Zone, error) {
	if id != 1 {
		return domain.Zone{}, domain.NotFound(zoneNotFoundMsg)
	}
	return f.Create(ctx, in)
}

func (fakeZoneUseCase) Delete(_ context.Context, id int64) error {
	if id == 1 {
		return domain.InUse("Zona masih memiliki 4 rak. Hapus atau pindahkan raknya dulu.")
	}
	return nil
}

type fakeRackUseCase struct{ lastZone int64 }

func (f *fakeRackUseCase) List(_ context.Context, zoneID int64) ([]domain.Rack, error) {
	f.lastZone = zoneID
	return []domain.Rack{testRack}, nil
}

func (f *fakeRackUseCase) Create(_ context.Context, in domain.RackInput) (domain.Rack, error) {
	if _, err := in.Clean(); err != nil {
		return domain.Rack{}, err
	}
	if in.Code == "03" {
		return domain.Rack{}, domain.Duplicate("code", "Kode rak 03 sudah ada di zona A")
	}
	return testRack, nil
}

func (f *fakeRackUseCase) Update(ctx context.Context, _ int64, in domain.RackInput) (domain.Rack, error) {
	return testRack, nil
}

func (f *fakeRackUseCase) Delete(_ context.Context, id int64) error {
	if id == 5 {
		return domain.InUse("Rak masih dipakai oleh 7 barang. Pindahkan barangnya dulu.")
	}
	return domain.NotFound(rackNotFoundMsg)
}

type fakeMapUseCase struct{}

func (fakeMapUseCase) Get(context.Context) (domain.MapLayout, error) {
	return domain.BuildMap([]domain.Zone{testZone}, []domain.Rack{testRack}), nil
}

func TestZoneHandler(t *testing.T) {
	app := newHandlerApp(NewZoneHandler(fakeZoneUseCase{}).Register)

	status, body := doAuth(t, app, "GET", "/api/v1/zones", "admin", "")
	wantStatus(t, status, 200, body)
	z := body["data"].([]any)[0].(map[string]any)
	if z["rack_count"] != float64(4) || z["grid_w"] != float64(6) {
		t.Fatalf("bentuk Zone: %v", z)
	}
	status, body = doAuth(t, app, "GET", "/api/v1/zones", "picker", "")
	wantErrCode(t, status, body, 403, "FORBIDDEN")

	status, body = doAuth(t, app, "POST", "/api/v1/zones", "admin", `{"code":"c","name":"Rumah","grid_x":0,"grid_y":5,"grid_w":10,"grid_h":3}`)
	if status != 201 || body["data"].(map[string]any)["code"] != "C" {
		t.Fatalf("POST: %d %v", status, body)
	}
	status, body = doAuth(t, app, "POST", "/api/v1/zones", "admin", `{"code":"B","name":"x","grid_x":0,"grid_y":0,"grid_w":1,"grid_h":1}`)
	wantErrCode(t, status, body, 409, "GRID_CONFLICT")
	status, body = doAuth(t, app, "POST", "/api/v1/zones", "admin", `{"code":"","name":"","grid_w":0}`)
	wantErrCode(t, status, body, 400, "VALIDATION_ERROR")
	status, body = doAuth(t, app, "PUT", "/api/v1/zones/9", "admin", `{"code":"C","name":"x","grid_w":1,"grid_h":1}`)
	wantErrCode(t, status, body, 404, "NOT_FOUND")

	status, body = doAuth(t, app, "DELETE", "/api/v1/zones/1", "admin", "")
	if e := wantErrCode(t, status, body, 409, "IN_USE"); e["message"] != "Zona masih memiliki 4 rak. Hapus atau pindahkan raknya dulu." {
		t.Fatalf("pesan: %v", e)
	}
	if status, _ = doAuth(t, app, "DELETE", "/api/v1/zones/2", "admin", ""); status != 204 {
		t.Fatalf("DELETE: %d", status)
	}
}

func TestRackHandler(t *testing.T) {
	uc := &fakeRackUseCase{}
	app := newHandlerApp(NewRackHandler(uc).Register)

	status, body := doAuth(t, app, "GET", "/api/v1/racks?zone_id=1", "admin", "")
	wantStatus(t, status, 200, body)
	r := body["data"].([]any)[0].(map[string]any)
	if uc.lastZone != 1 || r["item_count"] != float64(7) || r["zone"].(map[string]any)["code"] != "A" {
		t.Fatalf("bentuk Rack: %v (zone %d)", r, uc.lastZone)
	}

	status, body = doAuth(t, app, "POST", "/api/v1/racks", "admin", `{"zone_id":1,"code":"03","grid_x":2,"grid_y":1}`)
	if e := wantErrCode(t, status, body, 409, "DUPLICATE"); e["fields"].(map[string]any)["code"] != "Kode rak 03 sudah ada di zona A" {
		t.Fatalf("duplikat: %v", e)
	}
	status, body = doAuth(t, app, "POST", "/api/v1/racks", "admin", `{"zone_id":1,"code":"04","grid_x":3,"grid_y":1}`)
	wantStatus(t, status, 201, body)
	status, body = doAuth(t, app, "PUT", "/api/v1/racks/5", "admin", `{"zone_id":1,"code":"03","grid_x":2,"grid_y":1}`)
	wantStatus(t, status, 200, body)
	status, body = doAuth(t, app, "DELETE", "/api/v1/racks/5", "admin", "")
	wantErrCode(t, status, body, 409, "IN_USE")
	status, body = doAuth(t, app, "DELETE", "/api/v1/racks/abc", "admin", "")
	wantErrCode(t, status, body, 404, "NOT_FOUND")
}

func TestMapHandler(t *testing.T) {
	app := newHandlerApp(NewMapHandler(fakeMapUseCase{}).Register)

	status, body := doAuth(t, app, "GET", "/api/v1/map", "picker", "")
	wantStatus(t, status, 200, body)
	data := body["data"].(map[string]any)
	grid := data["grid"].(map[string]any)
	zone := data["zones"].([]any)[0].(map[string]any)
	rack := zone["racks"].([]any)[0].(map[string]any)
	if grid["cols"] != float64(6) || grid["rows"] != float64(5) || rack["code"] != "03" || rack["grid_x"] != float64(2) {
		t.Fatalf("bentuk denah: %v", data)
	}
	status, body = doAuth(t, app, "GET", "/api/v1/map", "", "")
	wantErrCode(t, status, body, 401, "UNAUTHENTICATED")
}

var _ fiber.Handler = RequireAdmin()
