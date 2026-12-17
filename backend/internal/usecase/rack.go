package usecase

import (
	"context"
	"fmt"
	"time"

	"bin-locator/backend/internal/domain"
)

// RackRepository adalah port penyimpanan rak; diimplementasikan di adapter/sqlite.
type RackRepository interface {
	// List mengembalikan rak (dengan ItemCount) urut kode zona lalu kode rak; zoneID 0 = semua zona.
	List(ctx context.Context, zoneID int64) ([]domain.Rack, error)
	// FindByID mengembalikan domain.ErrNoRecord bila id tidak ada.
	FindByID(ctx context.Context, id int64) (domain.Rack, error)
	// FindByZoneAndCode mengembalikan domain.ErrNoRecord bila tidak ada.
	FindByZoneAndCode(ctx context.Context, zoneID int64, code string) (domain.Rack, error)
	// FindByCell mengembalikan rak di sel (x, y), atau domain.ErrNoRecord.
	FindByCell(ctx context.Context, x, y int) (domain.Rack, error)
	Create(ctx context.Context, in domain.RackInput, now time.Time) (domain.Rack, error)
	// Update mengembalikan domain.ErrNoRecord bila id tidak ada.
	Update(ctx context.Context, id int64, in domain.RackInput, now time.Time) (domain.Rack, error)
	// Delete mengembalikan domain.ErrNoRecord bila id tidak ada.
	Delete(ctx context.Context, id int64) error
}

const msgRackNotFound = "Rak tidak ditemukan"

// RackService berisi use case rak (F7): zona ada, posisi di dalam zona, kode unik per zona,
// satu rak per sel, dan RESTRICT saat hapus.
type RackService struct {
	racks RackRepository
	zones ZoneRepository
	tx    TxManager
	clock Clock
}

// NewRackService merakit RackService.
func NewRackService(racks RackRepository, zones ZoneRepository, tx TxManager, clock Clock) *RackService {
	return &RackService{racks: racks, zones: zones, tx: tx, clock: clock}
}

// List mengembalikan rak; zoneID 0 = semua.
func (s *RackService) List(ctx context.Context, zoneID int64) ([]domain.Rack, error) {
	return s.racks.List(ctx, zoneID)
}

// Get mengembalikan satu rak, atau NOT_FOUND.
func (s *RackService) Get(ctx context.Context, id int64) (domain.Rack, error) {
	r, err := s.racks.FindByID(ctx, id)
	return r, notFoundIf(err, msgRackNotFound)
}

// Create memvalidasi lalu menyimpan rak baru.
func (s *RackService) Create(ctx context.Context, in domain.RackInput) (domain.Rack, error) {
	return s.save(ctx, 0, in)
}

// Update mengganti seluruh field rak. Rak boleh pindah zona; barangnya ikut pindah (AC-F7-13).
func (s *RackService) Update(ctx context.Context, id int64, in domain.RackInput) (domain.Rack, error) {
	return s.save(ctx, id, in)
}

func (s *RackService) save(ctx context.Context, id int64, in domain.RackInput) (domain.Rack, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.Rack{}, err
	}
	var out domain.Rack
	err = s.tx.WithinTx(ctx, func(ctx context.Context) error {
		if id != 0 {
			if _, err := s.racks.FindByID(ctx, id); err != nil {
				return notFoundIf(err, msgRackNotFound)
			}
		}
		zone, err := s.zones.FindByID(ctx, in.ZoneID)
		if isNoRecord(err) {
			return domain.FieldError("zone_id", msgZoneNotFound)
		} else if err != nil {
			return err
		}
		if !zone.Area.Contains(in.X, in.Y) {
			msg := "Posisi rak harus berada di dalam area zona " + zone.Code
			return &domain.Error{Code: domain.CodeValidation, Message: msg, Fields: map[string]string{"grid_x": msg, "grid_y": msg}}
		}
		if other, err := s.racks.FindByZoneAndCode(ctx, in.ZoneID, in.Code); err == nil && other.ID != id {
			return domain.Duplicate("code", fmt.Sprintf("Kode rak %s sudah ada di zona %s", in.Code, zone.Code))
		} else if err != nil && !isNoRecord(err) {
			return err
		}
		if other, err := s.racks.FindByCell(ctx, in.X, in.Y); err == nil && other.ID != id {
			return domain.Conflict(domain.CodeGridConflict, fmt.Sprintf("Sel (%d,%d) sudah ditempati rak %s", in.X, in.Y, other.Label()))
		} else if err != nil && !isNoRecord(err) {
			return err
		}
		if id == 0 {
			out, err = s.racks.Create(ctx, in, s.clock.Now())
		} else {
			out, err = s.racks.Update(ctx, id, in, s.clock.Now())
		}
		return notFoundIf(err, msgRackNotFound)
	})
	return out, err
}

// Delete menghapus rak kosong; rak yang masih dipakai barang ditolak (RESTRICT, AC-F7-14).
func (s *RackService) Delete(ctx context.Context, id int64) error {
	return s.tx.WithinTx(ctx, func(ctx context.Context) error {
		r, err := s.racks.FindByID(ctx, id)
		if err != nil {
			return notFoundIf(err, msgRackNotFound)
		}
		if r.ItemCount > 0 {
			return domain.InUse(fmt.Sprintf("Rak masih dipakai oleh %d barang. Pindahkan barangnya dulu.", r.ItemCount))
		}
		return notFoundIf(s.racks.Delete(ctx, id), msgRackNotFound)
	})
}
