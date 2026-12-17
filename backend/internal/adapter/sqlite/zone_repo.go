package sqlite

import (
	"context"
	"time"

	"bin-locator/backend/internal/domain"
	"bin-locator/backend/internal/usecase"
)

var _ usecase.ZoneRepository = (*ZoneRepo)(nil)

type scanner interface{ Scan(dest ...any) error }

// ZoneRepo mengimplementasikan usecase.ZoneRepository di atas tabel zones.
type ZoneRepo struct{ db *DB }

// NewZoneRepo membuat ZoneRepo.
func NewZoneRepo(db *DB) *ZoneRepo { return &ZoneRepo{db: db} }

// zoneSelect mengambil zona beserta jumlah raknya (urutan kolom = scanZone).
const zoneSelect = `SELECT z.id, z.code, z.name, z.grid_x, z.grid_y, z.grid_w, z.grid_h, z.created_at, z.updated_at,
       (SELECT count(*) FROM racks r WHERE r.zone_id = z.id)
FROM zones z`

func scanZone(s scanner) (domain.Zone, error) {
	var z domain.Zone
	var created, updated string
	if err := s.Scan(&z.ID, &z.Code, &z.Name, &z.Area.X, &z.Area.Y, &z.Area.W, &z.Area.H, &created, &updated, &z.RackCount); err != nil {
		return domain.Zone{}, translateErr(err)
	}
	return z, parseTimes(&z.CreatedAt, &z.UpdatedAt, created, updated)
}

// List mengembalikan semua zona urut kode.
func (r *ZoneRepo) List(ctx context.Context) ([]domain.Zone, error) {
	return queryAll(ctx, r.db, zoneSelect+` ORDER BY z.code`, scanZone)
}

// FindByID mengembalikan domain.ErrNoRecord bila id tidak ada.
func (r *ZoneRepo) FindByID(ctx context.Context, id int64) (domain.Zone, error) {
	return scanZone(r.db.conn(ctx).QueryRowContext(ctx, zoneSelect+` WHERE z.id = ?`, id))
}

// FindByCode mencari tanpa peka huruf besar/kecil (kolom COLLATE NOCASE).
func (r *ZoneRepo) FindByCode(ctx context.Context, code string) (domain.Zone, error) {
	return scanZone(r.db.conn(ctx).QueryRowContext(ctx, zoneSelect+` WHERE z.code = ?`, code))
}

// Create menyimpan zona baru lalu membacanya kembali.
func (r *ZoneRepo) Create(ctx context.Context, in domain.ZoneInput, now time.Time) (domain.Zone, error) {
	ts := formatTime(now)
	res, err := r.db.conn(ctx).ExecContext(ctx,
		`INSERT INTO zones (code, name, grid_x, grid_y, grid_w, grid_h, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
		in.Code, in.Name, in.Area.X, in.Area.Y, in.Area.W, in.Area.H, ts, ts)
	if err != nil {
		return domain.Zone{}, translateErr(err)
	}
	id, err := res.LastInsertId()
	if err != nil {
		return domain.Zone{}, err
	}
	return r.FindByID(ctx, id)
}

// Update mengganti seluruh field; domain.ErrNoRecord bila id tidak ada.
func (r *ZoneRepo) Update(ctx context.Context, id int64, in domain.ZoneInput, now time.Time) (domain.Zone, error) {
	res, err := r.db.conn(ctx).ExecContext(ctx,
		`UPDATE zones SET code = ?, name = ?, grid_x = ?, grid_y = ?, grid_w = ?, grid_h = ?, updated_at = ? WHERE id = ?`,
		in.Code, in.Name, in.Area.X, in.Area.Y, in.Area.W, in.Area.H, formatTime(now), id)
	if err := affectedOne(res, err); err != nil {
		return domain.Zone{}, err
	}
	return r.FindByID(ctx, id)
}

// Delete menghapus zona; domain.ErrNoRecord bila id tidak ada. FK RESTRICT menolak zona yang masih punya rak.
func (r *ZoneRepo) Delete(ctx context.Context, id int64) error {
	res, err := r.db.conn(ctx).ExecContext(ctx, `DELETE FROM zones WHERE id = ?`, id)
	return affectedOne(res, err)
}
