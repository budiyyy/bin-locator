package httpapi

import (
	"encoding/json"
	"errors"
	"io"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// doRequest mengirim request ke app dan mengembalikan status + body JSON. Dipakai semua test handler.
func doRequest(t *testing.T, app *fiber.App, method, path, body string) (int, map[string]any) {
	t.Helper()
	var r io.Reader
	if body != "" {
		r = strings.NewReader(body)
	}
	req := httptest.NewRequest(method, path, r)
	if body != "" {
		req.Header.Set("Content-Type", "application/json")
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
	return resp.StatusCode, out
}

// errorOf mengambil objek "error" dari body respons.
func errorOf(t *testing.T, body map[string]any) map[string]any {
	t.Helper()
	e, ok := body["error"].(map[string]any)
	if !ok {
		t.Fatalf("body tidak punya objek error: %v", body)
	}
	return e
}

func TestErrorHandler(t *testing.T) {
	app := fiber.New(fiber.Config{ErrorHandler: ErrorHandler})
	app.Get("/validation", func(c *fiber.Ctx) error {
		return domain.Validation(map[string]string{"sku": "SKU wajib diisi"})
	})
	app.Get("/notfound", func(c *fiber.Ctx) error { return domain.NotFound("Barang tidak ditemukan") })
	app.Get("/inuse", func(c *fiber.Ctx) error { return domain.InUse("Rak masih dipakai") })
	app.Get("/boom", func(c *fiber.Ctx) error { return errors.New("rahasia internal") })

	tests := []struct {
		path       string
		wantStatus int
		wantCode   string
	}{
		{"/validation", 400, "VALIDATION_ERROR"},
		{"/notfound", 404, "NOT_FOUND"},
		{"/inuse", 409, "IN_USE"},
		{"/boom", 500, "INTERNAL_ERROR"},
		{"/tidak-ada", 404, "NOT_FOUND"},
	}
	for _, tt := range tests {
		t.Run(tt.path, func(t *testing.T) {
			status, body := doRequest(t, app, "GET", tt.path, "")
			if status != tt.wantStatus {
				t.Fatalf("status ingin %d, dapat %d", tt.wantStatus, status)
			}
			e := errorOf(t, body)
			if e["code"] != tt.wantCode {
				t.Fatalf("code ingin %s, dapat %v", tt.wantCode, e["code"])
			}
			if strings.Contains(e["message"].(string), "rahasia") {
				t.Fatal("detail error internal tidak boleh bocor")
			}
		})
	}

	t.Run("fields ikut dikirim", func(t *testing.T) {
		_, body := doRequest(t, app, "GET", "/validation", "")
		fields := errorOf(t, body)["fields"].(map[string]any)
		if fields["sku"] != "SKU wajib diisi" {
			t.Fatalf("dapat %v", fields)
		}
	})
}

func TestParamID(t *testing.T) {
	app := fiber.New(fiber.Config{ErrorHandler: ErrorHandler})
	app.Get("/x/:id", func(c *fiber.Ctx) error {
		id, err := paramID(c, "Data tidak ditemukan")
		if err != nil {
			return err
		}
		return sendData(c, 200, id)
	})
	if status, _ := doRequest(t, app, "GET", "/x/12", ""); status != 200 {
		t.Fatalf("id valid harus 200, dapat %d", status)
	}
	for _, bad := range []string{"/x/abc", "/x/0", "/x/-1"} {
		if status, _ := doRequest(t, app, "GET", bad, ""); status != 404 {
			t.Fatalf("%s harus 404, dapat %d", bad, status)
		}
	}
}

func TestHealth(t *testing.T) {
	app := fiber.New()
	app.Get("/health", Health)
	status, body := doRequest(t, app, "GET", "/health", "")
	if status != 200 || body["data"].(map[string]any)["status"] != "ok" {
		t.Fatalf("dapat %d %v", status, body)
	}
}
