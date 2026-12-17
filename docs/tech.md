# Tech — Bin Locator Sederhana

> Versi 0.2 · 16 Desember 2026 · Status: Draf · Acuan: [prd.md](prd.md), [erd.md](erd.md), [api-contract.md](api-contract.md), [ui-checklist.md](ui-checklist.md)
>
> Perubahan 0.2: backend dan mobile disusun dengan **clean architecture**. Lapisannya domain → use case → adapter, dengan aturan dependensi yang dipaksakan oleh alat (lihat §2).

## 1. Gambaran arsitektur

```
┌──────────────────────────┐   HTTPS/JSON    ┌─────────────────────────┐
│  Aplikasi Android        │  Bearer token   │  Backend Go + Fiber     │
│  Kotlin · Jetpack Compose│ ──────────────▶ │  REST /api/v1  (:3000)  │
│  Material Design 3       │                 │                         │
│  ML Kit + CameraX (scan) │ ◀────────────── │  SQLite (modernc)       │
└──────────────────────────┘                 │  data/bin-locator.db    │
                                             └─────────────────────────┘
```

- Satu aplikasi Android untuk dua peran. Menu admin hanya tampil bila `role = admin`, dan backend tetap memeriksa peran di setiap endpoint admin.
- Tidak ada web frontend dan tidak ada aplikasi iOS.
- Docker **opsional** dan hanya untuk backend (`docker-compose.yml` di root). Cara utama tetap `go run`; aplikasi Android selalu di-build di host (lihat §6.1).
- **Sumber kebenaran aturan bisnis ada di backend** (lapisan domain dan use case). Aplikasi Android hanya memvalidasi untuk kenyamanan pengguna, lalu mengikuti putusan server.

## 2. Prinsip clean architecture

```
        ┌───────────────────────────────────────────────┐
        │  Frameworks & drivers                         │
        │  Fiber, SQLite, bcrypt · Compose, Retrofit,   │
        │  DataStore, CameraX, ML Kit, Hilt             │
        │   ┌───────────────────────────────────────┐   │
        │   │  Adapter                              │   │
        │   │  handler HTTP, repo SQLite ·          │   │
        │   │  ViewModel, repo impl, DTO mapper     │   │
        │   │   ┌───────────────────────────────┐   │   │
        │   │   │  Use case (+ port/interface)  │   │   │
        │   │   │   ┌───────────────────────┐   │   │   │
        │   │   │   │  Domain               │   │   │   │
        │   │   │   │  entitas, aturan,     │   │   │   │
        │   │   │   │  error domain         │   │   │   │
        │   │   │   └───────────────────────┘   │   │   │
        │   │   └───────────────────────────────┘   │   │
        │   └───────────────────────────────────────┘   │
        └───────────────────────────────────────────────┘
              dependensi hanya boleh mengarah ke dalam →
```

| Aturan                                                                                   | Backend (Go)                              | Mobile (Kotlin)                                                                                         |
| ---------------------------------------------------------------------------------------- | ----------------------------------------- | ------------------------------------------------------------------------------------------------------- |
| Domain tidak mengimpor apa pun selain library standar                                    | `internal/domain`                         | modul Gradle `:domain` (Kotlin/JVM murni, tanpa Android SDK)                                            |
| Use case hanya bergantung ke domain dan **port** (interface) yang ia definisikan sendiri | `internal/usecase`                        | `:domain` (paket `usecase` & `repository`)                                                              |
| Implementasi port (DB, HTTP client, hash, penyimpanan) ada di adapter                    | `internal/adapter/...`                    | modul `:data`                                                                                           |
| UI/transport hanya memanggil use case                                                    | `internal/adapter/httpapi`                | modul `:app` (ViewModel)                                                                                |
| Perakitan dependensi (wiring) di satu tempat                                             | `cmd/server/main.go` (manual DI)          | Hilt module di `:app`                                                                                   |
| Penegakan                                                                                | `golangci-lint` + `depguard` (lihat §3.9) | Batas modul Gradle: `:domain` tidak bisa melihat `:data`/Android, jadi pelanggaran gagal saat kompilasi |

