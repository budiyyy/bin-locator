# Konvensi Backend Go Fiber — Bin Locator

Acuan induk: `docs/tech.md` §2–3, `docs/erd.md`, `docs/api-contract.md`.
Bila ada yang bertentangan, **dokumen di `docs/` yang menang**. Perbarui dulu dokumennya, baru file ini dan template-nya.

`<module>` = module path di `backend/go.mod`.

---

## 1. Struktur folder

```
backend/
├── cmd/server/
│   ├── main.go              run(): config → Open DB → Migrate → newApp(db).Listen
│   │                        newApp(db): composition root (satu-satunya tempat wiring)
│   └── main_test.go         test end-to-end lewat newApp + SQLite :memory:
├── internal/
│   ├── config/              Load() dari env/.env
│   ├── domain/              entitas, Input + Clean(), aturan murni, errors.go
│   │   └── search/          fuzzy (fungsi murni)
│   ├── usecase/             <resource>.go = port Repository + Service; ports.go = port lintas fitur
│   └── adapter/
│       ├── sqlite/          db.go (Open, Migrate, TxManager, translateErr), <resource>_repo.go,
│       │   └── migrations/  NNNN_<deskripsi>.sql (di-embed)
│       ├── httpapi/         response.go (ErrorHandler & helper), middleware.go, <resource>_handler.go
│       └── security/        bcrypt hasher, token generator
├── data/                    file SQLite (di-.gitignore)
├── .golangci.yml            depguard: aturan dependensi antar-lapisan
└── .env.example
```

**Satu resource = satu nama file di setiap lapisan.**

| Lapisan | File |
| ------- | ---- |
| domain | `domain/zone.go` |
| use case | `usecase/zone.go` |
| adapter sqlite | `adapter/sqlite/zone_repo.go` |
| adapter httpapi | `adapter/httpapi/zone_handler.go` |

Setiap file punya `_test.go` di sebelahnya.

## 2. Aturan dependensi (ditegakkan `.golangci.yml`)

```
cmd/server ──► adapter/httpapi ──► usecase ──► domain
           └─► adapter/sqlite  ──► usecase ──► domain
```

| Paket | Boleh impor | Dilarang |
| ----- | ----------- | -------- |
| `domain` | stdlib saja | semua paket internal lain, Fiber, `database/sql`, driver, `x/crypto` |
| `usecase` | `domain`, stdlib | `adapter/*`, Fiber, `database/sql`, driver |
| `adapter/sqlite` | `usecase` (port), `domain`, `database/sql`, `modernc.org/sqlite` | `httpapi`, Fiber |
| `adapter/httpapi` | `domain`, Fiber | `adapter/sqlite`, `database/sql`, driver |
| `cmd/server` | semuanya | — |

- `adapter/httpapi` tidak mengimpor `usecase`. Handler bergantung pada **interface miliknya sendiri** (`ZoneUseCase`), dan `*usecase.ZoneService` memenuhinya secara implisit. Dengan begitu handler bisa diuji dengan fake.
- `adapter/sqlite` boleh mengimpor `usecase` untuk pengecekan saat kompilasi: `var _ usecase.ZoneRepository = (*ZoneRepo)(nil)`.

## 3. Alur data satu request

```
HTTP ─► handler: paramID / parseBody → request DTO → toInput()
        └─► use case: in.Clean() (domain) → aturan bisnis → repo (port) [→ TxManager.WithinTx]
              └─► repo sqlite: SQL → scan → entitas domain | translateErr(err)
        ◄── entitas domain → to<Res>Response() → sendData(c, status, dto)
error di mana pun → return err → ErrorHandler → {"error": {code, message, fields}}
```

Aturan:

