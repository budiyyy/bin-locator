package httpapi

import (
	"context"
	"strconv"
	"strings"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// Authenticator memeriksa token sesi; dipenuhi *usecase.AuthService.
type Authenticator interface {
	Authenticate(ctx context.Context, token string) (domain.User, error)
}

const (
	localUser  = "user"
	localToken = "token"
)

// RequireAuth membaca "Authorization: Bearer <token>", memeriksanya lewat use case, lalu menaruh
// pengguna di c.Locals. Header tidak ada / token tidak valid menjadi 401 UNAUTHENTICATED (docs/tech.md §3.6).
func RequireAuth(auth Authenticator) fiber.Handler {
	return func(c *fiber.Ctx) error {
		token := bearerToken(c.Get(fiber.HeaderAuthorization))
		u, err := auth.Authenticate(c.UserContext(), token)
		if err != nil {
			return err
		}
		c.Locals(localUser, u)
		c.Locals(localToken, token)
		return c.Next()
	}
}

// RequireAdmin menolak pengguna yang bukan admin dengan 403 FORBIDDEN. Dipasang setelah RequireAuth.
func RequireAdmin() fiber.Handler {
	return func(c *fiber.Ctx) error {
		if u, ok := c.Locals(localUser).(domain.User); !ok || u.Role != domain.RoleAdmin {
			return domain.NewError(domain.CodeForbidden, "Anda tidak memiliki akses ke fitur ini")
		}
		return c.Next()
	}
}

// Guards memasang akses per route (conventions §6): route publik tanpa guard.
type Guards struct {
	Auth  fiber.Handler // RequireAuth
	Admin fiber.Handler // RequireAdmin
}

// login: picker maupun admin.
func (g Guards) login(h fiber.Handler) []fiber.Handler { return []fiber.Handler{g.Auth, h} }

// admin: hanya admin.
func (g Guards) admin(h fiber.Handler) []fiber.Handler { return []fiber.Handler{g.Auth, g.Admin, h} }

func bearerToken(header string) string {
	scheme, token, ok := strings.Cut(strings.TrimSpace(header), " ")
	if !ok || !strings.EqualFold(scheme, "Bearer") {
		return ""
	}
	return strings.TrimSpace(token)
}

// currentUser mengembalikan pengguna yang sudah diverifikasi RequireAuth.
func currentUser(c *fiber.Ctx) domain.User {
	u, _ := c.Locals(localUser).(domain.User)
	return u
}

// queryInt membaca parameter query bilangan bulat; nil bila tidak dikirim.
func queryInt(c *fiber.Ctx, name, label string) (*int, error) {
	raw := strings.TrimSpace(c.Query(name))
	if raw == "" {
		return nil, nil
	}
	n, err := strconv.Atoi(raw)
	if err != nil {
		return nil, domain.FieldError(name, label+" harus berupa angka")
	}
	return &n, nil
}

// queryID membaca parameter query id (mis. zone_id); 0 bila tidak dikirim.
func queryID(c *fiber.Ctx, name, label string) (int64, error) {
	raw := strings.TrimSpace(c.Query(name))
	if raw == "" {
		return 0, nil
	}
	n, err := strconv.ParseInt(raw, 10, 64)
	if err != nil || n < 1 {
		return 0, domain.FieldError(name, label+" tidak valid")
	}
	return n, nil
}