Aplikasinya kecil, jadi kami memilih bentuk yang **pragmatis**:

- Tidak ada lapisan "interface adapter" terpisah dari "framework". Adapter Fiber dan SQLite langsung memakai library-nya.
- Satu use case berupa satu method pada service per fitur, misalnya `ItemService.Create`, bukan satu struct per aksi.
- DTO HTTP dan model domain tetap dipisah, supaya format API tidak bocor ke domain.

## 3. Backend

### 3.1 Stack

| Komponen        | Pilihan                                                                                                   | Lapisan          |
| --------------- | --------------------------------------------------------------------------------------------------------- | ---------------- |
| Bahasa          | Go ≥ 1.24                                                                                                 | —                |
| Web framework   | `github.com/gofiber/fiber/v2`                                                                             | adapter/httpapi  |
| Database        | SQLite via `modernc.org/sqlite` (pure Go, tanpa CGO)                                                      | adapter/sqlite   |
| Akses data      | `database/sql` + SQL manual, tanpa ORM                                                                    | adapter/sqlite   |
| Migrasi         | File `.sql` bernomor di-embed (`go:embed`), dijalankan saat start; versi dicatat di `PRAGMA user_version` | adapter/sqlite   |
| Password        | `golang.org/x/crypto/bcrypt` (cost 10)                                                                    | adapter/security |
| Fuzzy search    | Levenshtein & skor ditulis sendiri dengan library standar (domain hanya boleh stdlib, §2)                 | domain/search    |
| Test            | `testing`, fake in-memory untuk port, `app.Test()` Fiber, SQLite `:memory:`                               | semua            |
| Lint arsitektur | `golangci-lint` dengan `depguard`                                                                         | —                |

### 3.2 Struktur paket

```
backend/
├── cmd/server/main.go            composition root: baca config, buka DB, rakit adapter → use case → handler
├── internal/
│   ├── domain/                   ← TIDAK mengimpor paket internal lain maupun library pihak ketiga
│   │   ├── item.go               Item, Location (+ Location.Code() → "A-03-2"), aturan field
│   │   ├── zone.go rack.go       Zone, Rack, GridArea; Contains(), Overlaps()
│   │   ├── user.go session.go    User, Role, Session
│   │   ├── errors.go             *domain.Error{Code, Message, Fields} + konstruktor:
│   │   │                         Validation, NotFound, Duplicate, InUse, Conflict(code, msg);
│   │   │                         ErrNoRecord = sentinel yang dikembalikan repo bila baris tidak ada
│   │   └── search/               fuzzy: Normalize(), Score() — fungsi murni
│   ├── usecase/                  ← hanya mengimpor domain
│   │   ├── ports.go              port lintas fitur: Clock, TxManager, PasswordHasher, TokenGenerator
│   │   │                         (port repository didefinisikan di file fiturnya, mis. ItemRepository di item.go)
│   │   ├── auth.go               AuthService: Login, Logout, Authenticate(token) → User
│   │   ├── item.go               ItemService: Search, GetByID, GetByBarcode, List, Create, Update, Delete
│   │   ├── zone.go rack.go       ZoneService, RackService (CRUD + aturan grid & RESTRICT)
│   │   ├── user.go               UserService (CRUD, nonaktifkan, LAST_ADMIN, SELF_CHANGE)
│   │   └── mapview.go            MapService: Get → MapLayout
│   ├── adapter/
│   │   ├── httpapi/              ← mengimpor usecase & domain; satu-satunya yang mengimpor Fiber
│   │   │   ├── response.go       ErrorHandler (error domain → status + code + message), helper data/ID/body
│   │   │   ├── middleware.go     RequireAuth (→ AuthService.Authenticate), RequireAdmin
│   │   │   └── <resource>_handler.go  interface use case yang dibutuhkan handler, DTO request/response
│   │   │                         + mapper, Register(router), handler per endpoint
│   │   ├── sqlite/               ← mengimpor usecase (port) & domain; satu-satunya yang mengimpor driver SQLite
│   │   │   ├── db.go             Open(), PRAGMA, TxManager
│   │   │   ├── migrations/*.sql  + migrate.go
│   │   │   ├── seed.go
│   │   │   └── *_repo.go         implementasi repository; ubah UNIQUE/FK error → error domain
│   │   └── security/             bcrypt PasswordHasher, crypto/rand TokenGenerator (+ SHA-256)
│   └── config/                   baca env → struct Config
├── data/                         file SQLite (di-.gitignore)
└── go.mod
```

