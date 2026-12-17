package usecase

import (
	"context"
	"errors"
	"sort"
	"strconv"
	"strings"
	"time"

	"bin-locator/backend/internal/domain"
)

// memStore adalah penyimpanan in-memory bersama untuk semua fake repository use case,
// supaya jumlah rak per zona & barang per rak konsisten seperti di database.
type memStore struct {
	users    map[int64]domain.User
	sessions map[string]domain.Session
	zones    map[int64]domain.Zone
	racks    map[int64]domain.Rack
	items    map[int64]domain.Item
	nextID   int64
}

func newMemStore() *memStore {
	return &memStore{
		users: map[int64]domain.User{}, sessions: map[string]domain.Session{},
		zones: map[int64]domain.Zone{}, racks: map[int64]domain.Rack{}, items: map[int64]domain.Item{},
	}
}

func (m *memStore) id() int64 { m.nextID++; return m.nextID }

// fakeTx menjalankan fn langsung (tanpa transaksi nyata).
type fakeTx struct{}

func (fakeTx) WithinTx(ctx context.Context, fn func(context.Context) error) error { return fn(ctx) }

// --- zona ---

type fakeZoneRepo struct{ m *memStore }

func (f fakeZoneRepo) withCount(z domain.Zone) domain.Zone {
	z.RackCount = 0
	for _, r := range f.m.racks {
		if r.Zone.ID == z.ID {
			z.RackCount++
		}
	}
	return z
}

func (f fakeZoneRepo) List(context.Context) ([]domain.Zone, error) {
	out := []domain.Zone{}
	for _, z := range f.m.zones {
		out = append(out, f.withCount(z))
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Code < out[j].Code })
	return out, nil
}

func (f fakeZoneRepo) FindByID(_ context.Context, id int64) (domain.Zone, error) {
	z, ok := f.m.zones[id]
	if !ok {
		return domain.Zone{}, domain.ErrNoRecord
	}
	return f.withCount(z), nil
}

func (f fakeZoneRepo) FindByCode(_ context.Context, code string) (domain.Zone, error) {
	for _, z := range f.m.zones {
		if strings.EqualFold(z.Code, code) {
			return f.withCount(z), nil
		}
	}
	return domain.Zone{}, domain.ErrNoRecord
}

func (f fakeZoneRepo) Create(_ context.Context, in domain.ZoneInput, now time.Time) (domain.Zone, error) {
	z := domain.Zone{ID: f.m.id(), Code: in.Code, Name: in.Name, Area: in.Area, CreatedAt: now, UpdatedAt: now}
	f.m.zones[z.ID] = z
	return z, nil
}

func (f fakeZoneRepo) Update(_ context.Context, id int64, in domain.ZoneInput, now time.Time) (domain.Zone, error) {
	z, ok := f.m.zones[id]
	if !ok {
		return domain.Zone{}, domain.ErrNoRecord
	}
	z.Code, z.Name, z.Area, z.UpdatedAt = in.Code, in.Name, in.Area, now
	f.m.zones[id] = z
	return f.withCount(z), nil
}

func (f fakeZoneRepo) Delete(_ context.Context, id int64) error {
	if _, ok := f.m.zones[id]; !ok {
		return domain.ErrNoRecord
	}
	delete(f.m.zones, id)
	return nil
}

// --- rak ---

type fakeRackRepo struct{ m *memStore }

// withCount melengkapi ringkasan zona & jumlah barang, seperti JOIN di adapter sqlite.
func (f fakeRackRepo) withCount(r domain.Rack) domain.Rack {
	r.ItemCount = 0
	for _, it := range f.m.items {
		if it.Location.Rack.ID == r.ID {
			r.ItemCount++
		}
	}
	r.Zone = f.m.zones[r.Zone.ID].Ref()
	return r
}

