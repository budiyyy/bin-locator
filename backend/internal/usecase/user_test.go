package usecase

import (
	"context"
	"testing"
	"time"

	"bin-locator/backend/internal/domain"
)

func newUserServiceForTest() (*UserService, *memStore) {
	m := newMemStore()
	return NewUserService(fakeUserRepo{m}, fakeSessionRepo{m}, fakeHasher{}, fakeTx{}, fixedClock{testNow}), m
}

func TestUserService_Create(t *testing.T) {
	svc, m := newUserServiceForTest()
	ctx := context.Background()
	u, err := svc.Create(ctx, domain.NewUserInput{Username: "Picker02", Name: "Budi", Password: "rahasia123", Role: "picker"})
	if err != nil || u.Username != "picker02" || !u.IsActive || u.PasswordHash != "h:rahasia123" {
		t.Fatalf("dapat %+v, %v", u, err)
	}
	_, err = svc.Create(ctx, domain.NewUserInput{Username: "PICKER02", Name: "x", Password: "rahasia123", Role: "picker"})
	wantCode(t, err, domain.CodeDuplicate, "Username sudah dipakai")
	_, err = svc.Create(ctx, domain.NewUserInput{Username: "ab", Name: "x", Password: "1", Role: "x"})
	wantCode(t, err, domain.CodeValidation, "")
	if len(m.users) != 1 {
		t.Fatal("hanya satu yang boleh tersimpan")
	}
}

func TestUserService_UpdateAturan(t *testing.T) {
	svc, m := newUserServiceForTest()
	admin := seedUser(m, "admin", domain.RoleAdmin, true)
	picker := seedUser(m, "picker", domain.RolePicker, true)
	ctx := context.Background()

	t.Run("tidak boleh menurunkan peran sendiri (AC-F8-08)", func(t *testing.T) {
		_, err := svc.Update(ctx, admin, admin.ID, domain.UpdateUserInput{Name: "A", Role: domain.RolePicker, IsActive: true})
		wantCode(t, err, domain.CodeSelfChange, "Anda tidak bisa menonaktifkan atau mengubah peran akun sendiri")
	})
	t.Run("tidak boleh menonaktifkan diri sendiri", func(t *testing.T) {
		_, err := svc.Update(ctx, admin, admin.ID, domain.UpdateUserInput{Name: "A", Role: domain.RoleAdmin, IsActive: false})
		wantCode(t, err, domain.CodeSelfChange, "")
	})
	t.Run("boleh mengubah nama sendiri", func(t *testing.T) {
		u, err := svc.Update(ctx, admin, admin.ID, domain.UpdateUserInput{Name: "Admin Baru", Role: domain.RoleAdmin, IsActive: true})
		if err != nil || u.Name != "Admin Baru" {
			t.Fatalf("dapat %+v, %v", u, err)
		}
	})
	t.Run("admin aktif terakhir tidak boleh hilang (AC-F8-09)", func(t *testing.T) {
		other := seedUser(m, "admin2", domain.RoleAdmin, false)
		_, err := svc.Update(ctx, other, admin.ID, domain.UpdateUserInput{Name: "A", Role: domain.RolePicker, IsActive: true})
		wantCode(t, err, domain.CodeLastAdmin, "Harus ada minimal satu admin aktif")
		if m.users[admin.ID].Role != domain.RoleAdmin {
			t.Fatal("tidak boleh ada yang berubah")
		}
	})
	t.Run("tidak ada", func(t *testing.T) {
		_, err := svc.Update(ctx, admin, 999, domain.UpdateUserInput{Name: "A", Role: domain.RolePicker, IsActive: true})
		wantCode(t, err, domain.CodeNotFound, msgUserNotFound)
	})
	t.Run("menonaktifkan menghapus sesinya (AC-F8-07)", func(t *testing.T) {
		m.sessions["s1"] = domain.Session{TokenHash: "s1", UserID: picker.ID, ExpiresAt: testNow.Add(time.Hour)}
		m.sessions["s2"] = domain.Session{TokenHash: "s2", UserID: admin.ID, ExpiresAt: testNow.Add(time.Hour)}
		u, err := svc.Update(ctx, admin, picker.ID, domain.UpdateUserInput{Name: "Siti", Role: domain.RolePicker, IsActive: false})
		if err != nil || u.IsActive {
			t.Fatalf("dapat %+v, %v", u, err)
		}
		if _, ok := m.sessions["s1"]; ok {
			t.Fatal("sesi picker harus dihapus")
		}
		if _, ok := m.sessions["s2"]; !ok {
			t.Fatal("sesi pengguna lain tidak boleh dihapus")
		}
	})
}

func TestUserService_UpdatePassword(t *testing.T) {
	svc, m := newUserServiceForTest()
	admin := seedUser(m, "admin", domain.RoleAdmin, true)
	picker := seedUser(m, "picker", domain.RolePicker, true)
	ctx := context.Background()
	m.sessions["s1"] = domain.Session{TokenHash: "s1", UserID: picker.ID}

	u, _ := svc.Update(ctx, admin, picker.ID, domain.UpdateUserInput{Name: "Siti", Role: domain.RolePicker, IsActive: true})
	if u.PasswordHash != "h:rahasia123" || len(m.sessions) != 1 {
		t.Fatal("password nil tidak boleh mengubah password maupun sesi (AC-F8-06)")
	}
	pw := "passwordbaru"
	u, _ = svc.Update(ctx, admin, picker.ID, domain.UpdateUserInput{Name: "Siti", Role: domain.RolePicker, IsActive: true, Password: &pw})
	if u.PasswordHash != "h:passwordbaru" || len(m.sessions) != 0 {
		t.Fatal("ganti password harus mengganti hash dan menghapus sesi")
	}
}

func TestUserService_ListFilter(t *testing.T) {
	svc, m := newUserServiceForTest()
	seedUser(m, "b", domain.RolePicker, true)
	seedUser(m, "a", domain.RolePicker, false)
	inactive := false
	got, _ := svc.List(context.Background(), &inactive)
	if len(got) != 1 || got[0].Username != "a" {
		t.Fatalf("dapat %+v", got)
	}
}