1. **Handler tipis.** Tugasnya hanya membaca input, memanggil satu method use case, lalu menulis respons. Handler tidak boleh berisi `if` aturan bisnis.
2. **Validasi format field** dilakukan di `domain.<Res>Input.Clean()`: trim, panjang, pola, dan huruf besar untuk kode.
3. **Aturan yang butuh data lain** dilakukan di use case, lewat port repository. Contohnya keunikan, RESTRICT, admin terakhir, grid, dan aturan lain di `tech.md §3.3`.
4. **Operasi lebih dari satu tulis** dibungkus `TxManager.WithinTx`. Repo wajib memakai `r.db.conn(ctx)`; memakai `d.sql` langsung di dalam transaksi akan deadlock.
5. **Repository tidak tahu pesan bisnis.** Bila baris tidak ada, repository mengembalikan `domain.ErrNoRecord`. Error driver diterjemahkan dengan `translateErr`. Use case lalu mengubahnya dengan `notFoundIf(err, msg)`.
6. Use case selalu melakukan pengecekan unik sendiri (pesan per field). `translateErr` → `DUPLICATE` hanya jaring pengaman bila dua request terjadi bersamaan.
7. **Waktu** diambil dari port `Clock`, bukan `time.Now()` di use case. Waktu disimpan sebagai TEXT RFC3339 UTC (`formatTime`/`parseTime`).
8. `context.Context` selalu menjadi parameter pertama. Di handler, context diambil dari `c.UserContext()`.

## 4. Error

| Kebutuhan | Pakai |
| --------- | ----- |
| Field salah | `domain.FieldErrors{}` → `.Add("sku", "SKU wajib diisi")` → `.Err()` |
| Tidak ditemukan | `domain.NotFound("Barang tidak ditemukan")` |
| Unik bentrok | `domain.Duplicate("sku", "SKU sudah dipakai")` |
| Masih dipakai | `domain.InUse("Rak masih dipakai oleh 7 barang. Pindahkan barangnya dulu.")` |
| 409 lain | `domain.Conflict(domain.CodeGridConflict, "...")`; begitu juga `CodeLastAdmin` dan `CodeSelfChange` |
| Bug / infrastruktur | `return err` biasa (boleh dibungkus `fmt.Errorf("...: %w", err)`). `ErrorHandler` menjadikannya 500 tanpa membocorkan detail |

- Pesan **selalu Bahasa Indonesia** dan sama persis dengan contoh di `api-contract.md` bila contohnya ada.
- Key di `Fields` sama dengan nama field JSON di request.
- Error tidak boleh di-log di lapisan dalam. Log hanya dilakukan oleh `ErrorHandler`, dan hanya untuk error yang menjadi 500.

## 5. Penamaan

| Hal | Pola | Contoh |
| --- | ---- | ------ |
| File | `snake_case` tunggal | `zone.go`, `zone_repo.go`, `zone_handler.go` |
| Entitas | PascalCase tunggal | `domain.Zone` |
| Input tulis | `<Res>Input` + method `Clean()` | `domain.ZoneInput` |
| Port repository | `<Res>Repository` (di `usecase/<res>.go`) | `usecase.ZoneRepository` |
| Service | `<Res>Service`, konstruktor `New<Res>Service(repo, clock, ...)` | `usecase.NewZoneService` |
| Method service | kata kerja: `List`, `Get`, `Create`, `Update`, `Delete`, lalu yang khusus | `ItemService.GetByBarcode`, `ItemService.Search` |
| Method repository | `List`, `FindByID`, `FindBy<X>`, `Create`, `Update`, `Delete`, `CountBy<X>`, `ExistsBy<X>` | `RackRepo.CountByZone` |
| Implementasi repository | `<Res>Repo` + `New<Res>Repo(db)` | `sqlite.ZoneRepo` |
| Interface di handler | `<Res>UseCase` | `httpapi.ZoneUseCase` |
| Handler | `<Res>Handler` + `New<Res>Handler(uc)` + `Register(r fiber.Router)` | `httpapi.ZoneHandler` |
| DTO | `<res>Request`, `<res>Response` (tidak diekspor) + `to<Res>Response()` | `zoneRequest` |
| Konstanta pesan | `msg<Res>NotFound` (usecase), `<res>NotFoundMsg` (httpapi) | `msgZoneNotFound` |
| Tabel & route | `snake_case` jamak / `kebab-case` jamak | tabel `zones`, route `/zones` |
| Migrasi | `NNNN_<kata_kerja>_<objek>.sql` | `0003_create_items.sql`, `0005_add_items_barcode_index.sql` |
| Fake test | `fake<Res>Repo` (usecase), `fake<Res>UseCase` (httpapi) | `fakeZoneRepo` |
| Test | `Test<Res><Lapisan>_<Kasus>`; subtest `t.Run` dalam Bahasa Indonesia | `TestZoneService_CreateInvalidTidakMenyimpan` |