func (f fakeRackRepo) List(_ context.Context, zoneID int64) ([]domain.Rack, error) {
	out := []domain.Rack{}
	for _, r := range f.m.racks {
		if zoneID == 0 || r.Zone.ID == zoneID {
			out = append(out, f.withCount(r))
		}
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Label() < out[j].Label() })
	return out, nil
}

func (f fakeRackRepo) FindByID(_ context.Context, id int64) (domain.Rack, error) {
	r, ok := f.m.racks[id]
	if !ok {
		return domain.Rack{}, domain.ErrNoRecord
	}
	return f.withCount(r), nil
}

func (f fakeRackRepo) FindByZoneAndCode(_ context.Context, zoneID int64, code string) (domain.Rack, error) {
	for _, r := range f.m.racks {
		if r.Zone.ID == zoneID && r.Code == code {
			return f.withCount(r), nil
		}
	}
	return domain.Rack{}, domain.ErrNoRecord
}

func (f fakeRackRepo) FindByCell(_ context.Context, x, y int) (domain.Rack, error) {
	for _, r := range f.m.racks {
		if r.X == x && r.Y == y {
			return f.withCount(r), nil
		}
	}
	return domain.Rack{}, domain.ErrNoRecord
}

func (f fakeRackRepo) Create(_ context.Context, in domain.RackInput, now time.Time) (domain.Rack, error) {
	r := domain.Rack{ID: f.m.id(), Zone: domain.ZoneRef{ID: in.ZoneID}, Code: in.Code, X: in.X, Y: in.Y, CreatedAt: now, UpdatedAt: now}
	f.m.racks[r.ID] = r
	return f.withCount(r), nil
}

func (f fakeRackRepo) Update(_ context.Context, id int64, in domain.RackInput, now time.Time) (domain.Rack, error) {
	r, ok := f.m.racks[id]
	if !ok {
		return domain.Rack{}, domain.ErrNoRecord
	}
	r.Zone, r.Code, r.X, r.Y, r.UpdatedAt = domain.ZoneRef{ID: in.ZoneID}, in.Code, in.X, in.Y, now
	f.m.racks[id] = r
	return f.withCount(r), nil
}

func (f fakeRackRepo) Delete(_ context.Context, id int64) error {
	if _, ok := f.m.racks[id]; !ok {
		return domain.ErrNoRecord
	}
	delete(f.m.racks, id)
	return nil
}

// --- barang ---

type fakeItemRepo struct{ m *memStore }

// withLocation melengkapi lokasi dari rak & zona terkini, seperti JOIN di adapter sqlite.
func (f fakeItemRepo) withLocation(it domain.Item) domain.Item {
	r := f.m.racks[it.Location.Rack.ID]
	it.Location.Rack = domain.RackRef{ID: r.ID, Code: r.Code}
	it.Location.Zone = f.m.zones[r.Zone.ID].Ref()
	return it
}

func (f fakeItemRepo) find(match func(domain.Item) bool) (domain.Item, error) {
	for _, it := range f.m.items {
		if match(it) {
			return f.withLocation(it), nil
		}
	}
	return domain.Item{}, domain.ErrNoRecord
}

func (f fakeItemRepo) FindByID(_ context.Context, id int64) (domain.Item, error) {
	return f.find(func(it domain.Item) bool { return it.ID == id })
}

func (f fakeItemRepo) FindByBarcode(_ context.Context, b string) (domain.Item, error) {
	return f.find(func(it domain.Item) bool { return it.Barcode == b })
}

func (f fakeItemRepo) FindBySKU(_ context.Context, sku string) (domain.Item, error) {
	return f.find(func(it domain.Item) bool { return strings.EqualFold(it.SKU, sku) })
}

func (f fakeItemRepo) ListAll(context.Context) ([]domain.Item, error) {
	out := []domain.Item{}
	for _, it := range f.m.items {
		out = append(out, f.withLocation(it))
	}
	sort.Slice(out, func(i, j int) bool { return out[i].ID < out[j].ID })
	return out, nil
}

