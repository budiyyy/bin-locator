# ERD — Bin Locator Sederhana

> Versi 0.2 · 16 Desember 2026 · Status: Draf · Sumber: [prd.md](prd.md) · Teknis: [tech.md](tech.md)

Database: SQLite lewat driver pure-Go `modernc.org/sqlite`, file `backend/data/bin-locator.db`.

## 1. Diagram

```mermaid
erDiagram
    users ||--o{ sessions : "memiliki"
    zones ||--o{ racks    : "berisi"
    racks ||--o{ items    : "lokasi picking"

    users {
        INTEGER id PK
        TEXT    username UK
        TEXT    name
        TEXT    password_hash
        TEXT    role "picker | admin"
        INTEGER is_active "0 | 1"
        TEXT    created_at
        TEXT    updated_at
    }
    sessions {
        TEXT    token_hash PK
        INTEGER user_id FK
        TEXT    created_at
        TEXT    expires_at
    }
    zones {
        INTEGER id PK
        TEXT    code UK "contoh: A"
        TEXT    name
        INTEGER grid_x
        INTEGER grid_y
        INTEGER grid_w
        INTEGER grid_h
        TEXT    created_at
        TEXT    updated_at
    }
    racks {
        INTEGER id PK
        INTEGER zone_id FK
        TEXT    code "contoh: 03, unik per zona"
        INTEGER grid_x
        INTEGER grid_y
        TEXT    created_at
        TEXT    updated_at
    }
    items {
        INTEGER id PK
        TEXT    sku UK
        TEXT    name
        TEXT    barcode UK
        INTEGER rack_id FK
        INTEGER level
        TEXT    created_at
        TEXT    updated_at
    }
```

Lokasi picking tidak disimpan sebagai tabel tersendiri. Lokasi dibentuk dari `zones.code` – `racks.code` – `items.level`, contoh `A-03-2`.

## 2. Tabel

### 2.1 `users`

| Kolom | Tipe | Aturan |
| ----- | ---- | ------ |
| id | INTEGER | PK, autoincrement |
| username | TEXT | NOT NULL, UNIQUE (tidak peka huruf besar/kecil: `COLLATE NOCASE`) |
| name | TEXT | NOT NULL |
| password_hash | TEXT | NOT NULL. Password tidak pernah disimpan dalam bentuk asli. |
| role | TEXT | NOT NULL, CHECK `role IN ('picker','admin')` |
| is_active | INTEGER | NOT NULL, DEFAULT 1, CHECK `is_active IN (0,1)` |
| created_at, updated_at | TEXT | NOT NULL, ISO 8601 UTC |

- Akun **tidak pernah dihapus**. Admin hanya menonaktifkan (`is_active = 0`). Pengguna nonaktif tidak bisa login, dan sesinya yang masih aktif dihapus.

### 2.2 `sessions`

| Kolom | Tipe | Aturan |
| ----- | ---- | ------ |
| token_hash | TEXT | PK, SHA-256 (hex) dari token |
| user_id | INTEGER | NOT NULL, FK → `users.id` ON DELETE CASCADE |
| created_at | TEXT | NOT NULL |
| expires_at | TEXT | NOT NULL, `created_at` + 7 hari |

- Menyimpan sesi login (F1). Sesi di sisi server dipilih supaya penonaktifan akun dan logout langsung berlaku.
- Token asli (32 byte acak, base64url) hanya dikirim sekali ke klien saat login. Database hanya menyimpan hash-nya, sehingga token tidak bocor walau file database bocor.
- Sesi yang sudah kedaluwarsa dihapus saat backend start dan setiap kali ada login.

### 2.3 `zones`

| Kolom | Tipe | Aturan |
| ----- | ---- | ------ |
| id | INTEGER | PK |
| code | TEXT | NOT NULL, UNIQUE (`COLLATE NOCASE`), contoh `A` |
| name | TEXT | NOT NULL, contoh `Zona Makanan Kering` |
| grid_x, grid_y | INTEGER | NOT NULL, ≥ 0. Pojok kiri atas area zona di grid denah. |
| grid_w, grid_h | INTEGER | NOT NULL, ≥ 1. Lebar dan tinggi area zona (dalam sel). |
| created_at, updated_at | TEXT | NOT NULL |

- Area zona tidak boleh tumpang tindih dengan zona lain (divalidasi di backend).
- Area zona tidak boleh diubah sampai ada rak miliknya yang jatuh di luar area baru (divalidasi di backend).

### 2.4 `racks`

| Kolom | Tipe | Aturan |
| ----- | ---- | ------ |
| id | INTEGER | PK |
| zone_id | INTEGER | NOT NULL, FK → `zones.id` ON DELETE RESTRICT |
| code | TEXT | NOT NULL, contoh `03` (disimpan sebagai teks agar nol di depan tidak hilang) |
| grid_x, grid_y | INTEGER | NOT NULL. Posisi satu sel rak di grid denah. |
| created_at, updated_at | TEXT | NOT NULL |

