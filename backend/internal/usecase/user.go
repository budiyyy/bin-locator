package usecase

import (
	"context"
	"time"

	"bin-locator/backend/internal/domain"
)

// UserRepository adalah port penyimpanan pengguna; diimplementasikan di adapter/sqlite.
type UserRepository interface {
	// List mengembalikan pengguna urut username; isActive nil = semua.
	List(ctx context.Context, isActive *bool) ([]domain.User, error)
	// FindByID mengembalikan domain.ErrNoRecord bila id tidak ada.
	FindByID(ctx context.Context, id int64) (domain.User, error)
	// FindByUsername mencari tanpa peka huruf besar/kecil; domain.ErrNoRecord bila tidak ada.
	FindByUsername(ctx context.Context, username string) (domain.User, error)
	Create(ctx context.Context, in domain.NewUserInput, passwordHash string, now time.Time) (domain.User, error)
	// Update menyimpan name, role, is_active, password_hash, updated_at dari u.
	Update(ctx context.Context, u domain.User) (domain.User, error)
	// CountActiveAdmins menghitung admin yang aktif.
	CountActiveAdmins(ctx context.Context) (int, error)
}

const msgUserNotFound = "Pengguna tidak ditemukan"

// UserService berisi use case pengguna (F8). Akun tidak pernah dihapus, hanya dinonaktifkan.
type UserService struct {
	users    UserRepository
	sessions SessionRepository
	hasher   PasswordHasher
	tx       TxManager
	clock    Clock
}

// NewUserService merakit UserService.
func NewUserService(users UserRepository, sessions SessionRepository, hasher PasswordHasher, tx TxManager, clock Clock) *UserService {
	return &UserService{users: users, sessions: sessions, hasher: hasher, tx: tx, clock: clock}
}

// List mengembalikan pengguna; isActive nil = semua.
func (s *UserService) List(ctx context.Context, isActive *bool) ([]domain.User, error) {
	return s.users.List(ctx, isActive)
}

// Create membuat akun baru yang langsung aktif (AC-F8-02).
func (s *UserService) Create(ctx context.Context, in domain.NewUserInput) (domain.User, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.User{}, err
	}
	var out domain.User
	err = s.tx.WithinTx(ctx, func(ctx context.Context) error {
		if _, err := s.users.FindByUsername(ctx, in.Username); err == nil {
			return domain.Duplicate("username", "Username sudah dipakai")
		} else if !isNoRecord(err) {
			return err
		}
		hash, err := s.hasher.Hash(in.Password)
		if err != nil {
			return err
		}
		out, err = s.users.Create(ctx, in, hash, s.clock.Now())
		return err
	})
	return out, err
}

// Update mengubah nama, peran, status aktif, dan (opsional) password pengguna id oleh actor.
// Aturan: tidak boleh mengubah peran/menonaktifkan akun sendiri (SELF_CHANGE), harus tersisa minimal
// satu admin aktif (LAST_ADMIN), dan ganti password/nonaktifkan menghapus semua sesi pengguna itu.
func (s *UserService) Update(ctx context.Context, actor domain.User, id int64, in domain.UpdateUserInput) (domain.User, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.User{}, err
	}
	var out domain.User
	err = s.tx.WithinTx(ctx, func(ctx context.Context) error {
		u, err := s.users.FindByID(ctx, id)
		if err != nil {
			return notFoundIf(err, msgUserNotFound)
		}
		staysActiveAdmin := in.Role == domain.RoleAdmin && in.IsActive
		if actor.ID == id && (in.Role != u.Role || in.IsActive != u.IsActive) {
			return domain.Conflict(domain.CodeSelfChange, "Anda tidak bisa menonaktifkan atau mengubah peran akun sendiri")
		}
		if u.IsActiveAdmin() && !staysActiveAdmin {
			n, err := s.users.CountActiveAdmins(ctx)
			if err != nil {
				return err
			}
			if n <= 1 {
				return domain.Conflict(domain.CodeLastAdmin, "Harus ada minimal satu admin aktif")
			}
		}

		dropSessions := !in.IsActive
		u.Name, u.Role, u.IsActive, u.UpdatedAt = in.Name, in.Role, in.IsActive, s.clock.Now()
		if in.Password != nil {
			if u.PasswordHash, err = s.hasher.Hash(*in.Password); err != nil {
				return err
			}
			dropSessions = true
		}
		if out, err = s.users.Update(ctx, u); err != nil {
			return notFoundIf(err, msgUserNotFound)
		}
		if dropSessions {
			return s.sessions.DeleteByUser(ctx, id)
		}
		return nil
	})
	return out, err
}
