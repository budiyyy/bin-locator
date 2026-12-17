package usecase

import (
	"context"
	"testing"

	"bin-locator/backend/internal/domain"
)

func newLocationServices() (*ZoneService, *RackService, *memStore) {
	m := newMemStore()
	zones, racks := fakeZoneRepo{m}, fakeRackRepo{m}
	return NewZoneService(zones, racks, fakeTx{}, fixedClock{testNow}), NewRackService(racks, zones, fakeTx{}, fixedClock{testNow}), m
}

func TestZoneService_CreateValidKodeHurufBesar(t *testing.T) {
	zs, _, _ := newLocationServices()
	z, err := zs.Create(context.Background(), domain.ZoneInput{Code: " c ", Name: "Rumah", Area: domain.GridArea{X: 0, Y: 5, W: 10, H: 3}})
	if err != nil || z.Code != "C" || !z.CreatedAt.Equal(testNow) {
		t.Fatalf("dapat %+v, %v", z, err)
	}
}

func TestZoneService_CreateInvalidTidakMenyimpan(t *testing.T) {
	zs, _, m := newLocationServices()
	_, err := zs.Create(context.Background(), domain.ZoneInput{Code: "", Name: "x", Area: domain.GridArea{W: 1, H: 1}})
	wantCode(t, err, domain.CodeValidation, "")
	if len(m.zones) != 0 {
		t.Fatal("input tidak valid tidak boleh disimpan")
	}
}

func TestZoneService_KodeDuplikatTidakPekaHuruf(t *testing.T) {
	zs, _, m := newLocationServices()
	seedLocations(m)
	_, err := zs.Create(context.Background(), domain.ZoneInput{Code: "a", Name: "x", Area: domain.GridArea{X: 20, Y: 20, W: 1, H: 1}})
	wantCode(t, err, domain.CodeDuplicate, "Kode zona sudah dipakai")
}

func TestZoneService_AreaBertumpuk(t *testing.T) {
	zs, _, m := newLocationServices()
	seedLocations(m)
	_, err := zs.Create(context.Background(), domain.ZoneInput{Code: "C", Name: "x", Area: domain.GridArea{X: 8, Y: 4, W: 3, H: 3}})
	wantCode(t, err, domain.CodeGridConflict, "Area zona bertumpuk dengan zona B")
}

func TestZoneService_UpdateRakDiLuarAreaDitolak(t *testing.T) {
	zs, _, m := newLocationServices()
	zoneA, _, _, _ := seedLocations(m)
	_, err := zs.Update(context.Background(), zoneA.ID, domain.ZoneInput{Code: "A", Name: "Kecil", Area: domain.GridArea{X: 0, Y: 0, W: 2, H: 2}})
	wantCode(t, err, domain.CodeGridConflict, "1 rak akan berada di luar area zona")
	if m.zones[zoneA.ID].Name != "Makanan Kering" {
		t.Fatal("zona tidak boleh berubah")
	}
}

func TestZoneService_UpdateDiriSendiriBukanDuplikat(t *testing.T) {
	zs, _, m := newLocationServices()
	zoneA, _, _, _ := seedLocations(m)
	z, err := zs.Update(context.Background(), zoneA.ID, domain.ZoneInput{Code: "a", Name: "Baru", Area: zoneA.Area})
	if err != nil || z.Name != "Baru" || z.RackCount != 1 {
		t.Fatalf("dapat %+v, %v", z, err)
	}
}

func TestZoneService_UpdateTidakAda(t *testing.T) {
	zs, _, _ := newLocationServices()
	_, err := zs.Update(context.Background(), 99, domain.ZoneInput{Code: "A", Name: "x", Area: domain.GridArea{W: 1, H: 1}})
	wantCode(t, err, domain.CodeNotFound, msgZoneNotFound)
}

func TestZoneService_DeleteRestrict(t *testing.T) {
	zs, _, m := newLocationServices()
	zoneA, _, _, _ := seedLocations(m)
	ctx := context.Background()
	wantCode(t, zs.Delete(ctx, zoneA.ID), domain.CodeInUse, "Zona masih memiliki 1 rak. Hapus atau pindahkan raknya dulu.")

	empty, _ := zs.Create(ctx, domain.ZoneInput{Code: "E", Name: "Kosong", Area: domain.GridArea{X: 50, Y: 50, W: 1, H: 1}})
	if err := zs.Delete(ctx, empty.ID); err != nil {
		t.Fatal(err)
	}
	wantCode(t, zs.Delete(ctx, empty.ID), domain.CodeNotFound, msgZoneNotFound)
}