Contoh port (`usecase/item.go`):

```go
type ItemRepository interface {
    FindByID(ctx context.Context, id int64) (domain.Item, error)
    FindByBarcode(ctx context.Context, barcode string) (domain.Item, error)
    ListAll(ctx context.Context) ([]domain.Item, error)                       // kandidat fuzzy search
    List(ctx context.Context, f ItemFilter, p Page) ([]domain.Item, int, error)
    Create(ctx context.Context, it domain.Item) (domain.Item, error)
    Update(ctx context.Context, it domain.Item) (domain.Item, error)
    Delete(ctx context.Context, id int64) error
    CountByRack(ctx context.Context, rackID int64) (int, error)
}

type TxManager interface {
    // fn dijalankan dalam satu transaksi; repo yang diambil dari ctx memakai tx tersebut.
    WithinTx(ctx context.Context, fn func(ctx context.Context) error) error
}
```

### 3.3 Letak aturan bisnis

| Aturan                                                                               | Lapisan                                                                         | Catatan                                                                                   |
| ------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------- |
| Format & panjang field (SKU, barcode, level 1–99, kode zona/rak, username, password) | domain (`NewItem`, `NewZone`, ...)                                              | Mengembalikan `ValidationError{Fields}` berpesan Bahasa Indonesia                         |
| Kode lokasi `A-03-2`                                                                 | domain (`Location.Code()`)                                                      |                                                                                           |
| Rak harus di dalam area zona; area zona tidak boleh tumpang tindih                   | domain (`GridArea.Contains/Overlaps`) dipanggil oleh use case                   |                                                                                           |
| Keunikan SKU, barcode, username, kode zona, kode rak per zona                        | use case (cek lebih dulu) + adapter sqlite (constraint UNIQUE → `ErrDuplicate`) | Constraint DB menjadi jaring pengaman bila dua request terjadi bersamaan                  |
| Zona/rak yang masih dipakai tidak boleh dihapus                                      | use case (`CountByRack`, hitung rak) + FK RESTRICT                              |                                                                                           |
| Minimal satu admin aktif; tidak boleh mengubah akun sendiri                          | use case `UserService`, di dalam `TxManager.WithinTx`                           |                                                                                           |
| Nonaktifkan user / ganti password → hapus semua sesinya                              | use case, di dalam transaksi yang sama                                          |                                                                                           |
| Login, cek akun aktif, sesi kedaluwarsa                                              | use case `AuthService` (memakai `PasswordHasher`, `TokenGenerator`, `Clock`)    |                                                                                           |
| Peran admin untuk endpoint admin                                                     | adapter http (`RequireAdmin`)                                                   | Otorisasi per route; use case menerima user yang sudah terverifikasi                      |
| Skor fuzzy                                                                           | domain/search (murni)                                                           | Use case mengambil kandidat dari repo, lalu memberi skor, mengurutkan, dan memotong hasil |

### 3.4 Konfigurasi (`backend/.env`, opsional)

