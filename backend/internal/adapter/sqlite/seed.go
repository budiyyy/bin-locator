package sqlite

import (
	"context"
	"fmt"
	"time"
)

// Seed mengisi data contoh bila tabel users masih kosong (docs/tech.md §3.5): 1 admin, 1 picker,
// 3 zona, 12 rak, dan 30 barang. hash dipakai untuk password (bcrypt dari adapter/security).
// Mengembalikan true bila seed dijalankan.
func (d *DB) Seed(ctx context.Context, hash func(string) (string, error), adminPassword string, now time.Time) (bool, error) {
	var n int
	if err := d.sql.QueryRowContext(ctx, `SELECT count(*) FROM users`).Scan(&n); err != nil {
		return false, err
	}
	if n > 0 {
		return false, nil
	}
	ts := formatTime(now)
	err := d.WithinTx(ctx, func(ctx context.Context) error {
		q := d.conn(ctx)
		for _, u := range []struct{ username, name, password, role string }{
			{"admin", "Admin Gudang", adminPassword, "admin"},
			{"picker", "Picker Gudang", "picker123", "picker"},
		} {
			h, err := hash(u.password)
			if err != nil {
				return err
			}
			if _, err := q.ExecContext(ctx,
				`INSERT INTO users (username, name, password_hash, role, is_active, created_at, updated_at) VALUES (?, ?, ?, ?, 1, ?, ?)`,
				u.username, u.name, h, u.role, ts, ts); err != nil {
				return fmt.Errorf("seed user %s: %w", u.username, err)
			}
		}

		zoneIDs := map[string]int64{}
		for _, z := range seedZones {
			res, err := q.ExecContext(ctx,
				`INSERT INTO zones (code, name, grid_x, grid_y, grid_w, grid_h, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
				z.code, z.name, z.x, z.y, z.w, z.h, ts, ts)
			if err != nil {
				return fmt.Errorf("seed zona %s: %w", z.code, err)
			}
			zoneIDs[z.code], _ = res.LastInsertId()
		}

		rackIDs := map[string]int64{}
		for _, r := range seedRacks {
			res, err := q.ExecContext(ctx,
				`INSERT INTO racks (zone_id, code, grid_x, grid_y, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)`,
				zoneIDs[r.zone], r.code, r.x, r.y, ts, ts)
			if err != nil {
				return fmt.Errorf("seed rak %s-%s: %w", r.zone, r.code, err)
			}
			rackIDs[r.zone+"-"+r.code], _ = res.LastInsertId()
		}

		for _, it := range seedItems {
			if _, err := q.ExecContext(ctx,
				`INSERT INTO items (sku, name, barcode, rack_id, level, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)`,
				it.sku, it.name, it.barcode, rackIDs[it.rack], it.level, ts, ts); err != nil {
				return fmt.Errorf("seed barang %s: %w", it.sku, err)
			}
		}
		return nil
	})
	return err == nil, err
}

var seedZones = []struct {
	code, name string
	x, y, w, h int
}{
	{"A", "Makanan Kering", 0, 0, 6, 5},
	{"B", "Minuman", 6, 0, 5, 5},
	{"C", "Kebutuhan Rumah", 0, 5, 11, 4},
}

var seedRacks = []struct {
	zone, code string
	x, y       int
}{
	{"A", "01", 1, 1}, {"A", "02", 2, 1}, {"A", "03", 3, 1}, {"A", "04", 4, 1}, {"A", "05", 2, 3},
	{"B", "01", 7, 1}, {"B", "02", 8, 1}, {"B", "03", 9, 1}, {"B", "04", 8, 3},
	{"C", "01", 2, 6}, {"C", "02", 5, 6}, {"C", "03", 8, 6},
}

var seedItems = []struct {
	sku, name, barcode, rack string
	level                    int
}{
	{"MKN-0010", "Mi Instan Soto 75g", "8991234567888", "A-03", 1},
	{"MKN-0011", "Mi Instan Kari Ayam 72g", "8991234567889", "A-03", 1},
	{"MKN-0012", "Mi Instan Goreng 85g", "8991234567890", "A-03", 2},
	{"MKN-0013", "Mi Instan Kuah Ayam Bawang 75g", "8991234567891", "A-03", 2},
	{"MKN-0014", "Mi Instan Goreng Pedas 85g", "8991234567892", "A-03", 3},
	{"MKN-0020", "Beras Premium 5kg", "8991234567900", "A-01", 1},
	{"MKN-0021", "Beras Pandan Wangi 2kg", "8991234567901", "A-01", 2},
	{"MKN-0030", "Gula Pasir 1kg", "8991234567910", "A-02", 1},
	{"MKN-0031", "Garam Dapur 250g", "8991234567911", "A-02", 2},
	{"MKN-0032", "Tepung Terigu 1kg", "8991234567912", "A-02", 3},
	{"MKN-0040", "Minyak Goreng 2L", "8991234567920", "A-04", 1},
	{"MKN-0041", "Kecap Manis 520ml", "8991234567921", "A-04", 2},
	{"MKN-0042", "Saus Sambal 340ml", "8991234567922", "A-04", 3},
	{"MKN-0050", "Biskuit Kelapa 300g", "8991234567930", "A-05", 1},
	{"MKN-0051", "Wafer Cokelat 150g", "8991234567931", "A-05", 2},
	{"MNM-0001", "Teh Botol 350ml", "8990000000001", "B-01", 1},
	{"MNM-0002", "Teh Celup Melati isi 25", "8990000000002", "B-01", 2},
	{"MNM-0010", "Air Mineral 600ml", "8990000000010", "B-02", 1},
	{"MNM-0011", "Air Mineral 1500ml", "8990000000011", "B-02", 2},
	{"MNM-0020", "Kopi Bubuk 200g", "8990000000020", "B-03", 1},
	{"MNM-0021", "Kopi Instan Sachet isi 10", "8990000000021", "B-03", 2},
	{"MNM-0030", "Susu UHT Cokelat 250ml", "8990000000030", "B-04", 1},
	{"MNM-0031", "Susu Kental Manis 370g", "8990000000031", "B-04", 2},
	{"RMT-0001", "Sabun Mandi Batang 85g", "8992000000001", "C-01", 1},
	{"RMT-0002", "Sampo Sachet isi 12", "8992000000002", "C-01", 2},
	{"RMT-0003", "Pasta Gigi 190g", "8992000000003", "C-01", 3},
	{"RMT-0010", "Deterjen Bubuk 800g", "8992000000010", "C-02", 1},
	{"RMT-0011", "Sabun Cuci Piring 780ml", "8992000000011", "C-02", 2},
	{"RMT-0020", "Tisu Wajah 250 lembar", "8992000000020", "C-03", 1},
	{"RMT-0021", "Pembersih Lantai 800ml", "8992000000021", "C-03", 2},
}