Identifier ditulis dalam bahasa Inggris. Komentar, pesan error, dan nama subtest ditulis dalam Bahasa Indonesia.

## 6. HTTP & JSON

- Semua route ada di `/api/v1`. Akses dipasang **per route** lewat `httpapi.Guards`: `g.login(h)...` (RequireAuth) dan `g.admin(h)...` (RequireAuth + RequireAdmin); route publik tanpa guard. Jangan memasang middleware akses lewat `Group("", mw)`: di Fiber v2 middleware grup berlaku untuk semua path berawalan sama, termasuk route publik.
- Setiap handler punya `Register(r fiber.Router, g Guards)`.
- Respons sukses dibungkus `sendData(c, status, v)` → `{"data": v}`. Status yang dipakai: 200, 201 (POST), dan 204 (`c.SendStatus`) untuk DELETE.
- Respons paginasi memakai `{"data": [...], "meta": {"page","per_page","total"}}` (hanya `GET /items`).
- Tag JSON memakai `snake_case`. Waktu dikirim sebagai string lewat `formatTime`. `password_hash` dan token hash tidak pernah ada di DTO respons.
- `:id` tidak valid → `paramID` mengembalikan 404. Body rusak → `parseBody` mengembalikan 400.
- `PUT` mengganti **seluruh** field, karena DTO request untuk POST dan PUT sama.

## 7. SQL & migrasi

- Kolom dan constraint mengikuti `docs/erd.md`: `NOT NULL`, `UNIQUE ... COLLATE NOCASE`, `CHECK`, dan `REFERENCES ... ON DELETE RESTRICT`.
- Query memakai placeholder `?`. **Dilarang** menyambung nilai dari input ke string SQL.
- Kolom SELECT didefinisikan sekali di konstanta `<res>Columns`, dengan urutan yang sama seperti `scan<Res>`.
- Migrasi yang sudah pernah dijalankan **tidak boleh diubah**. Perubahan skema dilakukan dengan file migrasi baru.

## 8. Test

| Lapisan | File | Isi minimum | Dependensi |
| ------- | ---- | ----------- | ---------- |
| domain | `<res>_test.go` | Setiap aturan `Clean()`: valid, trim, dan setiap field salah | — |
| usecase | `<res>_test.go` | Sukses, VALIDATION (tidak menyimpan), NOT_FOUND, dan setiap aturan bisnis (DUPLICATE, IN_USE, ...) | `fake<Res>Repo`, `fixedClock{testNow}` |
| sqlite | `<res>_repo_test.go` | CRUD bolak-balik, `ErrNoRecord`, terjemahan constraint UNIQUE/FK | `newTestDB(t)` |
| httpapi | `<res>_handler_test.go` | Status & bentuk JSON setiap endpoint, 400/404/409 | `fake<Res>UseCase`, `doRequest`, `errorOf` |
| e2e | `cmd/server/main_test.go` | Alur penting lintas lapisan | `newTestApp(t)` |

Helper bersama dibuat oleh `--init`: `testNow`/`fixedClock` (usecase), `newTestDB` (sqlite), dan `doRequest`/`errorOf` (httpapi). Gunakan helper itu, jangan membuat ulang.

Test memakai pustaka standar `testing` tanpa library assert, dan berjalan tanpa jaringan maupun file database di disk.
