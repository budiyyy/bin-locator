package sqlite

import (
	"context"
	"strings"
	"time"

	"bin-locator/backend/internal/domain"
	"bin-locator/backend/internal/usecase"
)

var _ usecase.ItemRepository = (*ItemRepo)(nil)

// ItemRepo mengimplementasikan usecase.ItemRepository di atas tabel items (JOIN racks & zones untuk lokasi).
type ItemRepo struct{ db *DB }

// NewItemRepo membuat ItemRepo.
func NewItemRepo(db *DB) *ItemRepo { return &ItemRepo{db: db} }

// itemSelect mengikuti query acuan docs/erd.md §5 (urutan kolom = scanItem).
const itemSelect = `SELECT i.id, i.sku, i.name, i.barcode, i.level, r.id, r.code, z.id, z.code, z.name, i.created_at, i.updated_at
FROM items i
JOIN racks r ON r.id = i.rack_id
JOIN zones z ON z.id = r.zone_id`

func scanItem(s scanner) (domain.Item, error) {
	var it domain.Item
	var created, updated string
	l := &it.Location
	if err := s.Scan(&it.ID, &it.SKU, &it.Name, &it.Barcode, &l.Level, &l.Rack.ID, &l.Rack.Code,
		&l.Zone.ID, &l.Zone.Code, &l.Zone.Name, &created, &updated); err != nil {
		return domain.Item{}, translateErr(err)
	}
	return it, parseTimes(&it.CreatedAt, &it.UpdatedAt, created, updated)
}

// FindByID mengembalikan domain.ErrNoRecord bila id tidak ada.
func (r *ItemRepo) FindByID(ctx context.Context, id int64) (domain.Item, error) {
	return scanItem(r.db.conn(ctx).QueryRowContext(ctx, itemSelect+` WHERE i.id = ?`, id))
}

// FindByBarcode mencocokkan persis (kolom barcode tanpa NOCASE).
func (r *ItemRepo) FindByBarcode(ctx context.Context, barcode string) (domain.Item, error) {
	return scanItem(r.db.conn(ctx).QueryRowContext(ctx, itemSelect+` WHERE i.barcode = ?`, barcode))
}

// FindBySKU mencocokkan tanpa peka huruf besar/kecil (kolom sku COLLATE NOCASE).
func (r *ItemRepo) FindBySKU(ctx context.Context, sku string) (domain.Item, error) {
	return scanItem(r.db.conn(ctx).QueryRowContext(ctx, itemSelect+` WHERE i.sku = ?`, sku))
}

// ListAll mengembalikan semua barang (kandidat pencarian fuzzy).
func (r *ItemRepo) ListAll(ctx context.Context) ([]domain.Item, error) {
	return queryAll(ctx, r.db, itemSelect+` ORDER BY i.id`, scanItem)
}

// List mengembalikan satu halaman barang urut SKU dan total baris yang cocok dengan filter.
// q = substring (tanpa peka huruf besar/kecil) pada SKU, nama, atau barcode.
func (r *ItemRepo) List(ctx context.Context, f domain.ItemFilter, p domain.PageRequest) ([]domain.Item, int, error) {
	var where []string
	var args []any
	if q := strings.TrimSpace(f.Query); q != "" {
		like := "%" + escapeLike(strings.ToLower(q)) + "%"
		where = append(where, `(lower(i.sku) LIKE ? ESCAPE '\' OR lower(i.name) LIKE ? ESCAPE '\' OR lower(i.barcode) LIKE ? ESCAPE '\')`)
		args = append(args, like, like, like)
	}
	if f.ZoneID != 0 {
		where = append(where, `z.id = ?`)
		args = append(args, f.ZoneID)
	}
	if f.RackID != 0 {
		where = append(where, `r.id = ?`)
		args = append(args, f.RackID)
	}
	cond := ""
	if len(where) > 0 {
		cond = " WHERE " + strings.Join(where, " AND ")
	}

	var total int
	countQ := `SELECT count(*) FROM items i JOIN racks r ON r.id = i.rack_id JOIN zones z ON z.id = r.zone_id` + cond
	if err := r.db.conn(ctx).QueryRowContext(ctx, countQ, args...).Scan(&total); err != nil {
		return nil, 0, translateErr(err)
	}
	items, err := queryAll(ctx, r.db, itemSelect+cond+` ORDER BY i.sku LIMIT ? OFFSET ?`, scanItem,
		append(args, p.PerPage, p.Offset())...)
	return items, total, err
}

// Create menyimpan barang baru lalu membacanya kembali.
func (r *ItemRepo) Create(ctx context.Context, in domain.ItemInput, now time.Time) (domain.Item, error) {
	ts := formatTime(now)
	res, err := r.db.conn(ctx).ExecContext(ctx,
		`INSERT INTO items (sku, name, barcode, rack_id, level, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)`,
		in.SKU, in.Name, in.Barcode, in.RackID, in.Level, ts, ts)
	if err != nil {
		return domain.Item{}, translateErr(err)
	}
	id, err := res.LastInsertId()
	if err != nil {
		return domain.Item{}, err
	}
	return r.FindByID(ctx, id)
}

// Update mengganti seluruh field; domain.ErrNoRecord bila id tidak ada.
func (r *ItemRepo) Update(ctx context.Context, id int64, in domain.ItemInput, now time.Time) (domain.Item, error) {
	res, err := r.db.conn(ctx).ExecContext(ctx,
		`UPDATE items SET sku = ?, name = ?, barcode = ?, rack_id = ?, level = ?, updated_at = ? WHERE id = ?`,
		in.SKU, in.Name, in.Barcode, in.RackID, in.Level, formatTime(now), id)
	if err := affectedOne(res, err); err != nil {
		return domain.Item{}, err
	}
	return r.FindByID(ctx, id)
}

// Delete menghapus barang permanen; domain.ErrNoRecord bila id tidak ada.
func (r *ItemRepo) Delete(ctx context.Context, id int64) error {
	res, err := r.db.conn(ctx).ExecContext(ctx, `DELETE FROM items WHERE id = ?`, id)
	return affectedOne(res, err)
}

// escapeLike meloloskan karakter wildcard LIKE di input pengguna.
func escapeLike(s string) string {
	return strings.NewReplacer(`\`, `\\`, `%`, `\%`, `_`, `\_`).Replace(s)
}
