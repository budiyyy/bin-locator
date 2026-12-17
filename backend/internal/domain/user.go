package domain

import (
	"strings"
	"time"
	"unicode/utf8"
)

// Role adalah peran pengguna.
type Role string

const (
	RolePicker Role = "picker"
	RoleAdmin  Role = "admin"
)

// Valid bernilai true untuk picker atau admin.
func (r Role) Valid() bool { return r == RolePicker || r == RoleAdmin }

// User adalah akun pengguna. Akun tidak pernah dihapus, hanya dinonaktifkan (docs/erd.md §2.1).
type User struct {
	ID           int64
	Username     string
	Name         string
	PasswordHash string
	Role         Role
	IsActive     bool
	CreatedAt    time.Time
	UpdatedAt    time.Time
}

// IsActiveAdmin bernilai true untuk admin yang aktif.
func (u User) IsActiveAdmin() bool { return u.Role == RoleAdmin && u.IsActive }

// NewUserInput berisi field POST /users. Akun baru selalu aktif.
type NewUserInput struct {
	Username string
	Name     string
	Password string
	Role     Role
}

// Clean: username 3–30 karakter a-z 0-9 . _ - (disimpan huruf kecil), nama 1–100,
// password 8–72, peran picker/admin (AC-F8-03).
func (in NewUserInput) Clean() (NewUserInput, error) {
	in.Username = strings.ToLower(strings.TrimSpace(in.Username))
	in.Name = strings.TrimSpace(in.Name)
	in.Role = Role(strings.TrimSpace(string(in.Role)))

	errs := FieldErrors{}
	checkUsername(errs, in.Username)
	checkText(errs, "name", "Nama", in.Name, 100)
	checkPassword(errs, in.Password)
	if !in.Role.Valid() {
		errs.Add("role", "Peran harus picker atau admin")
	}
	return in, errs.Err()
}

// UpdateUserInput berisi field PUT /users/{id}. Password nil = tidak diubah.
type UpdateUserInput struct {
	Name     string
	Role     Role
	IsActive bool
	Password *string
}

// Clean memvalidasi field yang bisa diubah; username tidak bisa diubah.
func (in UpdateUserInput) Clean() (UpdateUserInput, error) {
	in.Name = strings.TrimSpace(in.Name)
	in.Role = Role(strings.TrimSpace(string(in.Role)))

	errs := FieldErrors{}
	checkText(errs, "name", "Nama", in.Name, 100)
	if !in.Role.Valid() {
		errs.Add("role", "Peran harus picker atau admin")
	}
	if in.Password != nil {
		checkPassword(errs, *in.Password)
	}
	return in, errs.Err()
}

// LoginInput berisi body POST /auth/login.
type LoginInput struct {
	Username string
	Password string
}

// Clean: username di-trim; keduanya wajib diisi.
func (in LoginInput) Clean() (LoginInput, error) {
	in.Username = strings.TrimSpace(in.Username)
	errs := FieldErrors{}
	if in.Username == "" {
		errs.Add("username", "Username wajib diisi")
	}
	if in.Password == "" {
		errs.Add("password", "Password wajib diisi")
	}
	return in, errs.Err()
}

func checkUsername(errs FieldErrors, u string) {
	n := utf8.RuneCountInString(u)
	if n == 0 {
		errs.Add("username", "Username wajib diisi")
		return
	}
	if n < 3 || n > 30 {
		errs.Add("username", "Username harus 3–30 karakter")
	}
	for _, r := range u {
		if (r < 'a' || r > 'z') && (r < '0' || r > '9') && r != '.' && r != '_' && r != '-' {
			errs.Add("username", "Username hanya boleh huruf a-z, angka, titik, garis bawah, dan strip")
			return
		}
	}
}

func checkPassword(errs FieldErrors, p string) {
	if n := utf8.RuneCountInString(p); n < 8 || n > 72 {
		errs.Add("password", "Password harus 8–72 karakter")
	}
}

// Session adalah sesi login; hanya hash token yang disimpan (docs/erd.md §2.2).
type Session struct {
	TokenHash string
	UserID    int64
	CreatedAt time.Time
	ExpiresAt time.Time
}

// LoginResult adalah hasil login yang berhasil. Token asli hanya dikirim sekali ke klien.
type LoginResult struct {
	Token     string
	ExpiresAt time.Time
	User      User
}
