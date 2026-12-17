package sqlite

import (
	"context"
	"database/sql"
	"time"

	"bin-locator/backend/internal/domain"
)

// queryAll menjalankan query lalu memetakan setiap baris dengan scan. Hasil kosong = slice kosong (bukan nil).
func queryAll[T any](ctx context.Context, db *DB, query string, scan func(scanner) (T, error), args ...any) ([]T, error) {
	rows, err := db.conn(ctx).QueryContext(ctx, query, args...)
	if err != nil {
		return nil, translateErr(err)
	}
	defer rows.Close()
	out := []T{}
	for rows.Next() {
		x, err := scan(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, x)
	}
	return out, translateErr(rows.Err())
}

// affectedOne menerjemahkan error Exec dan mengembalikan domain.ErrNoRecord bila tidak ada baris yang kena.
func affectedOne(res sql.Result, err error) error {
	if err != nil {
		return translateErr(err)
	}
	n, err := res.RowsAffected()
	if err != nil {
		return err
	}
	if n == 0 {
		return domain.ErrNoRecord
	}
	return nil
}

// parseTimes mengurai created_at & updated_at.
func parseTimes(created, updated *time.Time, c, u string) error {
	var err error
	if *created, err = parseTime(c); err != nil {
		return err
	}
	*updated, err = parseTime(u)
	return err
}