func TestRackService_CreateValid(t *testing.T) {
	_, rs, m := newLocationServices()
	zoneA, _, _, _ := seedLocations(m)
	r, err := rs.Create(context.Background(), domain.RackInput{ZoneID: zoneA.ID, Code: "04", X: 3, Y: 1})
	if err != nil || r.Label() != "A-04" {
		t.Fatalf("dapat %+v, %v", r, err)
	}
}

func TestRackService_Aturan(t *testing.T) {
	_, rs, m := newLocationServices()
	zoneA, zoneB, _, _ := seedLocations(m)
	ctx := context.Background()

	t.Run("zona tidak ada", func(t *testing.T) {
		_, err := rs.Create(ctx, domain.RackInput{ZoneID: 99, Code: "01", X: 1, Y: 1})
		wantCode(t, err, domain.CodeValidation, msgZoneNotFound)
	})
	t.Run("posisi di luar zona (AC-F7-09)", func(t *testing.T) {
		_, err := rs.Create(ctx, domain.RackInput{ZoneID: zoneA.ID, Code: "09", X: 8, Y: 1})
		wantCode(t, err, domain.CodeValidation, "Posisi rak harus berada di dalam area zona A")
	})
	t.Run("kode duplikat di zona yang sama (AC-F7-10)", func(t *testing.T) {
		_, err := rs.Create(ctx, domain.RackInput{ZoneID: zoneA.ID, Code: "03", X: 4, Y: 4})
		wantCode(t, err, domain.CodeDuplicate, "Kode rak 03 sudah ada di zona A")
	})
	t.Run("kode sama di zona lain diterima", func(t *testing.T) {
		if _, err := rs.Create(ctx, domain.RackInput{ZoneID: zoneB.ID, Code: "03", X: 8, Y: 3}); err != nil {
			t.Fatal(err)
		}
	})
	t.Run("sel sudah ditempati (AC-F7-11)", func(t *testing.T) {
		_, err := rs.Create(ctx, domain.RackInput{ZoneID: zoneA.ID, Code: "05", X: 2, Y: 1})
		wantCode(t, err, domain.CodeGridConflict, "Sel (2,1) sudah ditempati rak A-03")
	})
	t.Run("ubah rak tidak bentrok dengan dirinya sendiri", func(t *testing.T) {
		r, _ := fakeRackRepo{m}.FindByCell(ctx, 2, 1)
		if _, err := rs.Update(ctx, r.ID, domain.RackInput{ZoneID: zoneA.ID, Code: "03", X: 2, Y: 1}); err != nil {
			t.Fatal(err)
		}
	})
	t.Run("ubah rak tidak ada", func(t *testing.T) {
		_, err := rs.Update(ctx, 999, domain.RackInput{ZoneID: zoneA.ID, Code: "77", X: 5, Y: 4})
		wantCode(t, err, domain.CodeNotFound, msgRackNotFound)
	})
}

func TestRackService_PindahZonaBarangIkut(t *testing.T) {
	_, rs, m := newLocationServices()
	_, zoneB, rackA03, _ := seedLocations(m)
	it := seedItem(m, "MKN-1", "Mi", "899", rackA03.ID, 2)

	if _, err := rs.Update(context.Background(), rackA03.ID, domain.RackInput{ZoneID: zoneB.ID, Code: "03", X: 8, Y: 3}); err != nil {
		t.Fatal(err)
	}
	got, _ := fakeItemRepo{m}.FindByID(context.Background(), it.ID)
	if got.Location.Code() != "B-03-2" {
		t.Fatalf("lokasi barang ingin B-03-2 (AC-F7-13), dapat %s", got.Location.Code())
	}
}

func TestRackService_DeleteRestrict(t *testing.T) {
	_, rs, m := newLocationServices()
	_, _, rackA03, rackB01 := seedLocations(m)
	seedItem(m, "MKN-1", "Mi", "899", rackA03.ID, 1)
	ctx := context.Background()

	wantCode(t, rs.Delete(ctx, rackA03.ID), domain.CodeInUse, "Rak masih dipakai oleh 1 barang. Pindahkan barangnya dulu.")
	if err := rs.Delete(ctx, rackB01.ID); err != nil {
		t.Fatal(err)
	}
	wantCode(t, rs.Delete(ctx, rackB01.ID), domain.CodeNotFound, msgRackNotFound)
}

func TestMapService_Get(t *testing.T) {
	m := newMemStore()
	seedLocations(m)
	layout, err := NewMapService(fakeZoneRepo{m}, fakeRackRepo{m}).Get(context.Background())
	if err != nil || layout.Cols != 10 || layout.Rows != 5 || len(layout.Zones) != 2 || layout.Zones[0].Racks[0].Code != "03" {
		t.Fatalf("dapat %+v, %v", layout, err)
	}
}