| Variabel              | Default                 | Keterangan                                            |
| --------------------- | ----------------------- | ----------------------------------------------------- |
| `PORT`                | `3000`                  |                                                       |
| `DB_FILE`             | `./data/bin-locator.db` | Relatif terhadap folder `backend/`                    |
| `SESSION_TTL_HOURS`   | `168`                   | Masa berlaku token (7 hari)                           |
| `SEED_ADMIN_PASSWORD` | `admin123`              | Hanya dipakai saat seed pertama; ganti untuk produksi |

`.env` tidak di-commit dan tidak dibaca oleh asisten AI. Contoh isinya ada di `.env.example`.

### 3.5 Database (adapter/sqlite)

- Saat koneksi dibuka: `PRAGMA foreign_keys = ON`, `PRAGMA journal_mode = WAL`, `PRAGMA busy_timeout = 5000`.
- `db.SetMaxOpenConns(1)` agar penulisan sederhana tanpa konflik lock. Beban ini cukup untuk skala satu gudang.
- `TxManager` menaruh `*sql.Tx` di `context`. Setiap repo memakai tx itu bila ada, dan memakai `*sql.DB` bila tidak.
- Jika file database belum ada, backend menjalankan migrasi lalu **seed** data contoh: 1 admin (`admin`, password `SEED_ADMIN_PASSWORD`), 1 picker (`picker`, password `picker123`), 3 zona, sekitar 12 rak, dan sekitar 30 barang.
- Reset database: hapus `backend/data/bin-locator.db` lalu jalankan backend lagi.

### 3.6 Autentikasi & otorisasi

1. Handler `POST /auth/login` memanggil `AuthService.Login`. Service itu memeriksa password lewat port `PasswordHasher`, lalu memastikan akun aktif.
2. `TokenGenerator` membuat token acak 32 byte (base64url) beserta `sha256(token)`. Hanya hash-nya yang disimpan lewat `SessionRepository`.
3. Klien mengirim header `Authorization: Bearer <token>`.
4. Middleware `RequireAuth` (adapter) memanggil `AuthService.Authenticate(token)`, yang memeriksa hash, `expires_at` (lewat `Clock`), dan `is_active`. User yang valid ditaruh di `c.Locals("user")`.
5. Middleware `RequireAdmin` menolak request dengan 403 bila `role != admin`.
6. Endpoint login dibatasi middleware `limiter` Fiber: 10 percobaan per menit per IP.

### 3.7 Pencarian fuzzy (F2)

Target: ≤ 1 detik untuk ratusan hingga beberapa ribu SKU.

1. `ItemService.Search` mengambil kandidat lewat `ItemRepository.ListAll`.
2. `search.Normalize` mengubah teks ke huruf kecil, menghilangkan aksen, mengganti tanda baca dengan spasi, dan merapikan spasi.
3. `search.Score(query, item)`:
   - SKU sama persis: 100
   - SKU atau nama diawali query: 90
   - Query adalah substring SKU atau nama: 80
   - Setiap kata query cocok (awalan/substring) dengan salah satu kata nama: 60 + bonus
   - Toleransi salah ketik memakai jarak Levenshtein per kata. Batasnya ≤ 1 untuk kata 4–6 huruf dan ≤ 2 untuk kata ≥ 7 huruf. Skor 40 – (jarak × 10).
4. Buang barang dengan skor 0, urutkan berdasarkan skor (turun) lalu nama (naik), dan ambil sejumlah `limit`.
5. Bila nanti lambat, cache kandidat dapat ditambahkan sebagai **decorator** `ItemRepository` di adapter, tanpa mengubah use case. Pilihan lain: adapter FTS5.

### 3.8 Penanganan error & logging

- Domain dan use case hanya mengembalikan error domain (§3.2). Adapter sqlite menerjemahkan error driver menjadi error domain, dan tidak ada error SQL yang keluar dari adapter.
- `adapter/httpapi/response.go` memetakan error domain ke status dan `code` sesuai [api-contract.md §2.4](api-contract.md). Error yang tidak dikenal menjadi 500 "Terjadi kesalahan pada server", dan detailnya hanya ditulis ke log.
- Middleware `recover` dan `logger` Fiber dipasang. Password dan token tidak pernah ditulis ke log.

