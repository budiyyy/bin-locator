package sqlite

import (
	"context"
	"errors"
	"testing"
	"time"

	"bin-locator/backend/internal/domain"
)

var testNow = time.Date(2026, 12, 16, 8, 30, 0, 0, time.UTC)

// seedTestLocations membuat zona A & B, rak A-03 (2,1) dan B-01 (7,2).
func seedTestLocations(t *testing.T, db *DB) (domain.Zone, domain.Zone, domain.Rack, domain.Rack) {
	t.Helper()
	ctx := context.Background()
	zr, rr := NewZoneRepo(db), NewRackRepo(db)
	a, err := zr.Create(ctx, domain.ZoneInput{Code: "A", Name: "Makanan Kering", Area: domain.GridArea{X: 0, Y: 0, W: 6, H: 5}}, testNow)
	if err != nil {
		t.Fatal(err)
	}
	b, _ := zr.Create(ctx, domain.ZoneInput{Code: "B", Name: "Minuman", Area: domain.GridArea{X: 6, Y: 0, W: 4, H: 5}}, testNow)
	a03, err := rr.Create(ctx, domain.RackInput{ZoneID: a.ID, Code: "03", X: 2, Y: 1}, testNow)
	if err != nil {
		t.Fatal(err)
	}
	b01, _ := rr.Create(ctx, domain.RackInput{ZoneID: b.ID, Code: "01", X: 7, Y: 2}, testNow)
	return a, b, a03, b01
}

func TestZoneRepo_CRUD(t *testing.T) {
	db := newTestDB(t)
	repo := NewZoneRepo(db)
	ctx := context.Background()
	a, _, _, _ := seedTestLocations(t, db)

	if a.ID == 0 || a.Code != "A" || a.Area != (domain.GridArea{X: 0, Y: 0, W: 6, H: 5}) || !a.CreatedAt.Equal(testNow) {
		t.Fatalf("create: %+v", a)
	}
	got, err := repo.FindByCode(ctx, "a")
	if err != nil || got.ID != a.ID || got.RackCount != 1 {
		t.Fatalf("FindByCode tanpa peka huruf: %+v, %v", got, err)
	}
	list, _ := repo.List(ctx)
	if len(list) != 2 || list[0].Code != "A" {
		t.Fatalf("list urut kode: %+v", list)
	}
	later := testNow.Add(time.Hour)
	up, err := repo.Update(ctx, a.ID, domain.ZoneInput{Code: "A", Name: "Baru", Area: domain.GridArea{X: 0, Y: 0, W: 7, H: 5}}, later)
	if err != nil || up.Name != "Baru" || up.Area.W != 7 || !up.UpdatedAt.Equal(later) || !up.CreatedAt.Equal(testNow) {
		t.Fatalf("update: %+v, %v", up, err)
	}
	if _, err := repo.Update(ctx, 999, domain.ZoneInput{Code: "Z", Name: "Z", Area: domain.GridArea{W: 1, H: 1}}, later); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatalf("update id tidak ada: %v", err)
	}
	if err := repo.Delete(ctx, 999); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatalf("delete id tidak ada: %v", err)
	}
}

func TestZoneRepo_KodeUnikDanRestrict(t *testing.T) {
	db := newTestDB(t)
	repo := NewZoneRepo(db)
	ctx := context.Background()
	a, _, _, _ := seedTestLocations(t, db)

	_, err := repo.Create(ctx, domain.ZoneInput{Code: "a", Name: "x", Area: domain.GridArea{X: 50, Y: 50, W: 1, H: 1}}, testNow)
	if domain.CodeOf(err) != domain.CodeDuplicate {
		t.Fatalf("UNIQUE NOCASE harus jadi DUPLICATE, dapat %v", err)
	}
	if err := repo.Delete(ctx, a.ID); domain.CodeOf(err) != domain.CodeInUse {
		t.Fatalf("FK RESTRICT harus jadi IN_USE, dapat %v", err)
	}
}

