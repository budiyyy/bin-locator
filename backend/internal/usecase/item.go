package usecase

import (
	"context"
	"sort"
	"time"

	"bin-locator/backend/internal/domain"
	"bin-locator/backend/internal/domain/search"
)

// ItemRepository adalah port penyimpanan barang; diimplementasikan di adapter/sqlite.
// Semua method yang mengembalikan barang menyertakan Location lengkap (zona & rak).
type ItemRepository interface {
	// FindByID mengembalikan domain.ErrNoRecord bila id tidak ada.
	FindByID(ctx context.Context, id int64) (domain.Item, error)
	// FindByBarcode mencocokkan persis (peka huruf besar/kecil); domain.ErrNoRecord bila tidak ada.
	FindByBarcode(ctx context.Context, barcode string) (domain.Item, error)
	// FindBySKU mencocokkan tanpa peka huruf besar/kecil; domain.ErrNoRecord bila tidak ada.
	FindBySKU(ctx context.Context, sku string) (domain.Item, error)
	// ListAll mengembalikan semua barang (kandidat pencarian fuzzy).
	ListAll(ctx context.Context) ([]domain.Item, error)
	// List mengembalikan satu halaman barang urut SKU beserta total baris yang cocok.
	List(ctx context.Context, f domain.ItemFilter, p domain.PageRequest) ([]domain.Item, int, error)
	Create(ctx context.Context, in domain.ItemInput, now time.Time) (domain.Item, error)
	// Update mengembalikan domain.ErrNoRecord bila id tidak ada.
	Update(ctx context.Context, id int64, in domain.ItemInput, now time.Time) (domain.Item, error)
	// Delete mengembalikan domain.ErrNoRecord bila id tidak ada.
	Delete(ctx context.Context, id int64) error
}

const msgItemNotFound = "Barang tidak ditemukan"

// ItemService berisi use case barang: pencarian fuzzy (F2), scan (F3), detail (F4), dan kelola barang (F6).
type ItemService struct {
	items ItemRepository
	racks RackRepository
	tx    TxManager
	clock Clock
}

// NewItemService merakit ItemService.
func NewItemService(items ItemRepository, racks RackRepository, tx TxManager, clock Clock) *ItemService {
	return &ItemService{items: items, racks: racks, tx: tx, clock: clock}
}

// Search mencari barang secara fuzzy atas nama dan SKU (docs/tech.md §3.7). limit nil = default 20.
// Hasil urut skor (turun) lalu nama (naik); skor 0 dibuang.
func (s *ItemService) Search(ctx context.Context, q string, limit *int) ([]domain.ScoredItem, error) {
	query := domain.SearchQuery{Q: q}
	if limit != nil {
		query.Limit = *limit
	}
	query, err := query.Clean(limit != nil)
	if err != nil {
		return nil, err
	}
	all, err := s.items.ListAll(ctx)
	if err != nil {
		return nil, err
	}
	norm := search.Normalize(query.Q)
	out := []domain.ScoredItem{}
	for _, it := range all {
		if sc := search.Score(norm, it.SKU, it.Name); sc > 0 {
			out = append(out, domain.ScoredItem{Item: it, Score: sc})
		}
	}
	sort.SliceStable(out, func(i, j int) bool {
		if out[i].Score != out[j].Score {
			return out[i].Score > out[j].Score
		}
		return out[i].Item.Name < out[j].Item.Name
	})
	if len(out) > query.Limit {
		out = out[:query.Limit]
	}
	return out, nil
}

// GetByBarcode mencari barang dari hasil scan; pencocokan persis (AC-F3-04).
func (s *ItemService) GetByBarcode(ctx context.Context, barcode string) (domain.Item, error) {
	it, err := s.items.FindByBarcode(ctx, barcode)
	return it, notFoundIf(err, "Barang dengan barcode "+barcode+" tidak ditemukan")
}

// Get mengembalikan detail barang, atau NOT_FOUND "Barang tidak ditemukan".
func (s *ItemService) Get(ctx context.Context, id int64) (domain.Item, error) {
	it, err := s.items.FindByID(ctx, id)
	return it, notFoundIf(err, msgItemNotFound)
}

// List mengembalikan satu halaman daftar barang admin. page/perPage nil = default (1, 50).
func (s *ItemService) List(ctx context.Context, f domain.ItemFilter, page, perPage *int) (domain.ItemPage, error) {
	var p domain.PageRequest
	if page != nil {
		p.Page = *page
	}
	if perPage != nil {
		p.PerPage = *perPage
	}
	p, err := p.Clean(page != nil, perPage != nil)
	if err != nil {
		return domain.ItemPage{}, err
	}
	items, total, err := s.items.List(ctx, f, p)
	if err != nil {
		return domain.ItemPage{}, err
	}
	return domain.ItemPage{Items: items, Page: p.Page, PerPage: p.PerPage, Total: total}, nil
}

// Create memvalidasi lalu menyimpan barang baru.
func (s *ItemService) Create(ctx context.Context, in domain.ItemInput) (domain.Item, error) {
	return s.save(ctx, 0, in)
}

// Update mengganti seluruh field barang; memindahkan lokasi cukup dengan rack_id/level (AC-F6-09).
func (s *ItemService) Update(ctx context.Context, id int64, in domain.ItemInput) (domain.Item, error) {
	return s.save(ctx, id, in)
}

func (s *ItemService) save(ctx context.Context, id int64, in domain.ItemInput) (domain.Item, error) {
	in, err := in.Clean()
	if err != nil {
		return domain.Item{}, err
	}
	var out domain.Item
	err = s.tx.WithinTx(ctx, func(ctx context.Context) error {
		if id != 0 {
			if _, err := s.items.FindByID(ctx, id); err != nil {
				return notFoundIf(err, msgItemNotFound)
			}
		}
		if _, err := s.racks.FindByID(ctx, in.RackID); isNoRecord(err) {
			return domain.FieldError("rack_id", msgRackNotFound)
		} else if err != nil {
			return err
		}
		if other, err := s.items.FindBySKU(ctx, in.SKU); err == nil && other.ID != id {
			return domain.Duplicate("sku", "SKU sudah dipakai")
		} else if err != nil && !isNoRecord(err) {
			return err
		}
		if other, err := s.items.FindByBarcode(ctx, in.Barcode); err == nil && other.ID != id {
			return domain.Duplicate("barcode", "Barcode sudah dipakai barang lain")
		} else if err != nil && !isNoRecord(err) {
			return err
		}
		if id == 0 {
			out, err = s.items.Create(ctx, in, s.clock.Now())
		} else {
			out, err = s.items.Update(ctx, id, in, s.clock.Now())
		}
		return notFoundIf(err, msgItemNotFound)
	})
	return out, err
}

// Delete menghapus barang secara permanen.
func (s *ItemService) Delete(ctx context.Context, id int64) error {
	return notFoundIf(s.items.Delete(ctx, id), msgItemNotFound)
}
