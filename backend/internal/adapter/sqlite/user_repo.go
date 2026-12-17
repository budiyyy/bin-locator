package sqlite

import (
	"context"
	"time"

	"bin-locator/backend/internal/domain"
	"bin-locator/backend/internal/usecase"
)

var (
	_ usecase.UserRepository    = (*UserRepo)(nil)
	_ usecase.SessionRepository = (*SessionRepo)(nil)
)

// UserRepo mengimplementasikan usecase.UserRepository di atas tabel users.
type UserRepo struct{ db *DB }

// NewUserRepo membuat UserRepo.
func NewUserRepo(db *DB) *UserRepo { return &UserRepo{db: db} }

const userSelect = `SELECT id, username, name, password_hash, role, is_active, created_at, updated_at FROM users`

func scanUser(s scanner) (domain.User, error) {
	var u domain.User
	var role, created, updated string
	if err := s.Scan(&u.ID, &u.Username, &u.Name, &u.PasswordHash, &role, &u.IsActive, &created, &updated); err != nil {
		return domain.User{}, translateErr(err)
	}
	u.Role = domain.Role(role)
	return u, parseTimes(&u.CreatedAt, &u.UpdatedAt, created, updated)
}

// List mengembalikan pengguna urut username; isActive nil = semua.
func (r *UserRepo) List(ctx context.Context, isActive *bool) ([]domain.User, error) {
	if isActive == nil {
		return queryAll(ctx, r.db, userSelect+` ORDER BY username`, scanUser)
	}
	return queryAll(ctx, r.db, userSelect+` WHERE is_active = ? ORDER BY username`, scanUser, *isActive)
}

// FindByID mengembalikan domain.ErrNoRecord bila id tidak ada.
func (r *UserRepo) FindByID(ctx context.Context, id int64) (domain.User, error) {
	return scanUser(r.db.conn(ctx).QueryRowContext(ctx, userSelect+` WHERE id = ?`, id))
}

// FindByUsername mencari tanpa peka huruf besar/kecil (kolom COLLATE NOCASE).
func (r *UserRepo) FindByUsername(ctx context.Context, username string) (domain.User, error) {
	return scanUser(r.db.conn(ctx).QueryRowContext(ctx, userSelect+` WHERE username = ?`, username))
}

// Create menyimpan akun baru yang aktif.
func (r *UserRepo) Create(ctx context.Context, in domain.NewUserInput, passwordHash string, now time.Time) (domain.User, error) {
	ts := formatTime(now)
	res, err := r.db.conn(ctx).ExecContext(ctx,
		`INSERT INTO users (username, name, password_hash, role, is_active, created_at, updated_at) VALUES (?, ?, ?, ?, 1, ?, ?)`,
		in.Username, in.Name, passwordHash, string(in.Role), ts, ts)
	if err != nil {
		return domain.User{}, translateErr(err)
	}
	id, err := res.LastInsertId()
	if err != nil {
		return domain.User{}, err
	}
	return r.FindByID(ctx, id)
}

// Update menyimpan name, role, is_active, password_hash, dan updated_at.
func (r *UserRepo) Update(ctx context.Context, u domain.User) (domain.User, error) {
	res, err := r.db.conn(ctx).ExecContext(ctx,
		`UPDATE users SET name = ?, role = ?, is_active = ?, password_hash = ?, updated_at = ? WHERE id = ?`,
		u.Name, string(u.Role), u.IsActive, u.PasswordHash, formatTime(u.UpdatedAt), u.ID)
	if err := affectedOne(res, err); err != nil {
		return domain.User{}, err
	}
	return r.FindByID(ctx, u.ID)
}

// CountActiveAdmins menghitung admin yang aktif.
func (r *UserRepo) CountActiveAdmins(ctx context.Context) (int, error) {
	var n int
	err := r.db.conn(ctx).QueryRowContext(ctx, `SELECT count(*) FROM users WHERE role = 'admin' AND is_active = 1`).Scan(&n)
	return n, translateErr(err)
}

// SessionRepo mengimplementasikan usecase.SessionRepository di atas tabel sessions.
type SessionRepo struct{ db *DB }

// NewSessionRepo membuat SessionRepo.
func NewSessionRepo(db *DB) *SessionRepo { return &SessionRepo{db: db} }

// Create menyimpan sesi (hanya hash token).
func (r *SessionRepo) Create(ctx context.Context, s domain.Session) error {
	_, err := r.db.conn(ctx).ExecContext(ctx,
		`INSERT INTO sessions (token_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)`,
		s.TokenHash, s.UserID, formatTime(s.CreatedAt), formatTime(s.ExpiresAt))
	return translateErr(err)
}

// FindByTokenHash mengembalikan domain.ErrNoRecord bila tidak ada.
func (r *SessionRepo) FindByTokenHash(ctx context.Context, tokenHash string) (domain.Session, error) {
	var s domain.Session
	var created, expires string
	err := r.db.conn(ctx).QueryRowContext(ctx,
		`SELECT token_hash, user_id, created_at, expires_at FROM sessions WHERE token_hash = ?`, tokenHash).
		Scan(&s.TokenHash, &s.UserID, &created, &expires)
	if err != nil {
		return domain.Session{}, translateErr(err)
	}
	return s, parseTimes(&s.CreatedAt, &s.ExpiresAt, created, expires)
}

// Delete menghapus satu sesi (tidak error bila sudah tidak ada).
func (r *SessionRepo) Delete(ctx context.Context, tokenHash string) error {
	_, err := r.db.conn(ctx).ExecContext(ctx, `DELETE FROM sessions WHERE token_hash = ?`, tokenHash)
	return translateErr(err)
}

// DeleteByUser menghapus semua sesi seorang pengguna.
func (r *SessionRepo) DeleteByUser(ctx context.Context, userID int64) error {
	_, err := r.db.conn(ctx).ExecContext(ctx, `DELETE FROM sessions WHERE user_id = ?`, userID)
	return translateErr(err)
}

// DeleteExpired menghapus sesi dengan expires_at <= now. Waktu RFC3339 UTC bisa dibandingkan sebagai teks.
func (r *SessionRepo) DeleteExpired(ctx context.Context, now time.Time) error {
	_, err := r.db.conn(ctx).ExecContext(ctx, `DELETE FROM sessions WHERE expires_at <= ?`, formatTime(now))
	return translateErr(err)
}