func (f fakeItemRepo) List(ctx context.Context, flt domain.ItemFilter, p domain.PageRequest) ([]domain.Item, int, error) {
	all, _ := f.ListAll(ctx)
	match := []domain.Item{}
	q := strings.ToLower(flt.Query)
	for _, it := range all {
		if q != "" && !strings.Contains(strings.ToLower(it.SKU+" "+it.Name+" "+it.Barcode), q) {
			continue
		}
		if (flt.ZoneID != 0 && it.Location.Zone.ID != flt.ZoneID) || (flt.RackID != 0 && it.Location.Rack.ID != flt.RackID) {
			continue
		}
		match = append(match, it)
	}
	sort.Slice(match, func(i, j int) bool { return match[i].SKU < match[j].SKU })
	start := min(p.Offset(), len(match))
	end := min(start+p.PerPage, len(match))
	return match[start:end], len(match), nil
}

func (f fakeItemRepo) Create(_ context.Context, in domain.ItemInput, now time.Time) (domain.Item, error) {
	it := domain.Item{ID: f.m.id(), SKU: in.SKU, Name: in.Name, Barcode: in.Barcode,
		Location: domain.Location{Rack: domain.RackRef{ID: in.RackID}, Level: in.Level}, CreatedAt: now, UpdatedAt: now}
	f.m.items[it.ID] = it
	return f.withLocation(it), nil
}

func (f fakeItemRepo) Update(_ context.Context, id int64, in domain.ItemInput, now time.Time) (domain.Item, error) {
	it, ok := f.m.items[id]
	if !ok {
		return domain.Item{}, domain.ErrNoRecord
	}
	it.SKU, it.Name, it.Barcode, it.UpdatedAt = in.SKU, in.Name, in.Barcode, now
	it.Location = domain.Location{Rack: domain.RackRef{ID: in.RackID}, Level: in.Level}
	f.m.items[id] = it
	return f.withLocation(it), nil
}

func (f fakeItemRepo) Delete(_ context.Context, id int64) error {
	if _, ok := f.m.items[id]; !ok {
		return domain.ErrNoRecord
	}
	delete(f.m.items, id)
	return nil
}

// --- pengguna & sesi ---

type fakeUserRepo struct{ m *memStore }

func (f fakeUserRepo) List(_ context.Context, active *bool) ([]domain.User, error) {
	out := []domain.User{}
	for _, u := range f.m.users {
		if active == nil || u.IsActive == *active {
			out = append(out, u)
		}
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Username < out[j].Username })
	return out, nil
}

func (f fakeUserRepo) FindByID(_ context.Context, id int64) (domain.User, error) {
	u, ok := f.m.users[id]
	if !ok {
		return domain.User{}, domain.ErrNoRecord
	}
	return u, nil
}

func (f fakeUserRepo) FindByUsername(_ context.Context, name string) (domain.User, error) {
	for _, u := range f.m.users {
		if strings.EqualFold(u.Username, name) {
			return u, nil
		}
	}
	return domain.User{}, domain.ErrNoRecord
}

func (f fakeUserRepo) Create(_ context.Context, in domain.NewUserInput, hash string, now time.Time) (domain.User, error) {
	u := domain.User{ID: f.m.id(), Username: in.Username, Name: in.Name, PasswordHash: hash, Role: in.Role, IsActive: true, CreatedAt: now, UpdatedAt: now}
	f.m.users[u.ID] = u
	return u, nil
}

func (f fakeUserRepo) Update(_ context.Context, u domain.User) (domain.User, error) {
	if _, ok := f.m.users[u.ID]; !ok {
		return domain.User{}, domain.ErrNoRecord
	}
	f.m.users[u.ID] = u
	return u, nil
}

func (f fakeUserRepo) CountActiveAdmins(context.Context) (int, error) {
	n := 0
	for _, u := range f.m.users {
		if u.IsActiveAdmin() {
			n++
		}
	}
	return n, nil
}

type fakeSessionRepo struct{ m *memStore }

