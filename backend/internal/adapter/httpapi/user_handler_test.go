package httpapi

import (
	"context"
	"testing"
	"time"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

type fakeUserUseCase struct {
	lastActive *bool
	lastActor  domain.User
	lastUpdate domain.UpdateUserInput
}

func (f *fakeUserUseCase) List(_ context.Context, active *bool) ([]domain.User, error) {
	f.lastActive = active
	return []domain.User{testAdmin, testPicker}, nil
}

func (f *fakeUserUseCase) Create(_ context.Context, in domain.NewUserInput) (domain.User, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.User{}, err
	}
	if in.Username == "picker01" {
		return domain.User{}, domain.Duplicate("username", "Username sudah dipakai")
	}
	return domain.User{ID: 3, Username: in.Username, Name: in.Name, Role: in.Role, IsActive: true, CreatedAt: testTime, UpdatedAt: testTime}, nil
}

func (f *fakeUserUseCase) Update(_ context.Context, actor domain.User, id int64, in domain.UpdateUserInput) (domain.User, error) {
	f.lastActor, f.lastUpdate = actor, in
	if actor.ID == id && in.Role != domain.RoleAdmin {
		return domain.User{}, domain.Conflict(domain.CodeSelfChange, "Anda tidak bisa menonaktifkan atau mengubah peran akun sendiri")
	}
	u := testPicker
	u.Name, u.IsActive = in.Name, in.IsActive
	return u, nil
}

// fakeAuthUseCase untuk handler auth.
type fakeAuthUseCase struct{ loggedOut string }

func (f *fakeAuthUseCase) Login(_ context.Context, in domain.LoginInput) (domain.LoginResult, error) {
	if _, err := in.Clean(); err != nil {
		return domain.LoginResult{}, err
	}
	if in.Password != "rahasia123" {
		return domain.LoginResult{}, domain.NewError(domain.CodeInvalidCredentials, "Username atau password salah")
	}
	return domain.LoginResult{Token: "tok", ExpiresAt: testTime.Add(168 * time.Hour), User: testPicker}, nil
}

func (f *fakeAuthUseCase) Logout(_ context.Context, token string) error {
	f.loggedOut = token
	return nil
}

func TestUserHandler(t *testing.T) {
	uc := &fakeUserUseCase{}
	app := newHandlerApp(NewUserHandler(uc).Register)

	status, body := doAuth(t, app, "GET", "/api/v1/users?is_active=false", "admin", "")
	wantStatus(t, status, 200, body)
	u := body["data"].([]any)[1].(map[string]any)
	if uc.lastActive == nil || *uc.lastActive || u["role"] != "picker" || u["is_active"] != true {
		t.Fatalf("list: %v %v", uc.lastActive, u)
	}
	status, body = doAuth(t, app, "GET", "/api/v1/users?is_active=ya", "admin", "")
	wantErrCode(t, status, body, 400, "VALIDATION_ERROR")
	status, body = doAuth(t, app, "GET", "/api/v1/users", "picker", "")
	wantErrCode(t, status, body, 403, "FORBIDDEN")

	status, body = doAuth(t, app, "POST", "/api/v1/users", "admin", `{"username":"picker02","name":"Budi","password":"rahasia123","role":"picker"}`)
	wantStatus(t, status, 201, body)
	status, body = doAuth(t, app, "POST", "/api/v1/users", "admin", `{"username":"picker01","name":"Siti","password":"rahasia123","role":"picker"}`)
	wantErrCode(t, status, body, 409, "DUPLICATE")

	status, body = doAuth(t, app, "PUT", "/api/v1/users/2", "admin", `{"name":"Siti S.","role":"picker","is_active":false,"password":null}`)
	if status != 200 || uc.lastActor.ID != testAdmin.ID || uc.lastUpdate.Password != nil || uc.lastUpdate.IsActive {
		t.Fatalf("update: %d %v %+v", status, body, uc.lastUpdate)
	}
	status, body = doAuth(t, app, "PUT", "/api/v1/users/1", "admin", `{"name":"A","role":"picker","is_active":true,"password":"passwordbaru"}`)
	wantErrCode(t, status, body, 409, "SELF_CHANGE")
	if uc.lastUpdate.Password == nil || *uc.lastUpdate.Password != "passwordbaru" {
		t.Fatal("password string harus diteruskan")
	}

	status, _ = doAuth(t, app, "DELETE", "/api/v1/users/2", "admin", "")
	if status == 204 || status == 200 {
		t.Fatal("tidak boleh ada endpoint hapus pengguna (AC-F8-10)")
	}
}

func TestAuthHandler(t *testing.T) {
	uc := &fakeAuthUseCase{}
	pass := func(c *fiber.Ctx) error { return c.Next() }
	app := newHandlerApp(NewAuthHandler(uc, pass).Register)

	status, body := doAuth(t, app, "POST", "/api/v1/auth/login", "", `{"username":"picker01","password":"rahasia123"}`)
	wantStatus(t, status, 200, body)
	data := body["data"].(map[string]any)
	if data["token"] != "tok" || data["expires_at"] != "2026-12-23T08:30:00Z" || data["user"].(map[string]any)["username"] != "picker01" {
		t.Fatalf("login: %v", data)
	}

	status, body = doAuth(t, app, "POST", "/api/v1/auth/login", "", `{"username":"picker01","password":"salah"}`)
	if e := wantErrCode(t, status, body, 401, "INVALID_CREDENTIALS"); e["message"] != "Username atau password salah" {
		t.Fatalf("pesan: %v", e)
	}

	status, body = doAuth(t, app, "GET", "/api/v1/auth/me", "picker", "")
	if status != 200 || body["data"].(map[string]any)["name"] != "Siti" {
		t.Fatalf("me: %d %v", status, body)
	}
	status, _ = doAuth(t, app, "POST", "/api/v1/auth/logout", "picker", "")
	if status != 204 || uc.loggedOut != "picker" {
		t.Fatalf("logout: %d %q", status, uc.loggedOut)
	}
	status, body = doAuth(t, app, "POST", "/api/v1/auth/logout", "", "")
	wantErrCode(t, status, body, 401, "UNAUTHENTICATED")
}

func TestAuthHandler_RateLimited(t *testing.T) {
	limit := func(c *fiber.Ctx) error { return fiber.ErrTooManyRequests }
	app := newHandlerApp(NewAuthHandler(&fakeAuthUseCase{}, limit).Register)
	status, body := doAuth(t, app, "POST", "/api/v1/auth/login", "", `{"username":"a","password":"b"}`)
	wantErrCode(t, status, body, 429, "RATE_LIMITED")
}