func TestRackRepo_CRUD(t *testing.T) {
	db := newTestDB(t)
	repo := NewRackRepo(db)
	ctx := context.Background()
	a, b, a03, _ := seedTestLocations(t, db)

	if a03.Label() != "A-03" || a03.Zone.Name != "Makanan Kering" || a03.ItemCount != 0 {
		t.Fatalf("create: %+v", a03)
	}
	if got, err := repo.FindByZoneAndCode(ctx, a.ID, "03"); err != nil || got.ID != a03.ID {
		t.Fatalf("FindByZoneAndCode: %+v, %v", got, err)
	}
	if got, err := repo.FindByCell(ctx, 2, 1); err != nil || got.ID != a03.ID {
		t.Fatalf("FindByCell: %+v, %v", got, err)
	}
	if _, err := repo.FindByCell(ctx, 9, 9); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatalf("sel kosong: %v", err)
	}
	all, _ := repo.List(ctx, 0)
	onlyA, _ := repo.List(ctx, a.ID)
	if len(all) != 2 || len(onlyA) != 1 || all[0].Label() != "A-03" {
		t.Fatalf("list: %+v / %+v", all, onlyA)
	}
	moved, err := repo.Update(ctx, a03.ID, domain.RackInput{ZoneID: b.ID, Code: "03", X: 8, Y: 3}, testNow)
	if err != nil || moved.Label() != "B-03" {
		t.Fatalf("pindah zona: %+v, %v", moved, err)
	}
	if err := repo.Delete(ctx, moved.ID); err != nil {
		t.Fatal(err)
	}
	if _, err := repo.FindByID(ctx, moved.ID); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatalf("setelah delete: %v", err)
	}
}

func TestRackRepo_Constraint(t *testing.T) {
	db := newTestDB(t)
	repo := NewRackRepo(db)
	ctx := context.Background()
	a, b, _, _ := seedTestLocations(t, db)

	if _, err := repo.Create(ctx, domain.RackInput{ZoneID: a.ID, Code: "03", X: 4, Y: 4}, testNow); domain.CodeOf(err) != domain.CodeDuplicate {
		t.Fatalf("UNIQUE(zone_id, code): %v", err)
	}
	if _, err := repo.Create(ctx, domain.RackInput{ZoneID: b.ID, Code: "03", X: 2, Y: 1}, testNow); domain.CodeOf(err) != domain.CodeDuplicate {
		t.Fatalf("UNIQUE(grid_x, grid_y): %v", err)
	}
	if _, err := repo.Create(ctx, domain.RackInput{ZoneID: b.ID, Code: "03", X: 8, Y: 3}, testNow); err != nil {
		t.Fatalf("kode sama di zona lain harus boleh: %v", err)
	}
	if _, err := repo.Create(ctx, domain.RackInput{ZoneID: 999, Code: "01", X: 30, Y: 30}, testNow); domain.CodeOf(err) != domain.CodeInUse {
		t.Fatalf("FK zona tidak ada: %v", err)
	}
}

func TestItemRepo_CRUDDanLokasi(t *testing.T) {
	db := newTestDB(t)
	repo := NewItemRepo(db)
	ctx := context.Background()
	_, _, a03, b01 := seedTestLocations(t, db)

	it, err := repo.Create(ctx, domain.ItemInput{SKU: "MKN-0012", Name: "Mi Instan Goreng 85g", Barcode: "8991234567890", RackID: a03.ID, Level: 2}, testNow)
	if err != nil || it.Location.Code() != "A-03-2" || it.Location.Zone.Name != "Makanan Kering" {
		t.Fatalf("create: %+v, %v", it, err)
	}
	if got, err := repo.FindBySKU(ctx, "mkn-0012"); err != nil || got.ID != it.ID {
		t.Fatalf("FindBySKU tanpa peka huruf: %v", err)
	}
	if _, err := repo.FindByBarcode(ctx, "8991234567890"); err != nil {
		t.Fatal(err)
	}
	moved, err := repo.Update(ctx, it.ID, domain.ItemInput{SKU: "MKN-0012", Name: "Mi", Barcode: "8991234567890", RackID: b01.ID, Level: 4}, testNow)
	if err != nil || moved.Location.Code() != "B-01-4" {
		t.Fatalf("pindah lokasi: %+v, %v", moved, err)
	}
	if r, _ := NewRackRepo(db).FindByID(ctx, b01.ID); r.ItemCount != 1 {
		t.Fatalf("item_count rak ingin 1, dapat %d", r.ItemCount)
	}
	if err := NewRackRepo(db).Delete(ctx, b01.ID); domain.CodeOf(err) != domain.CodeInUse {
		t.Fatalf("rak dipakai barang harus RESTRICT: %v", err)
	}
	if err := repo.Delete(ctx, it.ID); err != nil {
		t.Fatal(err)
	}
	if _, err := repo.FindByID(ctx, it.ID); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatalf("setelah delete: %v", err)
	}
}