### 3.9 Penegakan aturan dependensi

`.golangci.yml` memakai `depguard`:

| Paket                          | Dilarang mengimpor                                                                                                            |
| ------------------------------ | ----------------------------------------------------------------------------------------------------------------------------- |
| `internal/domain/...`          | `internal/usecase`, `internal/adapter`, `github.com/gofiber/*`, `modernc.org/sqlite`, `database/sql`, `golang.org/x/crypto/*` |
| `internal/usecase/...`         | `internal/adapter`, `github.com/gofiber/*`, `modernc.org/sqlite`, `database/sql`, `golang.org/x/crypto/*`                     |
| `internal/adapter/sqlite/...`  | `internal/adapter/httpapi`, `github.com/gofiber/*`                                                                            |
| `internal/adapter/httpapi/...` | `internal/adapter/sqlite`, `modernc.org/sqlite`, `database/sql`                                                               |

Hanya `cmd/server` yang boleh mengimpor semuanya.

## 4. Mobile (Android)

### 4.1 Stack

| Komponen          | Pilihan                                                                                                                                                                                                                             | Modul                                            |
| ----------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------ |
| Bahasa            | Kotlin 2.x                                                                                                                                                                                                                          | semua                                            |
| UI                | Jetpack Compose (Compose BOM) + **Material Design 3** (`androidx.compose.material3`)                                                                                                                                                | `:app`                                           |
| Presentasi        | MVVM/UDF: `ViewModel` + `StateFlow<UiState>` + event satu arah                                                                                                                                                                      | `:app`                                           |
| Navigasi          | Navigation Compose (route type-safe)                                                                                                                                                                                                | `:app`                                           |
| DI                | Hilt                                                                                                                                                                                                                                | `:app` (module), `:data` (`@Inject constructor`) |
| Coroutines        | `kotlinx-coroutines-core`                                                                                                                                                                                                           | `:domain` (hanya core), lainnya                  |
| HTTP              | Retrofit + OkHttp + `kotlinx.serialization`                                                                                                                                                                                         | `:data`                                          |
| Penyimpanan token | DataStore Preferences                                                                                                                                                                                                               | `:data`                                          |
| Scan barcode      | CameraX (`PreviewView` lewat `AndroidView`) + ML Kit Barcode Scanning (bundled, on-device)                                                                                                                                          | `:app`                                           |
| Gambar denah      | Compose `Canvas`                                                                                                                                                                                                                    | `:app`                                           |
| Test              | JUnit 4, Turbine, `kotlinx-coroutines-test`, OkHttp `MockWebServer`, Compose UI Test; Robolectric hanya untuk test ViewModel yang membaca argumen navigasi (`SavedStateHandle.toRoute()` butuh `Bundle` asli), dijalankan di SDK 34 | semua                                            |
| SDK               | `minSdk 26`, `targetSdk`/`compileSdk 35`                                                                                                                                                                                            |                                                  |
| Build             | AGP 8.10, Kotlin 2.1, Gradle 8.14 (wrapper), JDK 17                                                                                                                                                                                 |                                                  |

Semua versi dikunci di `gradle/libs.versions.toml`.

### 4.2 Modul & paket

