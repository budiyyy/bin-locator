package sqlite

import (
	"context"
	"database/sql"
	"embed"
	"errors"
	"fmt"
	"io/fs"
	"sort"
	"strconv"
	"strings"
	"time"

	"modernc.org/sqlite"
	sqlite3 "modernc.org/sqlite/lib"

	"bin-locator/backend/internal/domain"
)

//go:embed migrations
var migrationsFS embed.FS

// DB membungkus koneksi SQLite dan mengimplementasikan usecase.TxManager.
type DB struct {
	sql *sql.DB
}

// Open membuka file SQLite (atau ":memory:") dengan PRAGMA wajib dari docs/tech.md §3.5.
func Open(path string) (*DB, error) {
	dsn := path + "?_pragma=foreign_keys(1)&_pragma=journal_mode(WAL)&_pragma=busy_timeout(5000)"
	conn, err := sql.Open("sqlite", dsn)
	if err != nil {
		return nil, fmt.Errorf("buka database: %w", err)
	}
	// Satu koneksi: penulisan sederhana tanpa konflik lock, dan :memory: tetap satu database.
	conn.SetMaxOpenConns(1)
	if err := conn.Ping(); err != nil {
		_ = conn.Close()
		return nil, fmt.Errorf("ping database: %w", err)
	}
	return &DB{sql: conn}, nil
}

// Close menutup koneksi.
func (d *DB) Close() error { return d.sql.Close() }

// Migrate menjalankan file migrations/NNNN_*.sql yang nomornya > PRAGMA user_version.
func (d *DB) Migrate(ctx context.Context) error {
	entries, err := fs.ReadDir(migrationsFS, "migrations")
	if err != nil {
		return fmt.Errorf("baca folder migrasi: %w", err)
	}
	type migration struct {
		version int
		name    string
	}
	var list []migration
	for _, e := range entries {
		if e.IsDir() || !strings.HasSuffix(e.Name(), ".sql") {
			continue
		}
		prefix, _, _ := strings.Cut(e.Name(), "_")
		v, err := strconv.Atoi(prefix)
		if err != nil || v < 1 {
			return fmt.Errorf("nama migrasi %q harus diawali nomor, mis. 0001_create_items.sql", e.Name())
		}
		list = append(list, migration{v, e.Name()})
	}
	sort.Slice(list, func(i, j int) bool { return list[i].version < list[j].version })

	var current int
	if err := d.sql.QueryRowContext(ctx, "PRAGMA user_version").Scan(&current); err != nil {
		return fmt.Errorf("baca user_version: %w", err)
	}
	for _, m := range list {
		if m.version <= current {
			continue
		}
		body, err := fs.ReadFile(migrationsFS, "migrations/"+m.name)
		if err != nil {
			return err
		}
		err = d.WithinTx(ctx, func(ctx context.Context) error {
			q := d.conn(ctx)
			if _, err := q.ExecContext(ctx, string(body)); err != nil {
				return err
			}
			_, err := q.ExecContext(ctx, fmt.Sprintf("PRAGMA user_version = %d", m.version))
			return err
		})
		if err != nil {
			return fmt.Errorf("migrasi %s: %w", m.name, err)
		}
	}
	return nil
}

// querier adalah bagian *sql.DB / *sql.Tx yang dipakai repository.
type querier interface {
	ExecContext(ctx context.Context, query string, args ...any) (sql.Result, error)
	QueryContext(ctx context.Context, query string, args ...any) (*sql.Rows, error)
	QueryRowContext(ctx context.Context, query string, args ...any) *sql.Row
}

type txKey struct{}

// conn mengembalikan transaksi aktif di ctx bila ada, atau koneksi biasa.
// Repository WAJIB memakai ini; memakai d.sql langsung di dalam transaksi akan deadlock (1 koneksi).
func (d *DB) conn(ctx context.Context) querier {
	if tx, ok := ctx.Value(txKey{}).(*sql.Tx); ok {
		return tx
	}
	return d.sql
}

// WithinTx menjalankan fn dalam satu transaksi; transaksi bersarang memakai transaksi luar.
func (d *DB) WithinTx(ctx context.Context, fn func(ctx context.Context) error) error {
	if _, ok := ctx.Value(txKey{}).(*sql.Tx); ok {
		return fn(ctx)
	}
	tx, err := d.sql.BeginTx(ctx, nil)
	if err != nil {
		return err
	}
	if err := fn(context.WithValue(ctx, txKey{}, tx)); err != nil {
		_ = tx.Rollback()
		return err
	}
	return tx.Commit()
}

const timeLayout = time.RFC3339

func formatTime(t time.Time) string { return t.UTC().Format(timeLayout) }

func parseTime(s string) (time.Time, error) { return time.Parse(timeLayout, s) }

// translateErr mengubah error driver menjadi error domain. Tidak ada error SQL yang keluar dari paket ini
// tanpa melewati fungsi ini.
func translateErr(err error) error {
	if err == nil {
		return nil
	}
	if errors.Is(err, sql.ErrNoRows) {
		return domain.ErrNoRecord
	}
	var se *sqlite.Error
	if errors.As(err, &se) {
		switch se.Code() {
		case sqlite3.SQLITE_CONSTRAINT_UNIQUE, sqlite3.SQLITE_CONSTRAINT_PRIMARYKEY:
			// Jaring pengaman: use case seharusnya sudah mengecek dan memberi pesan per field.
			return domain.NewError(domain.CodeDuplicate, "Data sudah ada")
		case sqlite3.SQLITE_CONSTRAINT_FOREIGNKEY:
			return domain.InUse("Data masih dipakai atau terkait data yang tidak ada")
		case sqlite3.SQLITE_CONSTRAINT_TRIGGER:
			// ON DELETE RESTRICT dilaporkan SQLite sebagai CONSTRAINT_TRIGGER dengan pesan FOREIGN KEY.
			if strings.Contains(se.Error(), "FOREIGN KEY") {
				return domain.InUse("Data masih dipakai atau terkait data yang tidak ada")
			}
		}
	}
	return err
}
