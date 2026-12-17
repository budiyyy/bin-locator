---
name: android-mvvm-screen
description: Membuat atau mengubah layar Android (Jetpack Compose + Material 3 + MVVM + Hilt) di folder mobile/ proyek Bin Locator — termasuk Route/Screen/ViewModel/Contract/Destination, use case & repository pendukungnya, dan test-nya. Gunakan setiap kali menambah layar baru, mengubah alur data layar, atau menambah komponen UI di mobile/.
---

# Android MVVM Screen

Skill ini dipakai untuk membangun satu layar di `mobile/` yang patuh pada clean architecture proyek.

**Baca `reference/conventions.md` dulu.** File itu memuat struktur folder, aturan alur data, penamaan, dan UI standar. Jangan menyimpang dari file itu. Bila konvensi perlu diubah, ubah `docs/tech.md` terlebih dahulu, lalu file referensi tersebut.

## Langkah

1. **Pahami kebutuhan layar.** Baca bagian yang relevan di:
   - `docs/ui-checklist.md` (bagian layar terkait + §0 Umum)
   - `docs/api-contract.md` (endpoint, bentuk data, kode error dan pesannya)
   - `docs/prd.md` (fitur F1–F9 terkait)
2. **Generate kerangka.** Gunakan skrip berikut; jangan menulis file dari nol.
   ```
   # sekali, bila file dasar (DomainResult, ErrorMapper, UiText, StateComponents, ...) belum ada
   python .claude/skills/android-mvvm-screen/scripts/scaffold.py --init

   # per layar (domain + data + feature + test)
   python .claude/skills/android-mvvm-screen/scripts/scaffold.py \
       --screen <Pascal> --feature <paket/fitur> --entity <Pascal> --usecase <KerjaObjek> [--plural <Pascal>] [--dry-run]
   ```
   Contoh: `--screen ItemList --feature admin/items --entity Item --usecase GetItems`.

   Skrip tidak pernah menimpa file. Bila model atau repository sudah ada (SKIPPED), tambahkan method baru secara manual ke file itu dan ke `Fake<Objek>Repository`.
3. **Lapisan domain (`:domain`).** Lengkapi `TODO(skill)` di model, repository, dan use case. Bila use case punya logika (bukan sekadar meneruskan), tulis test-nya di `domain/src/test`.
4. **Lapisan data (`:data`).**
   - Tambahkan method di `BinLocatorApi` (di bawah `scaffold:api`).
   - Lengkapi DTO, mapper, dan `RepositoryImpl`. Setiap panggilan dibungkus `safeApiCall`.
   - Bila mapping atau error punya logika khusus, tulis test dengan `MockWebServer`.
5. **Fitur (`:app/feature/<fitur>/`).** Sesuaikan Contract, ViewModel, Route, Screen, dan Destination dengan bagian layar di `docs/ui-checklist.md`. Ikuti instruksi `NEXT` skrip:
   - daftarkan `@Binds` di `di/RepositoryModule.kt`;
   - daftarkan destination di `ui/navigation/AppNavHost.kt` (untuk layar admin, di dalam guard peran admin).
6. **String.** Tambahkan semua teks ke `app/src/main/res/values/strings.xml` dalam Bahasa Indonesia, dengan pola nama `<fitur>_<elemen>`. Skrip mencetak key yang dibutuhkan.
7. **Test (wajib).** Template sudah berisi kasus dasar; tambahkan kasus untuk setiap state, action, dan effect baru:
   - `<Nama>ViewModelTest` untuk sukses, setiap error yang relevan, setiap action, dan setiap effect;
   - `<Nama>ScreenTest` untuk keadaan memuat/kosong/error/konten dan klik.
8. **Verifikasi.** Jalankan perintah berikut lalu perbaiki sampai lulus:
   ```
   cd mobile && ./gradlew test
   cd mobile && ./gradlew lint
   ```
   Kemudian centang checklist layar terkait di `docs/ui-checklist.md` satu per satu, dan laporkan butir yang belum terpenuhi.

## Larangan cepat

- ViewModel tidak boleh mengimpor dari `:data`, `android.content.Context`, Retrofit, atau DTO.
- `<Nama>Screen` tidak boleh menerima ViewModel, `NavController`, atau `Flow`.
- Tidak boleh ada string yang ditulis langsung di kode untuk pengguna, warna hex, `fontSize` manual, maupun komponen Material 2.
- Event sekali jalan (navigasi, snackbar) tidak boleh disimpan di `UiState`.
- Respons 401 tidak ditangani per layar, karena sudah ditangani secara global.
