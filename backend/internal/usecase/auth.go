package usecase

import (
	"context"
	"time"

	"bin-locator/backend/internal/domain"
)

// SessionRepository adalah port penyimpanan sesi login; diimplementasikan di adapter/sqlite.
type SessionRepository interface {
	Create(ctx context.Context, s domain.Session) error
	// FindByTokenHash mengembalikan domain.ErrNoRecord bila tidak ada.
	FindByTokenHash(ctx context.Context, tokenHash string) (domain.Session, error)
	Delete(ctx context.Context, tokenHash string) error
	DeleteByUser(ctx context.Context, userID int64) error
	// DeleteExpired menghapus sesi dengan expires_at <= now.
	DeleteExpired(ctx context.Context, now time.Time) error
}

const (
	msgInvalidCredentials = "Username atau password salah"
	msgAccountInactive    = "Akun Anda dinonaktifkan. Hubungi admin."
	msgUnauthenticated    = "Sesi tidak valid atau sudah berakhir. Silakan login lagi."
)

// AuthService berisi use case login, logout, dan pemeriksaan token (F1, docs/tech.md §3.6).
type AuthService struct {
	users    UserRepository
	sessions SessionRepository
	hasher   PasswordHasher
	tokens   TokenGenerator
	clock    Clock
	ttl      time.Duration
}

// NewAuthService merakit AuthService; ttl = masa berlaku sesi (SESSION_TTL_HOURS).
func NewAuthService(users UserRepository, sessions SessionRepository, hasher PasswordHasher, tokens TokenGenerator, clock Clock, ttl time.Duration) *AuthService {
	return &AuthService{users: users, sessions: sessions, hasher: hasher, tokens: tokens, clock: clock, ttl: ttl}
}

// Login memeriksa username (tanpa peka huruf besar/kecil) & password, memastikan akun aktif,
// membersihkan sesi kedaluwarsa, lalu membuat sesi baru.
func (s *AuthService) Login(ctx context.Context, in domain.LoginInput) (domain.LoginResult, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.LoginResult{}, err
	}
	u, err := s.users.FindByUsername(ctx, in.Username)
	if isNoRecord(err) {
		return domain.LoginResult{}, domain.NewError(domain.CodeInvalidCredentials, msgInvalidCredentials)
	} else if err != nil {
		return domain.LoginResult{}, err
	}
	if !s.hasher.Matches(u.PasswordHash, in.Password) {
		return domain.LoginResult{}, domain.NewError(domain.CodeInvalidCredentials, msgInvalidCredentials)
	}
	if !u.IsActive {
		return domain.LoginResult{}, domain.NewError(domain.CodeAccountInactive, msgAccountInactive)
	}

	now := s.clock.Now()
	if err := s.sessions.DeleteExpired(ctx, now); err != nil {
		return domain.LoginResult{}, err
	}
	token, hash, err := s.tokens.Generate()
	if err != nil {
		return domain.LoginResult{}, err
	}
	sess := domain.Session{TokenHash: hash, UserID: u.ID, CreatedAt: now, ExpiresAt: now.Add(s.ttl)}
	if err := s.sessions.Create(ctx, sess); err != nil {
		return domain.LoginResult{}, err
	}
	return domain.LoginResult{Token: token, ExpiresAt: sess.ExpiresAt, User: u}, nil
}

// Logout menghapus sesi milik token.
func (s *AuthService) Logout(ctx context.Context, token string) error {
	return s.sessions.Delete(ctx, s.tokens.Hash(token))
}

// Authenticate mengembalikan pengguna pemilik token. Token tidak ada, kedaluwarsa, atau milik akun
// nonaktif menjadi UNAUTHENTICATED.
func (s *AuthService) Authenticate(ctx context.Context, token string) (domain.User, error) {
	unauth := domain.NewError(domain.CodeUnauthenticated, msgUnauthenticated)
	if token == "" {
		return domain.User{}, unauth
	}
	hash := s.tokens.Hash(token)
	sess, err := s.sessions.FindByTokenHash(ctx, hash)
	if isNoRecord(err) {
		return domain.User{}, unauth
	} else if err != nil {
		return domain.User{}, err
	}
	if !sess.ExpiresAt.After(s.clock.Now()) {
		_ = s.sessions.Delete(ctx, hash)
		return domain.User{}, unauth
	}
	u, err := s.users.FindByID(ctx, sess.UserID)
	if isNoRecord(err) {
		return domain.User{}, unauth
	} else if err != nil {
		return domain.User{}, err
	}
	if !u.IsActive {
		return domain.User{}, unauth
	}
	return u, nil
}
