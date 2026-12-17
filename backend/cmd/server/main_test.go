package main

import (
	"context"
	"encoding/json"
	"io"
	"net/http/httptest"
	"strconv"
	"strings"
	"testing"
	"time"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/adapter/security"
	"bin-locator/backend/internal/adapter/sqlite"
)

// newTestApp merakit aplikasi lengkap di atas SQLite :memory: yang sudah di-seed.
func newTestApp(t *testing.T, loginLimit int) *fiber.App {
	t.Helper()
	db, err := sqlite.Open(":memory:")
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = db.Close() })
	ctx := context.Background()
	if err := db.Migrate(ctx); err != nil {
		t.Fatal(err)
	}
	hasher := security.BcryptHasher{Cost: 4} // cost rendah supaya test cepat
	if _, err := db.Seed(ctx, hasher.Hash, "admin123", time.Now().UTC()); err != nil {
		t.Fatal(err)
	}
	return newApp(db, appOptions{sessionTTL: 168 * time.Hour, hasher: hasher, loginLimit: loginLimit})
}

type client struct {
	t     *testing.T
	app   *fiber.App
	token string
}

func (c *client) do(method, path, body string) (int, map[string]any) {
	c.t.Helper()
	var r io.Reader
	if body != "" {
		r = strings.NewReader(body)
	}
	req := httptest.NewRequest(method, path, r)
	req.Header.Set("Content-Type", "application/json")
	if c.token != "" {
		req.Header.Set("Authorization", "Bearer "+c.token)
	}
	resp, err := c.app.Test(req, -1)
	if err != nil {
		c.t.Fatal(err)
	}
	defer resp.Body.Close()
	raw, _ := io.ReadAll(resp.Body)
	if strings.Contains(string(raw), "password_hash") {
		c.t.Fatalf("password_hash bocor: %s", raw)
	}
	var out map[string]any
	if len(raw) > 0 {
		_ = json.Unmarshal(raw, &out)
	}
	return resp.StatusCode, out
}

func (c *client) login(username, password string) *client {
	c.t.Helper()
	status, body := c.do("POST", "/api/v1/auth/login", `{"username":"`+username+`","password":"`+password+`"}`)
	if status != 200 {
		c.t.Fatalf("login %s: %d %v", username, status, body)
	}
	return &client{t: c.t, app: c.app, token: body["data"].(map[string]any)["token"].(string)}
}

func code(body map[string]any) string {
	if e, ok := body["error"].(map[string]any); ok {
		return e["code"].(string)
	}
	return ""
}

func data(body map[string]any) map[string]any { return body["data"].(map[string]any) }

func TestHealthEndToEnd(t *testing.T) {
	c := &client{t: t, app: newTestApp(t, 100)}
	if status, _ := c.do("GET", "/api/v1/health", ""); status != 200 {
		t.Fatalf("ingin 200, dapat %d", status)
	}
}

// Alur picker: login → cari (salah ketik) → detail → scan → denah (F1–F5).
func TestAlurPickerEndToEnd(t *testing.T) {
	anon := &client{t: t, app: newTestApp(t, 100)}
	if status, body := anon.do("GET", "/api/v1/items/search?q=mi", ""); status != 401 || code(body) != "UNAUTHENTICATED" {
		t.Fatalf("tanpa token: %d %v", status, body)
	}
	picker := anon.login("PICKER", "picker123") // username tidak peka huruf besar/kecil (AC-F1-02)

	status, body := picker.do("GET", "/api/v1/items/search?q=mi%20instn%20goreng", "")
	results := body["data"].([]any)
	if status != 200 || len(results) == 0 {
		t.Fatalf("cari: %d %v", status, body)
	}
	first := results[0].(map[string]any)
	if first["sku"] != "MKN-0012" || first["location"].(map[string]any)["code"] != "A-03-2" {
		t.Fatalf("hasil teratas salah: %v", first)
	}

	id := int(first["id"].(float64))
	status, body = picker.do("GET", "/api/v1/items/"+itoa(id), "")
	if status != 200 || data(body)["location"].(map[string]any)["code"] != "A-03-2" {
		t.Fatalf("detail: %d %v", status, body)
	}
	status, body = picker.do("GET", "/api/v1/items/by-barcode/8991234567890", "")
	if status != 200 || int(data(body)["id"].(float64)) != id {
		t.Fatalf("scan: %d %v", status, body)
	}
	status, body = picker.do("GET", "/api/v1/items/by-barcode/0000", "")
	if status != 404 || body["error"].(map[string]any)["message"] != "Barang dengan barcode 0000 tidak ditemukan" {
		t.Fatalf("scan tidak ada: %d %v", status, body)
	}
	status, body = picker.do("GET", "/api/v1/map", "")
	grid := data(body)["grid"].(map[string]any)
	if status != 200 || grid["cols"] != float64(11) || grid["rows"] != float64(9) || len(data(body)["zones"].([]any)) != 3 {
		t.Fatalf("denah: %d %v", status, body)
	}

	// Picker tidak boleh mengakses endpoint admin (AC-F1-10).
	if status, body := picker.do("GET", "/api/v1/items", ""); status != 403 || code(body) != "FORBIDDEN" {
		t.Fatalf("picker ke admin: %d %v", status, body)
	}

	// Logout: token lama tidak bisa dipakai lagi (AC-F1-08).
	if status, _ := picker.do("POST", "/api/v1/auth/logout", ""); status != 204 {
		t.Fatalf("logout: %d", status)
	}
	if status, _ := picker.do("GET", "/api/v1/auth/me", ""); status != 401 {
		t.Fatalf("token setelah logout harus 401, dapat %d", status)
	}
}

