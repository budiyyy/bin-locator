# API Contract — Bin Locator Sederhana

> Versi 0.1 · 16 Desember 2026 · Status: Draf · Acuan: [prd.md](prd.md), [erd.md](erd.md), [tech.md](tech.md)

## 1. Ringkasan endpoint

Base URL: `/api/v1`

| # | Method | Path | Akses | Fitur |
| - | ------ | ---- | ----- | ----- |
| 1 | GET | `/health` | publik | — |
| 2 | POST | `/auth/login` | publik | F1 |
| 3 | POST | `/auth/logout` | login | F1 |
| 4 | GET | `/auth/me` | login | F1 |
| 5 | GET | `/items/search` | login | F2 |
| 6 | GET | `/items/by-barcode/{barcode}` | login | F3 |
| 7 | GET | `/items/{id}` | login | F4 |
| 8 | GET | `/map` | login | F5 |
| 9 | GET | `/items` | admin | F6 |
| 10 | POST | `/items` | admin | F6 |
| 11 | PUT | `/items/{id}` | admin | F6 |
| 12 | DELETE | `/items/{id}` | admin | F6 |
| 13 | GET | `/zones` | admin | F7 |
| 14 | POST | `/zones` | admin | F7 |
| 15 | PUT | `/zones/{id}` | admin | F7 |
| 16 | DELETE | `/zones/{id}` | admin | F7 |
| 17 | GET | `/racks` | admin | F7 |
| 18 | POST | `/racks` | admin | F7 |
| 19 | PUT | `/racks/{id}` | admin | F7 |
| 20 | DELETE | `/racks/{id}` | admin | F7 |
| 21 | GET | `/users` | admin | F8 |
| 22 | POST | `/users` | admin | F8 |
| 23 | PUT | `/users/{id}` | admin | F8 |

"login" berarti bisa diakses picker maupun admin. Tidak ada endpoint untuk menghapus user (akun hanya dinonaktifkan).

## 2. Konvensi umum

### 2.1 Format

- Request dan response memakai JSON UTF-8 (`Content-Type: application/json`).
- Nama field memakai `snake_case`.
- Waktu memakai ISO 8601 UTC, contoh `"2026-12-16T08:30:00Z"`.
- ID berupa integer.
- `PUT` mengganti **seluruh** field yang bisa diubah, jadi semua field wajib dikirim.
- String di-*trim* oleh backend sebelum divalidasi.

### 2.2 Autentikasi

```
Authorization: Bearer <token>
```

| Kondisi | Status | `code` |
| ------- | ------ | ------ |
| Header tidak ada, token salah, kedaluwarsa, atau akun nonaktif | 401 | `UNAUTHENTICATED` |
| Picker mengakses endpoint admin | 403 | `FORBIDDEN` |

### 2.3 Response sukses

Objek tunggal:

```json
{ "data": { ... } }
```

Daftar tanpa paginasi:

```json
{ "data": [ ... ] }
```

Daftar dengan paginasi (hanya `GET /items`):

```json
{
  "data": [ ... ],
  "meta": { "page": 1, "per_page": 50, "total": 1234 }
}
```

`DELETE` yang berhasil mengembalikan **204 No Content** tanpa body.