- UNIQUE(`zone_id`, `code`): A-03 dan B-03 boleh ada bersamaan.
- UNIQUE(`grid_x`, `grid_y`): dua rak tidak boleh menempati sel yang sama.
- Posisi rak harus berada di dalam area zonanya. Aturan ini divalidasi di backend, bukan dengan constraint SQL.

### 2.5 `items`

| Kolom | Tipe | Aturan |
| ----- | ---- | ------ |
| id | INTEGER | PK |
| sku | TEXT | NOT NULL, UNIQUE (`COLLATE NOCASE`) |
| name | TEXT | NOT NULL |
| barcode | TEXT | NOT NULL, UNIQUE |
| rack_id | INTEGER | NOT NULL, FK → `racks.id` ON DELETE RESTRICT |
| level | INTEGER | NOT NULL, CHECK `level >= 1` |
| created_at, updated_at | TEXT | NOT NULL |

- Satu barang punya tepat **satu** lokasi picking (`rack_id` + `level`), dan lokasi ini wajib diisi.
- Satu lokasi boleh dipakai **beberapa barang**, jadi tidak ada UNIQUE(`rack_id`, `level`).
- Memindahkan lokasi (user story 8) cukup dengan mengubah `rack_id` dan/atau `level`.
- Barang dihapus permanen (hard delete).

## 3. Relasi & aturan hapus

| Relasi | Kardinalitas | Saat induk dihapus |
| ------ | ------------ | ------------------ |
| zones → racks | 1 : N | **RESTRICT**: zona yang masih punya rak tidak bisa dihapus |
| racks → items | 1 : N | **RESTRICT**: rak yang masih dipakai barang tidak bisa dihapus |
| users → sessions | 1 : N | CASCADE. User tidak pernah dihapus; ini hanya pengaman. |

- `PRAGMA foreign_keys = ON` wajib diaktifkan setiap kali koneksi dibuka.
- Penolakan hapus dikembalikan ke UI dengan pesan Bahasa Indonesia, misalnya "Rak masih dipakai oleh 5 barang".

## 4. Indeks

| Indeks | Tujuan |
| ------ | ------ |
| `users(username)` UNIQUE | Login |
| `sessions(user_id)` | Hapus sesi saat akun dinonaktifkan |
| `sessions(expires_at)` | Pembersihan sesi kedaluwarsa |
| `zones(code)` UNIQUE | — |
| `racks(zone_id, code)` UNIQUE | Validasi dan tampilan lokasi |
| `racks(grid_x, grid_y)` UNIQUE | Mencegah dua rak di sel yang sama |
| `items(sku)` UNIQUE | Pencarian SKU dan validasi |
| `items(barcode)` UNIQUE | Scan barcode, dicocokkan persis (F3) |
| `items(rack_id)` | Cek RESTRICT dan daftar barang per rak |

Pencarian fuzzy (F2) dilakukan di backend atas `items.name` dan `items.sku`. Untuk skala ratusan hingga beberapa ribu SKU, ini cukup memenuhi target ≤ 1 detik tanpa FTS. Bila data membesar, opsi berikutnya adalah tabel FTS5.

## 5. Tampilan lokasi (query acuan)

```sql
SELECT i.id, i.sku, i.name, i.barcode, i.level,
       r.id AS rack_id, r.code AS rack_code, r.grid_x, r.grid_y,
       z.id AS zone_id, z.code AS zone_code, z.name AS zone_name,
       z.code || '-' || r.code || '-' || i.level AS location_code
FROM items i
JOIN racks r ON r.id = i.rack_id
JOIN zones z ON z.id = r.zone_id
WHERE i.id = ?;
```

## 6. Keputusan yang diambil

| # | Topik | Keputusan |
| - | ----- | --------- |
| 1 | Hapus vs nonaktifkan akun (PRD §3 vs F8) | Hanya nonaktifkan (`is_active`) |
| 2 | Harga & transaksi (CLAUDE.md vs PRD) | Tidak ada di ERD; ikuti PRD. CLAUDE.md perlu disesuaikan. |
| 3 | Level (PRD pertanyaan terbuka 1) | Dicatat sebagai kolom `items.level`, tanpa master level |
| 4 | Posisi zona di denah | Zona punya area sendiri (`grid_x/y/w/h`) |
| 5 | Kode rak | Unik per zona |
| 6 | Barcode | Wajib, unik, satu per barang |
| 7 | Lokasi barang | Wajib; satu lokasi boleh dipakai beberapa barang |
| 8 | Hapus data | Zona/rak: RESTRICT. Barang: hapus permanen. |

| 9 | Driver database | SQLite pure-Go `modernc.org/sqlite` (tanpa CGO) |

**Asumsi** (belum ditanyakan, mudah diubah):

- Sesi login disimpan di tabel `sessions` (token opaque, disimpan sebagai hash), bukan memakai JWT. Masa berlaku 7 hari.
- Satu rak menempati tepat satu sel grid.
- Area zona tidak boleh tumpang tindih.
- Minimal harus selalu ada satu admin aktif (divalidasi di backend).
