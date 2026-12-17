package usecase

import (
	"context"
	"testing"
	"time"

	"bin-locator/backend/internal/domain"
)

func newAuthServiceForTest() (*AuthService, *memStore) {
	m := newMemStore()
	n := 0
	return NewAuthService(fakeUserRepo{m}, fakeSessionRepo{m}, fakeHasher{}, fakeTokens{&n}, fixedClock{testNow}, 168*time.Hour), m
}

func TestAuthService_LoginSukses(t *testing.T) {
	svc, m := newAuthServiceForTest()
	seedUser(m, "picker01", domain.RolePicker, true)
	m.sessions["lama"] = domain.Session{TokenHash: "lama", ExpiresAt: testNow.Add(-time.Minute)}

	res, err := svc.Login(context.Background(), domain.LoginInput{Username: " PICKER01 ", Password: "rahasia123"})
	if err != nil {
		t.Fatal(err)
	}
	if res.Token == "" || !res.ExpiresAt.Equal(testNow.Add(7*24*time.Hour)) || res.User.Username != "picker01" {
		t.Fatalf("dapat %+v (AC-F1-01, AC-F1-02)", res)
	}
	if _, ok := m.sessions["sha:"+res.Token]; !ok {
		t.Fatal("hanya hash token yang disimpan")
	}
	if _, ok := m.sessions["lama"]; ok {
		t.Fatal("sesi kedaluwarsa harus dihapus saat login (AC-F1-12)")
	}
}

func TestAuthService_LoginGagal(t *testing.T) {
	svc, m := newAuthServiceForTest()
	seedUser(m, "picker01", domain.RolePicker, true)
	seedUser(m, "picker02", domain.RolePicker, false)
	ctx := context.Background()

	_, err := svc.Login(ctx, domain.LoginInput{Username: "picker01", Password: "salah"})
	wantCode(t, err, domain.CodeInvalidCredentials, "Username atau password salah")
	_, err = svc.Login(ctx, domain.LoginInput{Username: "tidakada", Password: "rahasia123"})
	wantCode(t, err, domain.CodeInvalidCredentials, "Username atau password salah")
	_, err = svc.Login(ctx, domain.LoginInput{Username: "picker02", Password: "rahasia123"})
	wantCode(t, err, domain.CodeAccountInactive, "Akun Anda dinonaktifkan. Hubungi admin.")
	_, err = svc.Login(ctx, domain.LoginInput{Username: "", Password: ""})
	wantCode(t, err, domain.CodeValidation, "")
	if len(m.sessions) != 0 {
		t.Fatal("login gagal tidak boleh membuat sesi")
	}
}

func TestAuthService_AuthenticateDanLogout(t *testing.T) {
	svc, m := newAuthServiceForTest()
	u := seedUser(m, "picker01", domain.RolePicker, true)
	ctx := context.Background()
	res, _ := svc.Login(ctx, domain.LoginInput{Username: "picker01", Password: "rahasia123"})

	if got, err := svc.Authenticate(ctx, res.Token); err != nil || got.ID != u.ID {
		t.Fatalf("dapat %+v, %v", got, err)
	}
	_, err := svc.Authenticate(ctx, "palsu")
	wantCode(t, err, domain.CodeUnauthenticated, "")
	_, err = svc.Authenticate(ctx, "")
	wantCode(t, err, domain.CodeUnauthenticated, "")

	if err := svc.Logout(ctx, res.Token); err != nil {
		t.Fatal(err)
	}
	_, err = svc.Authenticate(ctx, res.Token)
	wantCode(t, err, domain.CodeUnauthenticated, "")
}

func TestAuthService_TokenKedaluwarsaDanAkunNonaktif(t *testing.T) {
	svc, m := newAuthServiceForTest()
	u := seedUser(m, "picker01", domain.RolePicker, true)
	ctx := context.Background()

	m.sessions["sha:old"] = domain.Session{TokenHash: "sha:old", UserID: u.ID, ExpiresAt: testNow}
	_, err := svc.Authenticate(ctx, "old")
	wantCode(t, err, domain.CodeUnauthenticated, "")
	if _, ok := m.sessions["sha:old"]; ok {
		t.Fatal("sesi kedaluwarsa harus dihapus")
	}

	m.sessions["sha:x"] = domain.Session{TokenHash: "sha:x", UserID: u.ID, ExpiresAt: testNow.Add(time.Hour)}
	u.IsActive = false
	m.users[u.ID] = u
	_, err = svc.Authenticate(ctx, "x")
	wantCode(t, err, domain.CodeUnauthenticated, "")
}
