package usecase

import (
	"context"
	"errors"
	"time"

	"bin-locator/backend/internal/domain"
)

// Port lintas fitur. Port repository didefinisikan di file fiturnya (mis. ItemRepository di item.go).

// Clock memberi waktu sekarang; diganti jam tetap di test.
type Clock interface {
	Now() time.Time
}

// SystemClock adalah Clock yang memakai jam sistem (UTC).
type SystemClock struct{}

// Now mengembalikan waktu sekarang dalam UTC.
func (SystemClock) Now() time.Time { return time.Now().UTC() }

// PasswordHasher membuat & memeriksa hash password (bcrypt di adapter/security).
type PasswordHasher interface {
	Hash(password string) (string, error)
	// Matches bernilai true bila password cocok dengan hash.
	Matches(hash, password string) bool
}

// TokenGenerator membuat token sesi acak dan menghitung hash-nya (adapter/security).
type TokenGenerator interface {
	// Generate mengembalikan token asli (dikirim sekali ke klien) dan hash-nya (disimpan).
	Generate() (token, hash string, err error)
	// Hash menghitung hash token yang dikirim klien.
	Hash(token string) string
}

// TxManager menjalankan fn dalam satu transaksi. Repository yang dipanggil dengan ctx milik fn
// otomatis memakai transaksi tersebut.
type TxManager interface {
	WithinTx(ctx context.Context, fn func(ctx context.Context) error) error
}

// notFoundIf mengubah domain.ErrNoRecord menjadi NOT_FOUND dengan pesan msg; error lain diteruskan.
func notFoundIf(err error, msg string) error {
	if errors.Is(err, domain.ErrNoRecord) {
		return domain.NotFound(msg)
	}
	return err
}

// isNoRecord bernilai true bila err adalah domain.ErrNoRecord.
func isNoRecord(err error) bool { return errors.Is(err, domain.ErrNoRecord) }
