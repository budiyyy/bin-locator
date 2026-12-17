package httpapi

import (
	"testing"

	"github.com/gofiber/fiber/v2"
)

func TestGuards(t *testing.T) {
	ok := func(c *fiber.Ctx) error { return c.JSON(fiber.Map{"user": currentUser(c).Username}) }
	app := newHandlerApp(func(r fiber.Router, g Guards) {
		r.Get("/publik", ok)
		r.Get("/login", g.login(ok)...)
		r.Get("/admin", g.admin(ok)...)
	})

	t.Run("route publik tanpa token", func(t *testing.T) {
		status, body := doAuth(t, app, "GET", "/api/v1/publik", "", "")
		wantStatus(t, status, 200, body)
	})
	t.Run("tanpa header = 401 UNAUTHENTICATED", func(t *testing.T) {
		status, body := doAuth(t, app, "GET", "/api/v1/login", "", "")
		wantErrCode(t, status, body, 401, "UNAUTHENTICATED")
	})
	t.Run("token salah = 401", func(t *testing.T) {
		status, body := doAuth(t, app, "GET", "/api/v1/login", "palsu", "")
		wantErrCode(t, status, body, 401, "UNAUTHENTICATED")
	})
	t.Run("picker boleh route login, user ada di Locals", func(t *testing.T) {
		status, body := doAuth(t, app, "GET", "/api/v1/login", "picker", "")
		if status != 200 || body["user"] != "picker01" {
			t.Fatalf("dapat %d %v", status, body)
		}
	})
	t.Run("picker ke route admin = 403 FORBIDDEN (AC-F1-10)", func(t *testing.T) {
		status, body := doAuth(t, app, "GET", "/api/v1/admin", "picker", "")
		wantErrCode(t, status, body, 403, "FORBIDDEN")
	})
	t.Run("admin boleh route admin", func(t *testing.T) {
		status, body := doAuth(t, app, "GET", "/api/v1/admin", "admin", "")
		wantStatus(t, status, 200, body)
	})
}

func TestBearerToken(t *testing.T) {
	cases := map[string]string{"Bearer abc": "abc", "bearer  abc ": "abc", "Basic abc": "", "": "", "Bearer": ""}
	for in, want := range cases {
		if got := bearerToken(in); got != want {
			t.Fatalf("bearerToken(%q) ingin %q, dapat %q", in, want, got)
		}
	}
}
