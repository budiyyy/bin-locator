---
name: android-ui-review
description: Mereview dan memoles UI/UX layar Android (Jetpack Compose + Material 3) di folder mobile/ proyek Bin Locator supaya tampilannya menarik, konsisten, dan mudah dipakai picker dengan satu tangan — memakai scanner statis, audit di emulator (target sentuh, label, font 200%, tema gelap), docs/ui-checklist.md, dan laporan berprioritas. Gunakan setiap kali pengguna meminta review/audit/cek tampilan, UI, UX, desain, "kelihatan polos/jelek/berantakan", "susah dipakai", aksesibilitas, atau ingin layar dibuat lebih menarik/rapi/modern — juga sebelum menandai layar selesai, walau kata "review" tidak disebut.
---

# Android UI/UX Review

Skill ini menilai layar Compose di `mobile/` dari dua sisi: **mudah dipakai** (picker berjalan di gudang, satu tangan, sekali lirik) dan **menarik** (hierarki jelas, rapi, konsisten dengan Material 3). Hasilnya laporan berprioritas; kode hanya diubah bila pengguna memintanya.

Acuan, urut dari yang paling mengikat:
1. `docs/ui-checklist.md` — §0 Umum + bagian layar terkait (definisi "selesai").
2. `docs/tech.md` §4.4 — pedoman UI satu tangan.
3. `.claude/skills/android-mvvm-screen/reference/conventions.md` §4 — token, komponen bersama, preview.
4. `references/heuristics.md` — prinsip UX & estetika di skill ini. **Baca sebelum menulis temuan**; isinya menjelaskan *mengapa* sebuah temuan penting bagi picker, dan itulah yang membuat usulan perbaikan tepat.

Bila heuristik bertentangan dengan dokumen di `docs/`, dokumen yang menang. Usulan yang menyimpang dari dokumen dicatat sebagai "usulan perubahan dokumen", bukan temuan.

## Langkah

### 1. Tentukan cakupan
- Satu layar → paket `mobile/app/src/main/kotlin/id/binlocator/feature/<fitur>/` (Screen + Contract) dan komponen di `ui/component/` yang dipakainya.
- "Semua layar" → semua paket `feature/`, laporkan per layar lalu ringkasan lintas layar.
- Catat bagian `docs/ui-checklist.md` yang berlaku (mis. Detail = §4).

### 2. Scan statis (cepat, objektif)
```
python .claude/skills/android-ui-review/scripts/ui_lint.py mobile/app/src/main/kotlin/id/binlocator/feature/<fitur>
```
Tanpa argumen, seluruh `mobile/app/src/main/kotlin` dipindai. Opsi `--json` untuk keluaran mesin. Exit code 1 bila ada temuan `error`.

Scanner menangkap pelanggaran aturan yang pasti (string hardcode, warna hex, `sp` manual, Material 2, ikon tanpa `contentDescription`, target sentuh < 48 dp, preview hilang, `items` tanpa `key`, jarak dp mentah). Hasilnya **bahan**, bukan laporan: periksa setiap temuan di kode (bisa positif palsu, mis. string di data preview), lalu masukkan yang valid ke laporan dengan penjelasan dampaknya.

### 3. Baca kode layar dengan kacamata pengguna
Scanner tidak bisa menilai desain. Baca `<Nama>Screen.kt` dan `<Nama>Contract.kt`, lalu jawab pertanyaan di `references/heuristics.md` §Cara menilai, terutama:
- Apa **satu hal** yang dicari pengguna di layar ini, dan apakah itu yang paling menonjol?
- Apakah aksi utama berada di sepertiga bawah dan cukup besar untuk ibu jari?
- Apakah keadaan memuat / kosong / error / sukses masing-masing jelas dan punya jalan keluar?
- Apakah warna, tipografi, bentuk, dan jarak memakai peran M3 secara konsisten dengan layar lain?