```
mobile/
├── domain/        (Kotlin/JVM murni — plugin kotlin("jvm"), TANPA Android SDK)
│   └── src/main/kotlin/.../domain/
│       ├── model/        Item, Location, Zone, Rack, MapLayout, User, Role, Page<T>
│       ├── error/        DomainError (sealed): Network, Unauthenticated, Forbidden,
│       │                 NotFound, Validation(fields), Conflict(code), Server — membawa message
│       ├── repository/   interface: AuthRepository, ItemRepository, MapRepository,
│       │                 ZoneRepository, RackRepository, UserRepository, SessionRepository
│       └── usecase/      LoginUseCase, LogoutUseCase, ObserveSessionUseCase, RefreshSessionUseCase,
│                         SearchItemsUseCase, GetItemByBarcodeUseCase, GetItemUseCase,
│                         GetMapUseCase, Save/Delete/ListItemsUseCase,
│                         Save/Delete/ListZonesUseCase, Save/Delete/ListRacksUseCase,
│                         Save/ListUsersUseCase, Get{Zone,Rack,User}UseCase (API tanpa GET by id:
│                         dicari dari daftar)
├── data/          (Android library — bergantung ke :domain)
│   └── src/main/kotlin/.../data/
│       ├── remote/       BinLocatorApi (Retrofit), dto/*, AuthInterceptor,
│       │                 ErrorMapper (HTTP/IOException → DomainError)
│       ├── local/        SessionDataStore
│       ├── mapper/       DTO ↔ domain model
│       └── repository/   *RepositoryImpl (implementasi interface :domain)
└── app/           (Android application — bergantung ke :domain & :data)
    └── src/main/kotlin/.../
        ├── di/           Hilt module: @Binds RepositoryImpl → interface, Retrofit, DataStore
        ├── ui/theme/     Material 3 theme, typography, dynamic color
        ├── ui/navigation/ NavHost, route, guard peran (admin)
        ├── ui/component/ komponen bersama (LocationBadge, WarehouseMap, ErrorState, ...)
        └── feature/
            ├── login/ search/ scan/ detail/
            └── admin/items/ admin/itemform/ admin/zones/ admin/zoneform/
                admin/rackform/ admin/users/ admin/userform/
                  └── tiap fitur: XxxRoute.kt, XxxScreen.kt, XxxViewModel.kt,
                      XxxContract.kt, XxxDestination.kt
```

Aturan:

- `:domain` tidak bisa mengimpor Android, Retrofit, maupun `:data`, dan kompilasi gagal bila dilanggar.
- ViewModel **hanya** bergantung ke use case dari `:domain`, tidak boleh ke `RepositoryImpl`, Retrofit, atau DTO.
- Use case yang hanya meneruskan panggilan ke repository tetap dibuat, supaya ViewModel konsisten. Use case yang punya logika:
  - `SearchItemsUseCase`: abaikan query kosong; potong spasi.
  - `LoginUseCase`: validasi input kosong lalu simpan sesi.
  - `GetItemByBarcodeUseCase`: trim barcode.
- Repository dan use case mengembalikan `DomainResult<T>` (sealed: `Success(value)` / `Failure(error: DomainError)`, didefinisikan di `:domain`). Exception mentah tidak boleh sampai ke UI.
- Konvensi rinci untuk layar Compose (struktur, alur data, penamaan, UI standar) ada di skill `.claude/skills/android-mvvm-screen/reference/conventions.md`.
- CameraX dan ML Kit adalah detail framework, jadi letaknya di `:app/feature/scan`. Hasil analisis berupa `String` barcode yang diteruskan ke `GetItemByBarcodeUseCase`.

### 4.3 Layar

| Layar                                              | Peran | Fitur PRD |
| -------------------------------------------------- | ----- | --------- |
| Login                                              | semua | F1        |
| Cari barang (layar awal)                           | semua | F2, F9    |
| Scan barcode                                       | semua | F3        |
| Detail barang + denah                              | semua | F4, F5    |
| Admin › Barang (daftar, form)                      | admin | F6        |
| Admin › Zona & Rak (daftar, form, pratinjau denah) | admin | F7        |
| Admin › Pengguna (daftar, form)                    | admin | F8        |

Detail tampilan dan perilaku tiap layar ada di [ui-checklist.md](ui-checklist.md).

### 4.4 Pedoman UI (Material Design 3, satu tangan)