func TestLoginGagalEndToEnd(t *testing.T) {
	anon := &client{t: t, app: newTestApp(t, 100)}
	status, body := anon.do("POST", "/api/v1/auth/login", `{"username":"picker","password":"salah123"}`)
	if status != 401 || code(body) != "INVALID_CREDENTIALS" {
		t.Fatalf("password salah: %d %v", status, body)
	}
	status, body = anon.do("POST", "/api/v1/auth/login", `{"username":"","password":""}`)
	if status != 400 || code(body) != "VALIDATION_ERROR" {
		t.Fatalf("kosong: %d %v", status, body)
	}
}

func TestRateLimitLoginEndToEnd(t *testing.T) {
	anon := &client{t: t, app: newTestApp(t, 2)}
	for i := 0; i < 2; i++ {
		anon.do("POST", "/api/v1/auth/login", `{"username":"picker","password":"salah123"}`)
	}
	status, body := anon.do("POST", "/api/v1/auth/login", `{"username":"picker","password":"picker123"}`)
	if status != 429 || code(body) != "RATE_LIMITED" {
		t.Fatalf("ingin 429 RATE_LIMITED (AC-F1-05), dapat %d %v", status, body)
	}
}

// Alur admin: kelola barang, RESTRICT hapus rak/zona, rak pindah zona (F6–F7).
func TestAlurAdminLokasiEndToEnd(t *testing.T) {
	admin := (&client{t: t, app: newTestApp(t, 100)}).login("admin", "admin123")

	status, body := admin.do("GET", "/api/v1/items?per_page=10&page=1", "")
	meta := body["meta"].(map[string]any)
	if status != 200 || meta["total"] != float64(30) || len(body["data"].([]any)) != 10 {
		t.Fatalf("daftar barang: %d %v", status, meta)
	}

	status, body = admin.do("POST", "/api/v1/zones", `{"code":"d","name":"Gudang Baru","grid_x":20,"grid_y":0,"grid_w":5,"grid_h":5}`)
	if status != 201 || data(body)["code"] != "D" {
		t.Fatalf("buat zona: %d %v", status, body)
	}
	zoneD := itoa(int(data(body)["id"].(float64)))

	status, body = admin.do("POST", "/api/v1/racks", `{"zone_id":`+zoneD+`,"code":"01","grid_x":21,"grid_y":1}`)
	if status != 201 {
		t.Fatalf("buat rak: %d %v", status, body)
	}
	rackD01 := itoa(int(data(body)["id"].(float64)))

	status, body = admin.do("POST", "/api/v1/items", `{"sku":"NEW-1","name":"Barang Baru","barcode":"123123","rack_id":`+rackD01+`,"level":3}`)
	if status != 201 || data(body)["location"].(map[string]any)["code"] != "D-01-3" {
		t.Fatalf("buat barang: %d %v", status, body)
	}
	itemID := itoa(int(data(body)["id"].(float64)))

	// Barang baru langsung bisa dicari picker (AC-F6-04).
	if _, body := admin.do("GET", "/api/v1/items/search?q=barang%20baru", ""); len(body["data"].([]any)) != 1 {
		t.Fatalf("barang baru tidak ditemukan: %v", body)
	}

	if status, body := admin.do("DELETE", "/api/v1/racks/"+rackD01, ""); status != 409 || code(body) != "IN_USE" {
		t.Fatalf("hapus rak dipakai: %d %v", status, body)
	}
	if status, body := admin.do("DELETE", "/api/v1/zones/"+zoneD, ""); status != 409 || code(body) != "IN_USE" {
		t.Fatalf("hapus zona berisi rak: %d %v", status, body)
	}

	// Rak pindah ke zona A: barang ikut pindah (AC-F7-13).
	_, zones := admin.do("GET", "/api/v1/zones", "")
	zoneA := itoa(int(zones["data"].([]any)[0].(map[string]any)["id"].(float64)))
	if status, body := admin.do("PUT", "/api/v1/racks/"+rackD01, `{"zone_id":`+zoneA+`,"code":"09","grid_x":4,"grid_y":4}`); status != 200 {
		t.Fatalf("pindah rak: %d %v", status, body)
	}
	if _, body := admin.do("GET", "/api/v1/items/"+itemID, ""); data(body)["location"].(map[string]any)["code"] != "A-09-3" {
		t.Fatalf("lokasi barang setelah rak pindah: %v", body)
	}

	if status, _ := admin.do("DELETE", "/api/v1/items/"+itemID, ""); status != 204 {
		t.Fatalf("hapus barang: %d", status)
	}
	if status, _ := admin.do("DELETE", "/api/v1/racks/"+rackD01, ""); status != 204 {
		t.Fatalf("hapus rak kosong: %d", status)
	}
	if status, _ := admin.do("DELETE", "/api/v1/zones/"+zoneD, ""); status != 204 {
		t.Fatalf("hapus zona kosong: %d", status)
	}
}

