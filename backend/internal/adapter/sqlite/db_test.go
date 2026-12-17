package sqlite

import (
	"context"
	"database/sql"
	"errors"
	"testing"

	"bin-locator/backend/internal/domain"
)

// newTestDB membuka SQLite in-memory yang sudah dimigrasi. Dipakai semua test repository.
func newTestDB(t *testing.T) *DB {
	t.Helper()
	db, err := Open(":memory:")
	if err != nil {
		t.Fatalf("open: %v", err)
	}
	t.Cleanup(func() { _ = db.Close() })
	if err := db.Migrate(context.Background()); err != nil {
		t.Fatalf("migrate: %v", err)
	}
	return db
}

func TestMigrateIdempotent(t *testing.T) {
	db := newTestDB(t)
	if err := db.Migrate(context.Background()); err != nil {
		t.Fatalf("migrasi kedua harus no-op, dapat %v", err)
	}
}

func TestForeignKeysAktif(t *testing.T) {
	db := newTestDB(t)
	var on int
	if err := db.sql.QueryRow("PRAGMA foreign_keys").Scan(&on); err != nil || on != 1 {
		t.Fatalf("foreign_keys harus 1, dapat %d (%v)", on, err)
	}
}

func TestWithinTxRollback(t *testing.T) {
	db := newTestDB(t)
	ctx := context.Background()
	boom := errors.New("gagal")

	err := db.WithinTx(ctx, func(ctx context.Context) error {
		if _, err := db.conn(ctx).ExecContext(ctx, "CREATE TABLE tx_probe (x INTEGER)"); err != nil {
			return err
		}
		return boom
	})
	if !errors.Is(err, boom) {
		t.Fatalf("ingin error fn, dapat %v", err)
	}

	var n int
	_ = db.sql.QueryRow("SELECT count(*) FROM sqlite_master WHERE name = 'tx_probe'").Scan(&n)
	if n != 0 {
		t.Fatal("tabel harus ikut di-rollback")
	}
}

func TestTranslateErr(t *testing.T) {
	if !errors.Is(translateErr(sql.ErrNoRows), domain.ErrNoRecord) {
		t.Fatal("sql.ErrNoRows harus menjadi domain.ErrNoRecord")
	}

	db := newTestDB(t)
	ctx := context.Background()
	if _, err := db.sql.ExecContext(ctx, "CREATE TABLE uniq_probe (v TEXT UNIQUE)"); err != nil {
		t.Fatal(err)
	}
	_, _ = db.sql.ExecContext(ctx, "INSERT INTO uniq_probe VALUES ('a')")
	_, err := db.sql.ExecContext(ctx, "INSERT INTO uniq_probe VALUES ('a')")
	if got := domain.CodeOf(translateErr(err)); got != domain.CodeDuplicate {
		t.Fatalf("UNIQUE harus menjadi DUPLICATE, dapat %q (%v)", got, err)
	}
}
