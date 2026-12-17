package httpapi

import (
	"context"
	"encoding/json"
	"io"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

var testTime = time.Date(2026, 12, 16, 8, 30, 0, 0, time.UTC)

var (
	testAdmin  = domain.User{ID: 1, Username: "admin", Name: "Admin", Role: domain.RoleAdmin, IsActive: true, PasswordHash: "rahasia", CreatedAt: testTime, UpdatedAt: testTime}
	testPicker = domain.User{ID: 2, Username: "picker01", Name: "Siti", Role: domain.RolePicker, IsActive: true, PasswordHash: "rahasia", CreatedAt: testTime, UpdatedAt: testTime}
)

// fakeAuth: token "admin" / "picker" valid, selain itu UNAUTHENTICATED.
type fakeAuth struct{}

func (fakeAuth) Authenticate(_ context.Context, token string) (domain.User, error) {
	switch token {
	case "admin":
		return testAdmin, nil
	case "picker":
		return testPicker, nil
	}
	return domain.User{}, domain.NewError(domain.CodeUnauthenticated, "Sesi tidak valid")
}

func testGuards() Guards { return Guards{Auth: RequireAuth(fakeAuth{}), Admin: RequireAdmin()} }

// newHandlerApp memasang handler di /api/v1 dengan guard palsu.
func newHandlerApp(register func(r fiber.Router, g Guards)) *fiber.App {
	app := fiber.New(fiber.Config{ErrorHandler: ErrorHandler})
	register(app.Group("/api/v1"), testGuards())
	return app
}

// doAuth seperti doRequest, dengan header Authorization: Bearer <token> bila token tidak kosong.
func doAuth(t *testing.T, app *fiber.App, method, path, token, body string) (int, map[string]any) {
	t.Helper()
	var r io.Reader
	if body != "" {
		r = strings.NewReader(body)
	}
	req := httptest.NewRequest(method, path, r)
	if body != "" {
		req.Header.Set("Content-Type", "application/json")
	}
	if token != "" {
		req.Header.Set("Authorization", "Bearer "+token)
	}
	resp, err := app.Test(req, -1)
	if err != nil {
		t.Fatalf("%s %s: %v", method, path, err)
	}
	defer resp.Body.Close()
	raw, _ := io.ReadAll(resp.Body)
	var out map[string]any
	if len(raw) > 0 {
		if err := json.Unmarshal(raw, &out); err != nil {
			t.Fatalf("body bukan JSON: %s", raw)
		}
	}
	if strings.Contains(string(raw), "password_hash") || strings.Contains(string(raw), "rahasia") {
		t.Fatalf("respons membocorkan password: %s", raw)
	}
	return resp.StatusCode, out
}

func wantStatus(t *testing.T, got, want int, body map[string]any) {
	t.Helper()
	if got != want {
		t.Fatalf("ingin %d, dapat %d %v", want, got, body)
	}
}

func wantErrCode(t *testing.T, status int, body map[string]any, wantStatus int, code string) map[string]any {
	t.Helper()
	e := errorOf(t, body)
	if status != wantStatus || e["code"] != code {
		t.Fatalf("ingin %d %s, dapat %d %v", wantStatus, code, status, e)
	}
	return e
}

// testItem adalah barang contoh di A-03-2.
var testItem = domain.Item{
	ID: 12, SKU: "MKN-0012", Name: "Mi Instan Goreng 85g", Barcode: "8991234567890",
	Location:  domain.Location{Zone: domain.ZoneRef{ID: 1, Code: "A", Name: "Makanan Kering"}, Rack: domain.RackRef{ID: 5, Code: "03"}, Level: 2},
	CreatedAt: testTime, UpdatedAt: testTime,
}