### 4. Audit visual di emulator (bila emulator/HP terhubung)
Kode yang benar belum tentu tampil benar. Bila `adb devices` menunjukkan perangkat dan aplikasi terpasang, buka layar yang direview lalu jalankan:
```
python .claude/skills/android-ui-review/scripts/screen_audit.py --out <folder-scratchpad>
```
Skrip ini menyimpan screenshot dan melaporkan elemen yang bisa disentuh tapi < 48 dp, serta tombol tanpa label untuk TalkBack. **Lihat screenshot-nya** (Read file PNG): nilai hierarki, kepadatan, dan keterbacaan dengan mata, bukan hanya angka.

Uji ketahanan bila relevan (kembalikan pengaturan setelahnya):
- Font 200%: `adb shell settings put system font_scale 2.0` → audit → `adb shell settings put system font_scale 1.0`
- Tema gelap: `adb shell cmd uimode night yes` → audit → `adb shell cmd uimode night no`

Bila tidak ada perangkat, lewati langkah ini dan tulis di laporan bahwa audit visual belum dilakukan. Jangan menebak hasil visual.

### 5. Tulis laporan
Pakai template di bawah, dalam Bahasa Indonesia. Setiap temuan menyebut **lokasi** (`file:baris`), **dampak ke pengguna** (mengapa penting bagi picker/admin), dan **usulan konkret** (komponen/token/kode M3 yang dipakai). Prioritas:
- **Tinggi**: menghambat tugas atau melanggar ui-checklist (aksi utama sulit dijangkau, informasi utama tidak menonjol, tidak terbaca di font 200%, tanpa keadaan error, target < 48 dp pada aksi penting).
- **Sedang**: memperlambat atau membingungkan, atau inkonsisten dengan layar lain.
- **Rendah**: pemolesan visual yang membuat layar lebih menarik tanpa mengubah alur.

Tulis juga **yang sudah baik**: pengguna perlu tahu apa yang harus dipertahankan saat memperbaiki.

### 6. Perbaiki — hanya bila diminta
Bila pengguna meminta "perbaiki", "terapkan", atau "buat lebih menarik", ubah kode mengikuti `android-mvvm-screen`:
- Teks baru ke `strings.xml` (`<fitur>_<elemen>`), warna dari `MaterialTheme.colorScheme`, jarak dari `Spacing`, komponen bersama dari `ui/component/`.
- Jangan mengubah logika bisnis atau ViewModel kecuali perbaikan UX menuntutnya (mis. state baru untuk keadaan kosong); bila ya, tambahkan test ViewModel-nya.
- Sesuaikan/ tambah Compose UI test bila struktur atau test tag berubah, dan perbarui `@PreviewLightDark` + preview `fontScale = 2f`.
- Verifikasi: jalankan ulang `ui_lint.py`, lalu `cd mobile && ./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` (dan audit visual ulang bila emulator tersedia). Laporkan hasilnya apa adanya.

## Template laporan

```markdown
# Review UI/UX — <Nama layar> (<paket fitur>)

## Ringkasan
| Aspek | Nilai (1–5) | Catatan singkat |
| ----- | ----------- | --------------- |
| Kejelasan & hierarki | | |
| Ergonomi satu tangan | | |
| Konsistensi Material 3 | | |
| Aksesibilitas | | |
| Daya tarik visual | | |

**Prioritas utama:** 1) … 2) … 3) …

## Temuan
| # | Prioritas | Aspek | Lokasi | Masalah | Dampak ke pengguna | Usulan |
| - | --------- | ----- | ------ | ------- | ------------------ | ------ |

## ui-checklist.md
§0 Umum dan §<n> <layar>: ✅ terpenuhi · ⚠️ sebagian · ❌ belum · ➖ tidak bisa dicek dari kode (sebut caranya)

## Yang sudah baik
- …

## Audit visual
<screenshot yang dilihat, hasil screen_audit.py, font 200%, tema gelap — atau "belum dilakukan: tidak ada perangkat">

## Rencana perbaikan
<urutan langkah; bila perbaikan sudah diterapkan: file yang diubah + hasil verifikasi>
```

Untuk review "semua layar", tambahkan di atas laporan per layar sebuah tabel ringkasan: layar × jumlah temuan Tinggi/Sedang/Rendah, plus pola yang berulang lintas layar (perbaikan sekali di komponen bersama sering lebih hemat daripada per layar).
