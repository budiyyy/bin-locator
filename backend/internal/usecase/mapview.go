package usecase

import (
	"context"

	"bin-locator/backend/internal/domain"
)

// MapService menyusun denah gudang untuk GET /map (F5).
type MapService struct {
	zones ZoneRepository
	racks RackRepository
}

// NewMapService merakit MapService.
func NewMapService(zones ZoneRepository, racks RackRepository) *MapService {
	return &MapService{zones: zones, racks: racks}
}

// Get mengembalikan seluruh denah.
func (s *MapService) Get(ctx context.Context) (domain.MapLayout, error) {
	zones, err := s.zones.List(ctx)
	if err != nil {
		return domain.MapLayout{}, err
	}
	racks, err := s.racks.List(ctx, 0)
	if err != nil {
		return domain.MapLayout{}, err
	}
	return domain.BuildMap(zones, racks), nil
}
