---
name: go-fiber-resource
description: Membuat atau mengubah endpoint/resource backend Go (Fiber v2 + SQLite modernc + clean architecture) di folder backend/ proyek Bin Locator — entitas domain, use case + port, repository SQLite + migrasi, handler HTTP + DTO, wiring di cmd/server, dan test tiap lapisan. Gunakan setiap kali menambah tabel/endpoint, mengubah aturan bisnis backend, atau menyiapkan backend dari nol.
---

# Go Fiber Resource

Skill ini dipakai untuk membangun satu resource backend di `backend/` yang patuh pada clean architecture proyek.

**Baca `reference/conventions.md` dulu.** File itu memuat struktur folder, aturan dependensi, alur data, error, penamaan, HTTP/SQL, dan test. Bila konvensi perlu diubah, ubah `docs/tech.md` terlebih dahulu, lalu file referensi dan template-nya.

## Langkah

1. **Pahami kebutuhan.** Baca bagian yang relevan di:
   - `docs/erd.md` (tabel, kolom, constraint, aturan hapus)
   - `docs/api-contract.md` (endpoint, body, respons, kode error, pesan)
   - `docs/tech.md` §3.3 (di lapisan mana aturan bisnis diletakkan)

   Bila dokumen belum memuat yang dibutuhkan, **ubah dokumennya dulu** dan konfirmasi ke pengguna.
2. **Backend belum ada?** Jalankan sekali:
   ```
   python .claude/skills/go-fiber-resource/scripts/scaffold.py --init --module <module/path>
   cd backend && go mod tidy && go test ./...
   ```
3. **Generate resource:**
   ```
   python .claude/skills/go-fiber-resource/scripts/scaffold.py --entity <Pascal> --label "<Nama Indonesia>" [--plural <Pascal>] [--dry-run]
   ```
   Contoh: `--entity Zone --label Zona`, atau `--entity Item --label Barang`.

   Skrip tidak pernah menimpa file. Bila resource sudah ada, ubah file-nya secara manual mengikuti pola template di `templates/resource/`.
4. **Isi semua `TODO(skill)`** sesuai ERD dan api-contract:
   - field entitas dan `Input.Clean()`;
   - kolom migrasi, `<res>Columns`, dan `scan<Res>`;
   - SQL insert/update;
   - DTO request/response;
   - aturan bisnis di service (unik, RESTRICT, transaksi);
   - port repository tambahan;
   - kasus test untuk setiap aturan.
5. **Endpoint non-CRUD** (mis. `GET /items/search`, `GET /items/by-barcode/{barcode}`, `GET /map`): tambahkan method di service, port repository, repo, dan handler (method + route di `Register`). Setiap method baru wajib disertai test di lapisannya.
6. **Wiring.** Ikuti output `NEXT` skrip di `cmd/server/main.go` (`newApp`, di bawah `scaffold:wire`). Pilih grup yang tepat:
   - `admin` untuk endpoint admin;
   - grup login untuk endpoint picker;
   - `api` untuk endpoint publik.
7. **Verifikasi:**
   ```
   cd backend && gofmt -l . && go vet ./... && go test ./...
   cd backend && golangci-lint run        # bila terpasang: cek aturan dependensi
   ```
   Pastikan semua lulus. Pastikan juga tidak ada `TODO(skill)` tersisa untuk resource ini (`grep -rn "TODO(skill)" backend`).

## Larangan cepat

- `domain` dan `usecase` tidak boleh mengimpor Fiber, `database/sql`, driver SQLite, maupun `adapter/*`.
- Handler tidak boleh memanggil repository dan tidak boleh berisi aturan bisnis.
- Repository tidak boleh membuat pesan bisnis; bila baris tidak ada, kembalikan `domain.ErrNoRecord`.
- Dilarang menyambung input ke string SQL; selalu pakai placeholder `?`.
- Migrasi lama tidak boleh diedit.
- Dilarang memakai `time.Now()` di use case; pakai `Clock`.
- Pesan error harus Bahasa Indonesia, tanpa detail internal.