- **Dynamic color** aktif di Android 12+. Di versi lebih lama dipakai skema warna bawaan aplikasi. Mendukung tema gelap.
- Kolom pencarian dan tombol Scan berada di **bagian bawah** layar, dalam jangkauan ibu jari.
- Kode lokasi `A-03-2` memakai gaya `displayLarge`.
- Target sentuh minimal 48 dp, dan tombol aksi utama setinggi 56 dp atau lebih.
- Admin memakai `NavigationBar` di bawah (Cari, Barang, Lokasi, Pengguna). Picker hanya melihat layar Cari.
- Semua teks ada di `strings.xml` dalam Bahasa Indonesia.

### 4.5 Pencarian & scan

- `SearchViewModel` menahan query di `MutableStateFlow`, lalu menjalankan `debounce(250)` → `distinctUntilChanged()` → `flatMapLatest { searchItems(it) }`, dengan minimal 1 karakter.
- Scan: ML Kit sementara mengizinkan semua format 1D dan QR (lihat pertanyaan terbuka PRD). Begitu barcode pertama terbaca:
  1. Analisis kamera dihentikan dan HP bergetar singkat.
  2. Aplikasi memanggil `GetItemByBarcodeUseCase`.
  3. Bila sukses, aplikasi membuka Detail. Bila `DomainError.NotFound`, aplikasi menampilkan pesan beserta tombol "Scan lagi".
- Izin kamera diminta saat tombol Scan ditekan pertama kali.

### 4.6 Denah

- `MapRepositoryImpl` mengambil `GET /map` dan menyimpannya di memori (`StateFlow`). Cache dibuang setelah use case simpan/hapus zona atau rak berhasil.
- `WarehouseMap` (komponen `Canvas` di `:app`) menerima `MapLayout` dan `Location` tujuan dari domain, tanpa bergantung ke DTO.
- Zona digambar sebagai `surfaceVariant`, zona tujuan `primaryContainer`, rak `outline`, dan rak tujuan `primary` dengan animasi berkedip pelan. Denah bisa di-zoom dan digeser.

### 4.7 Sesi & jaringan

- `AuthInterceptor` (`:data`) membaca token dari `SessionDataStore`.
- Respons **401** membuat `ErrorMapper` mengembalikan `DomainError.Unauthenticated`. Selain itu `SessionRepository` menghapus token, dan `ObserveSessionUseCase` membuat navigasi kembali ke Login.
- Base URL diatur lewat `BuildConfig.API_BASE_URL` (di `:data`):
  - Debug (emulator): `http://10.5.58.28:3000/api/v1/`
  - Debug (HP fisik): diisi dari `local.properties` (`api.baseUrl=...`)
  - Release: URL HTTPS
- HTTP tanpa TLS hanya diizinkan di build debug (`network_security_config` debug).

## 5. Pengujian per lapisan

| Lapisan                 | Cara uji                                                                                                                                                         | Dependensi luar |
| ----------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------- |
| Backend domain          | Unit test murni: validasi field, `Location.Code()`, `GridArea`, `search.Score`                                                                                   | tidak ada       |
| Backend use case        | Unit test dengan **fake** in-memory untuk semua port (repo, hasher, token, clock, tx). Menguji LAST_ADMIN, SELF_CHANGE, RESTRICT, duplikat, dan sesi kedaluwarsa | tidak ada       |
| Backend adapter sqlite  | Integration test dengan SQLite `:memory:` + migrasi: query, terjemahan error UNIQUE/FK, tx                                                                       | SQLite          |
| Backend adapter httpapi | `app.Test()` dengan **fake use case** (handler bergantung ke interface): setiap endpoint di api-contract, status 2xx/400/401/403/404/409, bentuk JSON            | Fiber           |
| Backend end-to-end      | `cmd/server` dirakit dengan SQLite `:memory:`: alur login → cari → detail, dan RESTRICT hapus                                                                    | Fiber, SQLite   |
| Mobile `:domain`        | Unit test JVM untuk use case dengan fake repository                                                                                                              | tidak ada       |
| Mobile `:data`          | `MockWebServer`: mapping DTO ↔ domain, `ErrorMapper`, header auth                                                                                                | OkHttp          |
| Mobile `:app`           | ViewModel dengan use case asli + **fake repository** (dari `testFixtures` modul `:domain`) + Turbine; Compose UI test layar Login, Cari, Detail                  | Compose         |