func TestItemRepo_UnikDanBarcodePekaHuruf(t *testing.T) {
	db := newTestDB(t)
	repo := NewItemRepo(db)
	ctx := context.Background()
	_, _, a03, _ := seedTestLocations(t, db)
	_, _ = repo.Create(ctx, domain.ItemInput{SKU: "A-1", Name: "x", Barcode: "AbC", RackID: a03.ID, Level: 1}, testNow)

	if _, err := repo.Create(ctx, domain.ItemInput{SKU: "a-1", Name: "x", Barcode: "zzz", RackID: a03.ID, Level: 1}, testNow); domain.CodeOf(err) != domain.CodeDuplicate {
		t.Fatalf("SKU NOCASE: %v", err)
	}
	if _, err := repo.FindByBarcode(ctx, "abc"); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatalf("barcode harus peka huruf besar/kecil: %v", err)
	}
}

func TestItemRepo_ListFilterDanHalaman(t *testing.T) {
	db := newTestDB(t)
	repo := NewItemRepo(db)
	ctx := context.Background()
	a, _, a03, b01 := seedTestLocations(t, db)
	for _, in := range []domain.ItemInput{
		{SKU: "C-3", Name: "Teh 100%", Barcode: "333", RackID: b01.ID, Level: 1},
		{SKU: "A-1", Name: "Mi Goreng", Barcode: "111", RackID: a03.ID, Level: 1},
		{SKU: "B-2", Name: "Mi Kuah", Barcode: "222", RackID: a03.ID, Level: 2},
	} {
		if _, err := repo.Create(ctx, in, testNow); err != nil {
			t.Fatal(err)
		}
	}

	items, total, err := repo.List(ctx, domain.ItemFilter{}, domain.PageRequest{Page: 1, PerPage: 2})
	if err != nil || total != 3 || len(items) != 2 || items[0].SKU != "A-1" {
		t.Fatalf("halaman 1: %d %+v %v", total, items, err)
	}
	items, _, _ = repo.List(ctx, domain.ItemFilter{}, domain.PageRequest{Page: 2, PerPage: 2})
	if len(items) != 1 || items[0].SKU != "C-3" {
		t.Fatalf("halaman 2: %+v", items)
	}
	if _, total, _ = repo.List(ctx, domain.ItemFilter{Query: "MI"}, domain.PageRequest{Page: 1, PerPage: 50}); total != 2 {
		t.Fatalf("q substring tanpa peka huruf: %d", total)
	}
	if _, total, _ = repo.List(ctx, domain.ItemFilter{Query: "222"}, domain.PageRequest{Page: 1, PerPage: 50}); total != 1 {
		t.Fatalf("q pada barcode: %d", total)
	}
	if _, total, _ = repo.List(ctx, domain.ItemFilter{Query: "%"}, domain.PageRequest{Page: 1, PerPage: 50}); total != 1 {
		t.Fatalf("wildcard harus diloloskan: %d", total)
	}
	if _, total, _ = repo.List(ctx, domain.ItemFilter{ZoneID: a.ID, RackID: a03.ID}, domain.PageRequest{Page: 1, PerPage: 50}); total != 2 {
		t.Fatalf("filter zona+rak: %d", total)
	}
	all, _ := repo.ListAll(ctx)
	if len(all) != 3 {
		t.Fatalf("ListAll: %d", len(all))
	}
}

