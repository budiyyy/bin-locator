package usecase

import (
	"context"
	"fmt"
	"time"

	"bin-locator/backend/internal/domain"
)

// ZoneRepository adalah port penyimpanan zona; diimplementasikan di adapter/sqlite.
type ZoneRepository interface {
	// List mengembalikan semua zona (dengan RackCount), urut kode.
	List(ctx context.Context) ([]domain.Zone, error)
	// FindByID mengembalikan domain.ErrNoRecord bila id tidak ada.
	FindByID(ctx context.Context, id int64) (domain.Zone, error)
	// FindByCode mencari tanpa peka huruf besar/kecil; domain.ErrNoRecord bila tidak ada.
	FindByCode(ctx context.Context, code string) (domain.Zone, error)
	Create(ctx context.Context, in domain.ZoneInput, now time.Time) (domain.Zone, error)
	// Update mengembalikan domain.ErrNoRecord bila id tidak ada.
	Update(ctx context.Context, id int64, in domain.ZoneInput, now time.Time) (domain.Zone, error)
	// Delete mengembalikan domain.ErrNoRecord bila id tidak ada.
	Delete(ctx context.Context, id int64) error
}

const msgZoneNotFound = "Zona tidak ditemukan"

// ZoneService berisi use case zona (F7): keunikan kode, area tidak bertumpuk, rak tetap di dalam area,
// dan RESTRICT saat hapus.
type ZoneService struct {
	zones ZoneRepository
	racks RackRepository
	tx    TxManager
	clock Clock
}

// NewZoneService merakit ZoneService.
func NewZoneService(zones ZoneRepository, racks RackRepository, tx TxManager, clock Clock) *ZoneService {
	return &ZoneService{zones: zones, racks: racks, tx: tx, clock: clock}
}

// List mengembalikan semua zona urut kode.
func (s *ZoneService) List(ctx context.Context) ([]domain.Zone, error) { return s.zones.List(ctx) }

// Get mengembalikan satu zona, atau NOT_FOUND.
func (s *ZoneService) Get(ctx context.Context, id int64) (domain.Zone, error) {
	z, err := s.zones.FindByID(ctx, id)
	return z, notFoundIf(err, msgZoneNotFound)
}

// Create memvalidasi lalu menyimpan zona baru.
func (s *ZoneService) Create(ctx context.Context, in domain.ZoneInput) (domain.Zone, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.Zone{}, err
	}
	var out domain.Zone
	err = s.tx.WithinTx(ctx, func(ctx context.Context) error {
		if err := s.checkUnique(ctx, 0, in); err != nil {
			return err
		}
		if out, err = s.zones.Create(ctx, in, s.clock.Now()); err != nil {
			return err
		}
		out.RackCount = 0
		return nil
	})
	return out, err
}

// Update mengganti seluruh field zona. Ditolak bila area bertumpuk atau ada rak yang jatuh di luar area baru.
func (s *ZoneService) Update(ctx context.Context, id int64, in domain.ZoneInput) (domain.Zone, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.Zone{}, err
	}
	var out domain.Zone
	err = s.tx.WithinTx(ctx, func(ctx context.Context) error {
		if _, err := s.zones.FindByID(ctx, id); err != nil {
			return notFoundIf(err, msgZoneNotFound)
		}
		if err := s.checkUnique(ctx, id, in); err != nil {
			return err
		}
		racks, err := s.racks.List(ctx, id)
		if err != nil {
			return err
		}
		outside := 0
		for _, r := range racks {
			if !in.Area.Contains(r.X, r.Y) {
				outside++
			}
		}
		if outside > 0 {
			return domain.Conflict(domain.CodeGridConflict, fmt.Sprintf("%d rak akan berada di luar area zona", outside))
		}
		out, err = s.zones.Update(ctx, id, in, s.clock.Now())
		return notFoundIf(err, msgZoneNotFound)
	})
	return out, err
}

// Delete menghapus zona kosong; zona yang masih punya rak ditolak (RESTRICT, AC-F7-06).
func (s *ZoneService) Delete(ctx context.Context, id int64) error {
	return s.tx.WithinTx(ctx, func(ctx context.Context) error {
		z, err := s.zones.FindByID(ctx, id)
		if err != nil {
			return notFoundIf(err, msgZoneNotFound)
		}
		if z.RackCount > 0 {
			return domain.InUse(fmt.Sprintf("Zona masih memiliki %d rak. Hapus atau pindahkan raknya dulu.", z.RackCount))
		}
		return notFoundIf(s.zones.Delete(ctx, id), msgZoneNotFound)
	})
}

// checkUnique: kode zona unik (tanpa peka huruf besar/kecil) dan area tidak bertumpuk dengan zona lain.
func (s *ZoneService) checkUnique(ctx context.Context, selfID int64, in domain.ZoneInput) error {
	if other, err := s.zones.FindByCode(ctx, in.Code); err == nil && other.ID != selfID {
		return domain.Duplicate("code", "Kode zona sudah dipakai")
	} else if err != nil && !isNoRecord(err) {
		return err
	}
	zones, err := s.zones.List(ctx)
	if err != nil {
		return err
	}
	for _, z := range zones {
		if z.ID != selfID && z.Area.Overlaps(in.Area) {
			return domain.Conflict(domain.CodeGridConflict, "Area zona bertumpuk dengan zona "+z.Code)
		}
	}
	return nil
}