func (f fakeSessionRepo) Create(_ context.Context, s domain.Session) error {
	f.m.sessions[s.TokenHash] = s
	return nil
}

func (f fakeSessionRepo) FindByTokenHash(_ context.Context, h string) (domain.Session, error) {
	s, ok := f.m.sessions[h]
	if !ok {
		return domain.Session{}, domain.ErrNoRecord
	}
	return s, nil
}

func (f fakeSessionRepo) Delete(_ context.Context, h string) error {
	delete(f.m.sessions, h)
	return nil
}

func (f fakeSessionRepo) DeleteByUser(_ context.Context, userID int64) error {
	for h, s := range f.m.sessions {
		if s.UserID == userID {
			delete(f.m.sessions, h)
		}
	}
	return nil
}

func (f fakeSessionRepo) DeleteExpired(_ context.Context, now time.Time) error {
	for h, s := range f.m.sessions {
		if !s.ExpiresAt.After(now) {
			delete(f.m.sessions, h)
		}
	}
	return nil
}

// fakeHasher: hash = "h:" + password.
type fakeHasher struct{}

func (fakeHasher) Hash(p string) (string, error) { return "h:" + p, nil }
func (fakeHasher) Matches(hash, p string) bool   { return hash == "h:"+p }

// fakeTokens menghasilkan token berurutan; hash = "sha:" + token.
type fakeTokens struct{ n *int }

func (t fakeTokens) Generate() (string, string, error) {
	*t.n++
	tok := "tok" + strconv.Itoa(*t.n)
	return tok, t.Hash(tok), nil
}

func (fakeTokens) Hash(tok string) string { return "sha:" + tok }

// --- data contoh ---

// seedLocations membuat zona A (0,0,6,5) & B (6,0,4,5), rak A-03 di (2,1) & B-01 di (7,2).
func seedLocations(m *memStore) (zoneA, zoneB domain.Zone, rackA03, rackB01 domain.Rack) {
	ctx := context.Background()
	zr, rr := fakeZoneRepo{m}, fakeRackRepo{m}
	zoneA, _ = zr.Create(ctx, domain.ZoneInput{Code: "A", Name: "Makanan Kering", Area: domain.GridArea{X: 0, Y: 0, W: 6, H: 5}}, testNow)
	zoneB, _ = zr.Create(ctx, domain.ZoneInput{Code: "B", Name: "Minuman", Area: domain.GridArea{X: 6, Y: 0, W: 4, H: 5}}, testNow)
	rackA03, _ = rr.Create(ctx, domain.RackInput{ZoneID: zoneA.ID, Code: "03", X: 2, Y: 1}, testNow)
	rackB01, _ = rr.Create(ctx, domain.RackInput{ZoneID: zoneB.ID, Code: "01", X: 7, Y: 2}, testNow)
	return zoneA, zoneB, rackA03, rackB01
}

func seedItem(m *memStore, sku, name, barcode string, rackID int64, level int) domain.Item {
	it, _ := fakeItemRepo{m}.Create(context.Background(), domain.ItemInput{SKU: sku, Name: name, Barcode: barcode, RackID: rackID, Level: level}, testNow)
	return it
}

// seedUser membuat pengguna dengan password "rahasia123".
func seedUser(m *memStore, username string, role domain.Role, active bool) domain.User {
	u, _ := fakeUserRepo{m}.Create(context.Background(), domain.NewUserInput{Username: username, Name: username, Role: role}, "h:rahasia123", testNow)
	u.IsActive = active
	m.users[u.ID] = u
	return u
}

// wantCode memastikan err membawa kode domain tertentu dan (bila msg != "") pesan tertentu.
func wantCode(t interface {
	Helper()
	Fatalf(string, ...any)
}, err error, code domain.Code, msg string) {
	t.Helper()
	var de *domain.Error
	if !errors.As(err, &de) || de.Code != code || (msg != "" && de.Message != msg) {
		t.Fatalf("ingin %s %q, dapat %v", code, msg, err)
	}
}