Setiap fungsi atau komponen baru wajib disertai test (aturan CLAUDE.md).

## 6. Perintah

| Tujuan                                     | Perintah                                                   |
| ------------------------------------------ | ---------------------------------------------------------- |
| Jalankan backend (migrasi & seed otomatis) | `cd backend && go run ./cmd/server`                        |
| Test backend                               | `cd backend && go test ./...`                              |
| Lint & cek aturan dependensi backend       | `cd backend && golangci-lint run`                          |
| Reset database                             | Hapus `backend/data/bin-locator.db`, lalu jalankan backend |
| Build & pasang aplikasi debug              | `cd mobile && ./gradlew installDebug`                      |
| Test mobile (unit, semua modul)            | `cd mobile && ./gradlew test`                              |
| Test mobile (UI, butuh emulator/HP)        | `cd mobile && ./gradlew connectedDebugAndroidTest`         |

### 6.1 Menjalankan backend & Android bersamaan

Root repo punya `package.json` yang hanya berisi skrip pengembangan (memakai `concurrently`; butuh Node.js ≥ 20.12). Jalankan `npm install` sekali di root.

| Tujuan                       | Perintah                    |
| ---------------------------- | --------------------------- |
| Backend (`go run`) + Android | `npm run dev`               |
| Backend di Docker + Android  | `npm run dev:docker`        |
| Backend saja (`go run`)      | `npm run dev:backend`       |
| Backend saja di Docker       | `docker compose up --build` |
| Android saja                 | `npm run dev:android`       |

- Skrip Android menunggu `GET /api/v1/health` siap, lalu menjalankan `gradlew installDebug`, membuka aplikasi lewat `adb`, dan menampilkan logcat aplikasi. Emulator atau HP harus sudah terhubung (`adb devices`).
- `adb` dicari di `ANDROID_HOME`/`ANDROID_SDK_ROOT` (`platform-tools`), lalu di `PATH`. Application ID bisa diganti lewat env `ANDROID_APP_ID` (default `id.binlocator`).
- Skrip `npm run dev*` memuat `.env` di root lebih dulu; nilainya mengalahkan `backend/.env` saat `go run`.
- Docker Compose membaca `.env` di root (contoh: `.env.example`). Database container disimpan di volume `backend-data`, terpisah dari `backend/data/` milik `go run`. Reset database Docker: `docker compose down -v`.

## 7. Keputusan & asumsi

| #   | Keputusan                                                                                                                                                                         |
| --- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1   | Hanya aplikasi Android; web frontend dihapus dari rencana, iOS di luar cakupan                                                                                                    |
| 2   | Backend Go + Fiber v2, SQLite lewat `modernc.org/sqlite`                                                                                                                          |
| 3   | Scan memakai ML Kit + CameraX (on-device)                                                                                                                                         |
| 4   | Clean architecture pragmatis: domain → use case (+ port) → adapter, wiring manual di `main.go`; aturan dependensi ditegakkan `depguard` (backend) dan batas modul Gradle (mobile) |
| 5   | Mobile dibagi 3 modul: `:domain` (JVM murni), `:data`, `:app`                                                                                                                     |
| 6   | Asumsi: token sesi opaque 7 hari (bukan JWT), disimpan sebagai hash                                                                                                               |
| 7   | Asumsi: pencarian fuzzy dihitung di Go tanpa FTS; ditinjau ulang bila > 10.000 SKU                                                                                                |
| 8   | Asumsi: tidak ada mode offline (sesuai PRD)                                                                                                                                       |
| 9   | Docker opsional, hanya untuk backend; Android dijalankan dari host. Backend + Android dijalankan bersamaan dengan `concurrently` (§6.1)                                           |