func TestUserRepoDanSessionRepo(t *testing.T) {
	db := newTestDB(t)
	users, sessions := NewUserRepo(db), NewSessionRepo(db)
	ctx := context.Background()

	admin, err := users.Create(ctx, domain.NewUserInput{Username: "admin", Name: "Admin", Role: domain.RoleAdmin}, "hash", testNow)
	if err != nil || !admin.IsActive || admin.Role != domain.RoleAdmin || admin.PasswordHash != "hash" {
		t.Fatalf("create: %+v, %v", admin, err)
	}
	if _, err := users.Create(ctx, domain.NewUserInput{Username: "ADMIN", Name: "x", Role: domain.RolePicker}, "h", testNow); domain.CodeOf(err) != domain.CodeDuplicate {
		t.Fatalf("username NOCASE: %v", err)
	}
	picker, _ := users.Create(ctx, domain.NewUserInput{Username: "picker", Name: "Picker", Role: domain.RolePicker}, "h", testNow)
	if got, err := users.FindByUsername(ctx, "PICKER"); err != nil || got.ID != picker.ID {
		t.Fatalf("FindByUsername: %v", err)
	}
	if n, _ := users.CountActiveAdmins(ctx); n != 1 {
		t.Fatalf("admin aktif: %d", n)
	}

	picker.IsActive, picker.Name = false, "Siti"
	up, err := users.Update(ctx, picker)
	if err != nil || up.IsActive || up.Name != "Siti" {
		t.Fatalf("update: %+v, %v", up, err)
	}
	inactive := false
	if list, _ := users.List(ctx, &inactive); len(list) != 1 || list[0].Username != "picker" {
		t.Fatalf("filter nonaktif: %+v", list)
	}
	if list, _ := users.List(ctx, nil); len(list) != 2 || list[0].Username != "admin" {
		t.Fatalf("list urut username: %+v", list)
	}

	s := domain.Session{TokenHash: "abc", UserID: admin.ID, CreatedAt: testNow, ExpiresAt: testNow.Add(time.Hour)}
	old := domain.Session{TokenHash: "old", UserID: admin.ID, CreatedAt: testNow, ExpiresAt: testNow}
	if err := sessions.Create(ctx, s); err != nil {
		t.Fatal(err)
	}
	_ = sessions.Create(ctx, old)
	if got, err := sessions.FindByTokenHash(ctx, "abc"); err != nil || !got.ExpiresAt.Equal(s.ExpiresAt) {
		t.Fatalf("find: %+v, %v", got, err)
	}
	_ = sessions.DeleteExpired(ctx, testNow)
	if _, err := sessions.FindByTokenHash(ctx, "old"); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatal("sesi kedaluwarsa harus terhapus")
	}
	_ = sessions.DeleteByUser(ctx, admin.ID)
	if _, err := sessions.FindByTokenHash(ctx, "abc"); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatal("sesi user harus terhapus")
	}
}

func TestSeed(t *testing.T) {
	db := newTestDB(t)
	ctx := context.Background()
	hash := func(p string) (string, error) { return "h:" + p, nil }

	ran, err := db.Seed(ctx, hash, "admin123", testNow)
	if err != nil || !ran {
		t.Fatalf("seed pertama: %v %v", ran, err)
	}
	if ran, _ := db.Seed(ctx, hash, "admin123", testNow); ran {
		t.Fatal("seed kedua harus dilewati")
	}
	it, err := NewItemRepo(db).FindByBarcode(ctx, "8991234567890")
	if err != nil || it.Location.Code() != "A-03-2" {
		t.Fatalf("barang contoh: %+v, %v", it, err)
	}
	all, _ := NewItemRepo(db).ListAll(ctx)
	racks, _ := NewRackRepo(db).List(ctx, 0)
	admin, _ := NewUserRepo(db).FindByUsername(ctx, "admin")
	if len(all) != 30 || len(racks) != 12 || admin.PasswordHash != "h:admin123" {
		t.Fatalf("barang %d, rak %d, admin %+v", len(all), len(racks), admin)
	}
	// Setiap rak contoh berada di dalam area zonanya dan tidak ada area zona yang bertumpuk.
	zones, _ := NewZoneRepo(db).List(ctx)
	for i, z := range zones {
		for _, o := range zones[i+1:] {
			if z.Area.Overlaps(o.Area) {
				t.Fatalf("zona %s & %s bertumpuk", z.Code, o.Code)
			}
		}
		for _, r := range racks {
			if r.Zone.ID == z.ID && !z.Area.Contains(r.X, r.Y) {
				t.Fatalf("rak %s di luar zona", r.Label())
			}
		}
	}
}
