package sqlite

import (
	"context"
	"time"

	"bin-locator/backend/internal/domain"
	"bin-locator/backend/internal/usecase"
)

var _ usecase.RackRepository = (*RackRepo)(nil)

// RackRepo mengimplementasikan usecase.RackRepository di atas tabel racks.
type RackRepo struct{ db *DB }

// NewRackRepo membuat RackRepo.
func NewRackRepo(db *DB) *RackRepo { return &RackRepo{db: db} }

// rackSelect mengambil rak beserta ringkasan zona & jumlah barang (urutan kolom = scanRack).
const rackSelect = `SELECT r.id, z.id, z.code, z.name, r.code, r.grid_x, r.grid_y, r.created_at, r.updated_at,
       (SELECT count(*) FROM items i WHERE i.rack_id = r.id)
FROM racks r JOIN zones z ON z.id = r.zone_id`

func scanRack(s scanner) (domain.Rack, error) {
	var x domain.Rack
	var created, updated string
	if err := s.Scan(&x.ID, &x.Zone.ID, &x.Zone.Code, &x.Zone.Name, &x.Code, &x.X, &x.Y, &created, &updated, &x.ItemCount); err != nil {
		return domain.Rack{}, translateErr(err)
	}
	return x, parseTimes(&x.CreatedAt, &x.UpdatedAt, created, updated)
}

// List mengembalikan rak urut kode zona lalu kode rak; zoneID 0 = semua.
func (r *RackRepo) List(ctx context.Context, zoneID int64) ([]domain.Rack, error) {
	if zoneID == 0 {
		return queryAll(ctx, r.db, rackSelect+` ORDER BY z.code, r.code`, scanRack)
	}
	return queryAll(ctx, r.db, rackSelect+` WHERE r.zone_id = ? ORDER BY z.code, r.code`, scanRack, zoneID)
}

// FindByID mengembalikan domain.ErrNoRecord bila id tidak ada.
func (r *RackRepo) FindByID(ctx context.Context, id int64) (domain.Rack, error) {
	return scanRack(r.db.conn(ctx).QueryRowContext(ctx, rackSelect+` WHERE r.id = ?`, id))
}

// FindByZoneAndCode mengembalikan domain.ErrNoRecord bila tidak ada.
func (r *RackRepo) FindByZoneAndCode(ctx context.Context, zoneID int64, code string) (domain.Rack, error) {
	return scanRack(r.db.conn(ctx).QueryRowContext(ctx, rackSelect+` WHERE r.zone_id = ? AND r.code = ?`, zoneID, code))
}

// FindByCell mengembalikan rak di sel (x, y), atau domain.ErrNoRecord.
func (r *RackRepo) FindByCell(ctx context.Context, x, y int) (domain.Rack, error) {
	return scanRack(r.db.conn(ctx).QueryRowContext(ctx, rackSelect+` WHERE r.grid_x = ? AND r.grid_y = ?`, x, y))
}

// Create menyimpan rak baru lalu membacanya kembali.
func (r *RackRepo) Create(ctx context.Context, in domain.RackInput, now time.Time) (domain.Rack, error) {
	ts := formatTime(now)
	res, err := r.db.conn(ctx).ExecContext(ctx,
		`INSERT INTO racks (zone_id, code, grid_x, grid_y, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)`,
		in.ZoneID, in.Code, in.X, in.Y, ts, ts)
	if err != nil {
		return domain.Rack{}, translateErr(err)
	}
	id, err := res.LastInsertId()
	if err != nil {
		return domain.Rack{}, err
	}
	return r.FindByID(ctx, id)
}

// Update mengganti seluruh field; domain.ErrNoRecord bila id tidak ada.
func (r *RackRepo) Update(ctx context.Context, id int64, in domain.RackInput, now time.Time) (domain.Rack, error) {
	res, err := r.db.conn(ctx).ExecContext(ctx,
		`UPDATE racks SET zone_id = ?, code = ?, grid_x = ?, grid_y = ?, updated_at = ? WHERE id = ?`,
		in.ZoneID, in.Code, in.X, in.Y, formatTime(now), id)
	if err := affectedOne(res, err); err != nil {
		return domain.Rack{}, err
	}
	return r.FindByID(ctx, id)
}

// Delete menghapus rak; domain.ErrNoRecord bila id tidak ada. FK RESTRICT menolak rak yang masih dipakai.
func (r *RackRepo) Delete(ctx context.Context, id int64) error {
	res, err := r.db.conn(ctx).ExecContext(ctx, `DELETE FROM racks WHERE id = ?`, id)
	return affectedOne(res, err)
}