### 2.4 Response error

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Data tidak valid",
    "fields": {
      "sku": "SKU wajib diisi",
      "level": "Level minimal 1"
    }
  }
}
```

- `message` selalu berbahasa Indonesia dan boleh langsung ditampilkan ke pengguna.
- `fields` hanya ada pada `VALIDATION_ERROR` dan `DUPLICATE`. Key-nya adalah nama field di request.

| Status | `code` | Kapan |
| ------ | ------ | ----- |
| 400 | `VALIDATION_ERROR` | Body/query tidak valid atau tidak bisa di-parse |
| 401 | `UNAUTHENTICATED` | Lihat §2.2 |
| 401 | `INVALID_CREDENTIALS` | Username atau password salah |
| 403 | `ACCOUNT_INACTIVE` | Login dengan password benar, tetapi akun nonaktif |
| 403 | `FORBIDDEN` | Peran tidak berhak |
| 404 | `NOT_FOUND` | Data tidak ada (pesan menyebut jenis datanya) |
| 409 | `DUPLICATE` | Nilai unik sudah dipakai (SKU, barcode, username, kode zona, kode rak dalam zona) |
| 409 | `IN_USE` | Zona/rak masih dipakai sehingga tidak bisa dihapus |
| 409 | `GRID_CONFLICT` | Posisi rak sudah terisi, area zona tumpang tindih, atau ada rak yang jatuh di luar area zona baru |
| 409 | `LAST_ADMIN` | Perubahan akan meninggalkan 0 admin aktif |
| 409 | `SELF_CHANGE` | Admin mencoba menonaktifkan atau menurunkan peran akunnya sendiri |
| 429 | `RATE_LIMITED` | Terlalu banyak percobaan login |
| 500 | `INTERNAL_ERROR` | Kesalahan server ("Terjadi kesalahan pada server") |

### 2.5 Objek bersama

**`Location`**

```json
{
  "code": "A-03-2",
  "zone": { "id": 1, "code": "A", "name": "Makanan Kering" },
  "rack": { "id": 5, "code": "03" },
  "level": 2
}
```

`code` = `zone.code` + `-` + `rack.code` + `-` + `level`.

**`Item`**

```json
{
  "id": 12,
  "sku": "MKN-0012",
  "name": "Mi Instan Goreng 85g",
  "barcode": "8991234567890",
  "location": { "...": "Location" },
  "created_at": "2026-12-16T08:30:00Z",
  "updated_at": "2026-12-16T08:30:00Z"
}
```

**`User`**

```json
{
  "id": 2,
  "username": "picker01",
  "name": "Siti",
  "role": "picker",
  "is_active": true,
  "created_at": "2026-12-16T08:30:00Z",
  "updated_at": "2026-12-16T08:30:00Z"
}
```

`password_hash` tidak pernah dikirim.

### 2.6 Aturan validasi field

| Field | Aturan |
| ----- | ------ |
| `username` | 3–30 karakter, `a-z 0-9 . _ -`, tidak peka huruf besar/kecil, unik |
| `name` (user) | 1–100 karakter |
| `password` | 8–72 karakter |
| `role` | `picker` atau `admin` |
| `sku` | 1–50 karakter, tanpa spasi, unik (tidak peka huruf besar/kecil) |
| `name` (item) | 1–200 karakter |
| `barcode` | 1–64 karakter, tanpa spasi, unik |
| `level` | integer 1–99 |
| `zone.code` | 1–5 karakter `A-Z 0-9`, disimpan sebagai huruf besar, unik |
| `zone.name` | 1–100 karakter |
| `rack.code` | 1–10 karakter `A-Z 0-9`, disimpan sebagai huruf besar, unik per zona |
| `grid_x`, `grid_y` | integer 0–199 |
| `grid_w`, `grid_h` | integer 1–200, dan area tidak melewati sel 199 |

---

## 3. Health

### `GET /health`

**200**

```json
{ "data": { "status": "ok" } }
```

## 4. Auth

### `POST /auth/login`

Request:

```json
{ "username": "picker01", "password": "rahasia123" }
```

**200**

```json
{
  "data": {
    "token": "q3V9yYb8...base64url",
    "expires_at": "2026-12-23T08:30:00Z",
    "user": { "...": "User" }
  }
}
```

Error: `400 VALIDATION_ERROR`, `401 INVALID_CREDENTIALS` ("Username atau password salah"), `403 ACCOUNT_INACTIVE` ("Akun Anda dinonaktifkan. Hubungi admin."), dan `429 RATE_LIMITED`.

### `POST /auth/logout`

Menghapus sesi yang dipakai request ini.

**204** tanpa body.

### `GET /auth/me`

**200** `{ "data": User }`

---

## 5. Picker: pencarian, detail, denah

### `GET /items/search`

| Query | Wajib | Keterangan |
| ----- | ----- | ---------- |
| `q` | ya | 1–100 karakter setelah di-trim |
| `limit` | tidak | 1–50, default 20 |

Pencarian fuzzy atas nama dan SKU (lihat [tech.md §3.5](tech.md)). Hasil diurutkan dari skor tertinggi.

**200**

```json
{
  "data": [
    {
      "id": 12,
      "sku": "MKN-0012",
      "name": "Mi Instan Goreng 85g",
      "barcode": "8991234567890",
      "location": { "...": "Location" },
      "score": 90,
      "created_at": "2026-12-16T08:30:00Z",
      "updated_at": "2026-12-16T08:30:00Z"
    }
  ]
}
```

Bila tidak ada yang cocok, backend tetap mengembalikan **200** dengan `"data": []`. Aplikasi lalu menampilkan "Barang tidak ditemukan. Periksa ejaan atau coba scan barcode."

### `GET /items/by-barcode/{barcode}`

Pencocokan **persis** (case-sensitive) untuk hasil scan (F3). `{barcode}` di-URL-encode.

**200** `{ "data": Item }`

**404** `NOT_FOUND`: "Barang dengan barcode 8991234567890 tidak ditemukan"

### `GET /items/{id}`

**200** `{ "data": Item }`

**404** `NOT_FOUND`: "Barang tidak ditemukan"

### `GET /map`

Seluruh denah, untuk digambar dan disorot di layar detail (F5).

**200**

```json
{
  "data": {
    "grid": { "cols": 20, "rows": 12 },
    "zones": [
      {
        "id": 1,
        "code": "A",
        "name": "Makanan Kering",
        "grid_x": 0, "grid_y": 0, "grid_w": 6, "grid_h": 5,
        "racks": [
          { "id": 5, "code": "03", "grid_x": 2, "grid_y": 1 }
        ]
      }
    ]
  }
}
```

- `grid.cols` = nilai maksimum `grid_x + grid_w` dari semua zona; `grid.rows` = nilai maksimum `grid_y + grid_h`. Bila belum ada zona, keduanya bernilai 0.
- Zona diurutkan berdasarkan `code`, dan rak diurutkan berdasarkan `code`.
- Untuk menyorot tujuan, aplikasi mencocokkan `location.zone.id` dan `location.rack.id` dari `Item`.

---

## 6. Admin: barang (F6)

### `GET /items`

| Query | Default | Keterangan |
| ----- | ------- | ---------- |
| `q` | — | Filter substring pada SKU, nama, atau barcode (tidak fuzzy) |
| `zone_id` | — | Filter per zona |
| `rack_id` | — | Filter per rak |
| `page` | 1 | ≥ 1 |
| `per_page` | 50 | 1–100 |

Urutan: `sku` naik.

**200** `{ "data": [Item], "meta": { "page", "per_page", "total" } }`

### `POST /items`

```json
{
  "sku": "MKN-0012",
  "name": "Mi Instan Goreng 85g",
  "barcode": "8991234567890",
  "rack_id": 5,
  "level": 2
}
```

**201** `{ "data": Item }`

Error:
- `400 VALIDATION_ERROR`, termasuk `rack_id` yang tidak ada ("Rak tidak ditemukan")
- `409 DUPLICATE`, contoh `fields: { "sku": "SKU sudah dipakai" }` atau `{ "barcode": "Barcode sudah dipakai barang lain" }`

### `PUT /items/{id}`

Body sama dengan `POST`. Memindahkan lokasi (user story 8) cukup dengan mengganti `rack_id` dan/atau `level`.

**200** `{ "data": Item }`

Error: `400`, `404`, `409 DUPLICATE`.

### `DELETE /items/{id}`

Hapus permanen.

**204**. Error: `404`.

---

## 7. Admin: zona (F7)

**`Zone`** (respons admin)

```json
{
  "id": 1,
  "code": "A",
  "name": "Makanan Kering",
  "grid_x": 0, "grid_y": 0, "grid_w": 6, "grid_h": 5,
  "rack_count": 4,
  "created_at": "2026-12-16T08:30:00Z",
  "updated_at": "2026-12-16T08:30:00Z"
}
```

### `GET /zones`

Urutan: `code` naik. **200** `{ "data": [Zone] }`

### `POST /zones`

```json
{ "code": "A", "name": "Makanan Kering", "grid_x": 0, "grid_y": 0, "grid_w": 6, "grid_h": 5 }
```

**201** `{ "data": Zone }`

Error: `400`, `409 DUPLICATE` (kode), `409 GRID_CONFLICT` ("Area zona bertumpuk dengan zona B").

### `PUT /zones/{id}`

Body sama dengan `POST`.

**200** `{ "data": Zone }`

Error: `400`, `404`, `409 DUPLICATE`, `409 GRID_CONFLICT` (bertumpuk dengan zona lain, atau "2 rak akan berada di luar area zona").

### `DELETE /zones/{id}`

**204**

Error: `404`, `409 IN_USE` ("Zona masih memiliki 4 rak. Hapus atau pindahkan raknya dulu.").

---

## 8. Admin: rak (F7)

**`Rack`** (respons admin)

```json
{
  "id": 5,
  "zone": { "id": 1, "code": "A", "name": "Makanan Kering" },
  "code": "03",
  "grid_x": 2,
  "grid_y": 1,
  "item_count": 7,
  "created_at": "2026-12-16T08:30:00Z",
  "updated_at": "2026-12-16T08:30:00Z"
}
```

### `GET /racks`

| Query | Keterangan |
| ----- | ---------- |
| `zone_id` | Opsional, untuk filter per zona |

Urutan: kode zona, lalu kode rak. **200** `{ "data": [Rack] }`

### `POST /racks`

```json
{ "zone_id": 1, "code": "03", "grid_x": 2, "grid_y": 1 }
```

**201** `{ "data": Rack }`

Error:
- `400 VALIDATION_ERROR`: `zone_id` tidak ada, atau posisi berada di luar area zona ("Posisi rak harus berada di dalam area zona A")
- `409 DUPLICATE`: "Kode rak 03 sudah ada di zona A"
- `409 GRID_CONFLICT`: "Sel (2,1) sudah ditempati rak A-04"

### `PUT /racks/{id}`

Body sama dengan `POST`. Rak boleh dipindah ke zona lain, dan barang di dalamnya ikut pindah.

**200** `{ "data": Rack }`. Error sama dengan `POST`, ditambah `404`.

### `DELETE /racks/{id}`

**204**

Error: `404`, `409 IN_USE` ("Rak masih dipakai oleh 7 barang. Pindahkan barangnya dulu.").

---

## 9. Admin: pengguna (F8)

### `GET /users`

| Query | Keterangan |
| ----- | ---------- |
| `is_active` | Opsional: `true` / `false` |

Urutan: `username` naik. **200** `{ "data": [User] }`

### `POST /users`

```json
{ "username": "picker02", "name": "Budi", "password": "rahasia123", "role": "picker" }
```

Akun baru selalu aktif.

**201** `{ "data": User }`

Error: `400`, `409 DUPLICATE` ("Username sudah dipakai").

### `PUT /users/{id}`

```json
{ "name": "Budi S.", "role": "admin", "is_active": true, "password": null }
```

- `username` tidak bisa diubah.
- `password`: `null` berarti password tidak diubah. Bila diisi string, password diganti dan semua sesi user itu dihapus.
- `is_active: false` menghapus semua sesi user itu, sehingga user langsung keluar.

**200** `{ "data": User }`

Error:
- `400`, `404`
- `409 SELF_CHANGE`: "Anda tidak bisa menonaktifkan atau mengubah peran akun sendiri"
- `409 LAST_ADMIN`: "Harus ada minimal satu admin aktif"

---

## 10. Catatan untuk klien Android

| Situasi | Perilaku aplikasi |
| ------- | ----------------- |
| 401 dari endpoint mana pun (kecuali login) | Hapus token, kembali ke Login, tampilkan "Sesi berakhir, silakan login lagi" |
| 403 `FORBIDDEN` | Tampilkan pesan dari server; seharusnya tidak terjadi karena menu admin disembunyikan dari picker |
| 400 dengan `fields` | Tampilkan pesan di bawah input terkait (`supportingText`, `isError = true`) |
| 409 | Tampilkan `message` di `Snackbar`; bila ada `fields`, tandai juga input terkait |
| Tidak ada koneksi / timeout | "Tidak dapat terhubung ke server. Periksa koneksi Anda." beserta tombol "Coba lagi" |
| 500 | Tampilkan `message` dari server |