// Alur pengguna: nonaktifkan picker → sesinya langsung 401 dan login ditolak (F8).
func TestAlurPenggunaEndToEnd(t *testing.T) {
	anon := &client{t: t, app: newTestApp(t, 100)}
	admin := anon.login("admin", "admin123")
	picker := anon.login("picker", "picker123")

	_, body := admin.do("GET", "/api/v1/users?is_active=true", "")
	users := body["data"].([]any)
	var pickerID, adminID string
	for _, u := range users {
		m := u.(map[string]any)
		if m["username"] == "picker" {
			pickerID = itoa(int(m["id"].(float64)))
		} else {
			adminID = itoa(int(m["id"].(float64)))
		}
	}

	if status, body := admin.do("PUT", "/api/v1/users/"+adminID, `{"name":"Admin","role":"picker","is_active":true,"password":null}`); status != 409 || code(body) != "SELF_CHANGE" {
		t.Fatalf("ubah peran sendiri: %d %v", status, body)
	}
	if status, body := admin.do("PUT", "/api/v1/users/"+pickerID, `{"name":"Picker","role":"picker","is_active":false,"password":null}`); status != 200 || data(body)["is_active"] != false {
		t.Fatalf("nonaktifkan: %d %v", status, body)
	}
	if status, _ := picker.do("GET", "/api/v1/auth/me", ""); status != 401 {
		t.Fatalf("sesi picker nonaktif harus 401 (AC-F8-07), dapat %d", status)
	}
	if status, body := anon.do("POST", "/api/v1/auth/login", `{"username":"picker","password":"picker123"}`); status != 403 || code(body) != "ACCOUNT_INACTIVE" {
		t.Fatalf("login akun nonaktif: %d %v", status, body)
	}

	if status, body := admin.do("POST", "/api/v1/users", `{"username":"Picker","name":"x","password":"rahasia123","role":"picker"}`); status != 409 || code(body) != "DUPLICATE" {
		t.Fatalf("username duplikat: %d %v", status, body)
	}
	if status, body := admin.do("POST", "/api/v1/users", `{"username":"picker02","name":"Budi","password":"rahasia123","role":"picker"}`); status != 201 {
		t.Fatalf("buat pengguna: %d %v", status, body)
	}
	anon.login("picker02", "rahasia123") // akun baru langsung bisa login (AC-F8-02)
}

func itoa(n int) string { return strconv.Itoa(n) }
