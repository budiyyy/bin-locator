# Bin Locator Sederhana — Backend Go + Android

## Struktur

- backend/ Go + Fiber v2 + SQLite via `modernc.org/sqlite` (port 3000, base `/api/v1`)
- mobile/ Android: Kotlin + Jetpack Compose + Material Design 3, scan ML Kit + CameraX
- docs/ prd, erd, api-contract, tech, ui-checklist, acceptance-criteria ← ACUAN

## Perintah

- cd backend && go run ./cmd/server → jalankan backend (database SQLite dibuat, dimigrasi & di-seed otomatis)
- cd backend && go test ./... → test backend
- cd backend && golangci-lint run → lint + cek aturan dependensi (depguard)
- Reset database: hapus backend/data/bin-locator.db lalu jalankan backend lagi
- cd mobile && ./gradlew installDebug → build & pasang aplikasi debug
- cd mobile && ./gradlew test → test unit semua modul (:domain, :data, :app)
- cd mobile && ./gradlew connectedDebugAndroidTest → test UI (butuh emulator/HP)
- npm install (sekali, di root) lalu npm run dev → backend + Android bersamaan (concurrently)
- npm run dev:docker → backend di Docker + Android; docker compose up --build → backend saja di Docker

Docker opsional dan hanya untuk backend (tech.md §6.1). Butuh Go >= 1.24, JDK 17, Android SDK, dan Node.js >= 20.12 (hanya untuk skrip dev).
Emulator mengakses backend lewat http://10.5.58.28:3000/api/v1/.

## Konfigurasi (backend/.env, opsional — semua punya default)

- PORT=3000
- DB_FILE=./data/bin-locator.db (relatif terhadap folder backend/)
- SESSION_TTL_HOURS=168
- SEED_ADMIN_PASSWORD=admin123

Base URL aplikasi untuk HP fisik: `api.baseUrl` di mobile/local.properties.

## Skill & generator

- Backend: skill `go-fiber-resource` → `python .claude/skills/go-fiber-resource/scripts/scaffold.py --entity Zone --label Zona`
- Android: skill `android-mvvm-screen` → `python .claude/skills/android-mvvm-screen/scripts/scaffold.py --screen ItemList --feature admin/items --entity Item --usecase GetItems`
- Keduanya punya `--init` (file dasar, sekali), `--dry-run`, dan tidak pernah menimpa file.
- Review UI/UX Android: skill `android-ui-review` → `python .claude/skills/android-ui-review/scripts/ui_lint.py [folder]` (scan statis) dan `scripts/screen_audit.py --out <folder>` (audit layar di emulator)

## Aturan umum

- Ikuti @docs/erd.md, @docs/api-contract.md, @docs/tech.md & @docs/ui-checklist.md
- Ubah dokumen dulu, baru kode
- Clean architecture (tech.md §2): domain → use case → adapter; dependensi hanya ke dalam.
  Backend: domain/usecase tidak boleh impor Fiber/SQL. Mobile: :domain tanpa Android, ViewModel hanya ke use case.
- Tidak ada harga/transaksi/stok (di luar cakupan PRD)
- Teks UI & error: Bahasa Indonesia
- Jangan baca/commit .env
- Fungsi/komponen baru wajib ada test
