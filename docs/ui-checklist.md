# UI Checklist — Bin Locator Sederhana (Android)

> Versi 0.1 · 16 Desember 2026 · Status: Draf · Acuan: [prd.md](prd.md), [tech.md §4](tech.md), [api-contract.md](api-contract.md)

Checklist ini dipakai saat membangun dan me-review setiap layar. Sebuah layar dianggap **selesai** bila semua butir di **Umum** dan di bagian layarnya tercentang, dan Compose UI test-nya lulus.

Kode error dan pesan di bawah merujuk ke [api-contract.md §2.4](api-contract.md).

---

## 0. Umum (berlaku untuk semua layar)

### Bahasa & teks
- [ ] Semua teks ada di `strings.xml` dalam Bahasa Indonesia; tidak ada string yang ditulis langsung di kode Compose.
- [ ] Pesan error dari server (`error.message`) ditampilkan apa adanya; aplikasi tidak menampilkan kode teknis (`VALIDATION_ERROR`, HTTP 500, stack trace).
- [ ] Format angka dan waktu memakai locale `id-ID`.

### Material Design 3
- [ ] Hanya memakai komponen `androidx.compose.material3`, tanpa campuran Material 2.
- [ ] Warna diambil dari `MaterialTheme.colorScheme`, tanpa kode warna hex di layar.
- [ ] Teks memakai `MaterialTheme.typography`, tanpa ukuran `sp` manual di layar.
- [ ] Dynamic color aktif di Android 12+, dengan skema bawaan sebagai fallback.
- [ ] Tampilan benar di **tema terang dan gelap** (dicek lewat `@Preview` keduanya).

### Satu tangan & ergonomi (F9)
- [ ] Aksi utama ada di **sepertiga bawah** layar (FAB, tombol bawah, `BottomAppBar`).
- [ ] Target sentuh ≥ 48 × 48 dp; tombol aksi utama setinggi ≥ 56 dp.
- [ ] Jarak antar elemen yang bisa disentuh ≥ 8 dp.
- [ ] Tata letak satu kolom, dan tidak ada scroll horizontal di lebar 360 dp.
- [ ] Keyboard tidak menutupi input aktif maupun tombol simpan (`imePadding()`).
- [ ] Layout edge-to-edge benar: konten tidak tertutup status bar atau navigation bar (`WindowInsets`).

### Keadaan layar
Setiap layar yang memuat data punya tiga keadaan berikut:

- [ ] **Memuat:** `CircularProgressIndicator`, atau skeleton untuk daftar. Tombol aksi dinonaktifkan agar tidak dikirim dua kali.
- [ ] **Kosong:** ikon, satu kalimat penjelasan, dan (bila relevan) tombol aksi.
- [ ] **Error:** pesan beserta tombol **"Coba lagi"**.

Pesan untuk kondisi jaringan:

- [ ] Tanpa koneksi atau timeout: "Tidak dapat terhubung ke server. Periksa koneksi Anda."
- [ ] Respons 500: tampilkan `message` dari server.

### Sesi & navigasi
- [ ] Respons 401 dari layar mana pun langsung kembali ke Login dengan Snackbar "Sesi berakhir, silakan login lagi". Back stack dibersihkan.
- [ ] Tombol Back sistem berperilaku wajar: dari Detail kembali ke Cari, dan dari Cari keluar aplikasi (tidak kembali ke Login).
- [ ] Menu dan layar admin tidak terlihat dan tidak bisa dibuka oleh picker, termasuk lewat deep link atau route langsung.

### Aksesibilitas
- [ ] Semua ikon yang bisa disentuh punya `contentDescription` berbahasa Indonesia. Ikon dekoratif memakai `null`.
- [ ] Kontras teks memenuhi WCAG AA (≥ 4.5:1). Warna bawaan M3 umumnya sudah lolos; dicek bila warna diubah.
- [ ] Layar tetap terbaca dengan **ukuran font sistem 200%**: tidak ada teks terpotong dan lokasi tetap terlihat.
- [ ] Urutan fokus TalkBack logis, dan kode lokasi dibacakan per bagian ("Zona A, Rak 03, Level 2").
- [ ] Informasi tidak hanya dibedakan lewat warna (misalnya rak tujuan di denah juga diberi label atau ikon).

### Umpan balik aksi
- [ ] Simpan atau hapus yang berhasil memunculkan `Snackbar` singkat ("Barang disimpan", "Rak dihapus").
- [ ] Aksi hapus selalu didahului `AlertDialog` konfirmasi yang menyebut nama datanya. Tombol hapus memakai warna `error`.
- [ ] Error validasi dari server (400 dengan `fields`) ditampilkan di bawah input terkait (`isError = true`, `supportingText`).
- [ ] Error 409 (`DUPLICATE`, `IN_USE`, `GRID_CONFLICT`, `LAST_ADMIN`, `SELF_CHANGE`) ditampilkan lewat `Snackbar` atau `AlertDialog` berisi `message` dari server. Bila ada `fields`, input terkait ikut ditandai.

---

## 1. Login (F1)

- [ ] Input **Username** dan **Password**. Password memakai `PasswordVisualTransformation` dan tombol tampilkan/sembunyikan.
- [ ] Keyboard: username memakai `ImeAction.Next`, password memakai `ImeAction.Done` yang langsung mengirim form.
- [ ] Tombol **Masuk** lebar penuh, tinggi ≥ 56 dp, di bagian bawah area form.
- [ ] Tombol Masuk nonaktif selama username atau password kosong, dan selama request berjalan (dengan indikator di tombol).
- [ ] `401 INVALID_CREDENTIALS`: "Username atau password salah". Password dikosongkan, username tetap.
- [ ] `403 ACCOUNT_INACTIVE`: "Akun Anda dinonaktifkan. Hubungi admin."
- [ ] `429 RATE_LIMITED`: pesan dari server.
- [ ] Setelah login berhasil, aplikasi membuka layar Cari, dan Login tidak tersisa di back stack.
- [ ] Bila token tersimpan masih valid, layar Login dilewati saat aplikasi dibuka.

## 2. Cari barang (F2, F9) — layar awal

- [ ] `SearchBar` / `OutlinedTextField` dengan placeholder "Cari nama atau SKU" diletakkan di **bagian bawah** layar, di atas tombol Scan.
- [ ] Tombol **Scan** (`ExtendedFloatingActionButton` dengan ikon kamera dan label "Scan") ada di kanan bawah, dalam jangkauan ibu jari.
- [ ] Hasil diperbarui saat mengetik (debounce 250 ms), tanpa perlu menekan tombol cari.
- [ ] Hasil pencarian tampil ≤ 1 detik setelah pengguna berhenti mengetik (diukur di HP uji dengan data seed).
- [ ] Indikator memuat yang kecil dan tidak mengganggu (misalnya `LinearProgressIndicator` tipis), sehingga daftar lama tidak berkedip hilang.
- [ ] Item hasil (`ListItem`) menampilkan **nama** sebagai baris utama, **SKU** di bawahnya, dan **kode lokasi** di sisi kanan (`titleMedium`, tebal).
- [ ] Mengetuk item membuka layar Detail.
- [ ] Tombol hapus teks (ikon ✕) muncul bila kolom berisi teks.
- [ ] Kosong sebelum mengetik: petunjuk "Ketik nama/SKU atau tekan Scan".
- [ ] Tidak ada hasil: "Barang tidak ditemukan. Periksa ejaan atau coba scan barcode."
- [ ] Daftar hasil dimulai dari dekat kolom pencarian (bawah), atau setidaknya hasil teratas langsung terlihat tanpa scroll.
- [ ] Admin: ada `NavigationBar` di bawah (Cari, Barang, Lokasi, Pengguna), dan kolom pencarian berada di atasnya. Picker tidak melihat `NavigationBar`.
- [ ] Menu akun (ikon di `TopAppBar`) berisi nama pengguna, peran, dan **Keluar** (dengan konfirmasi).

## 3. Scan barcode (F3)

- [ ] Izin kamera diminta saat pertama kali membuka Scan, disertai penjelasan singkat ("Kamera dipakai untuk memindai barcode barang").
- [ ] Bila izin ditolak permanen, aplikasi menampilkan penjelasan dan tombol **"Buka Pengaturan"**.
- [ ] Preview kamera memenuhi layar, dengan bingkai panduan di tengah dan teks "Arahkan kamera ke barcode".
- [ ] Tombol **senter** (toggle) dan **Tutup** ada di bagian bawah.
- [ ] Begitu barcode terbaca: analisis berhenti, HP bergetar singkat, dan indikator memuat muncul. Barcode yang sama tidak diproses dua kali.
- [ ] Bila barcode ditemukan, aplikasi langsung membuka Detail. Layar Scan diganti oleh Detail, sehingga Back dari Detail kembali ke Cari.
- [ ] Bila `404 NOT_FOUND`, aplikasi menampilkan pesan "Barang dengan barcode … tidak ditemukan" beserta tombol **"Scan lagi"** dan **"Cari manual"**.
- [ ] Kamera dilepas saat layar ditinggalkan atau aplikasi masuk background (`LifecycleOwner`).

## 4. Detail barang + denah (F4, F5)

- [ ] `TopAppBar` dengan tombol kembali dan nama barang (dipotong dengan elipsis bila panjang).
- [ ] Kode lokasi **`A-03-2`** memakai `displayLarge`, tebal, warna `primary`, dan selalu terlihat tanpa scroll.
- [ ] Di bawah kode ada tiga label besar: **Zona A** (dengan nama zona), **Rak 03**, dan **Level 2**.
- [ ] Nama barang, SKU, dan barcode ditampilkan dengan gaya `bodyLarge` / `bodyMedium`.
- [ ] Denah:
  - [ ] Seluruh denah muat di lebar layar.
  - [ ] Semua zona digambar dengan label kodenya.
  - [ ] **Zona tujuan** diberi warna `primaryContainer`.
  - [ ] **Rak tujuan** diberi warna `primary`, berkedip pelan, dan diberi label kodenya.
  - [ ] Rak lain memakai warna `outline`.
  - [ ] Denah bisa di-zoom (pinch) dan digeser, dengan tombol "Reset tampilan".
  - [ ] Ada keterangan teks di bawah denah: "Level ditampilkan di atas, tidak di denah" atau ringkasan "Menuju Zona A → Rak 03 → Level 2".
- [ ] Bila data denah gagal dimuat, kode lokasi tetap tampil dan area denah menampilkan pesan beserta tombol "Coba lagi".
- [ ] Layar tetap nyaman dibaca dalam orientasi portrait sambil berjalan: tidak ada teks penting di bawah `bodyMedium`.

---

## 5. Admin › Barang (F6)

### Daftar
- [ ] Daftar barang memuat lebih banyak data saat di-scroll (paginasi `per_page` 50).
- [ ] Setiap baris berisi nama, SKU, dan kode lokasi.
- [ ] Kolom pencarian di atas daftar memfilter berdasarkan SKU, nama, atau barcode (`GET /items?q=`).
- [ ] Ada filter zona dan rak (`FilterChip` / dropdown).
- [ ] Tombol FAB **"Tambah barang"** ada di kanan bawah.
- [ ] Mengetuk baris membuka form edit.
- [ ] Bila kosong: "Belum ada barang" beserta tombol "Tambah barang".

### Form tambah/ubah
- [ ] Field berikut wajib diisi, ditandai dengan "*":
  - [ ] SKU
  - [ ] Nama
  - [ ] Barcode, dengan ikon kamera di ujung field untuk mengisi lewat scan
  - [ ] Zona (dropdown)
  - [ ] Rak (dropdown yang hanya berisi rak di zona terpilih)
  - [ ] Level (keyboard angka, 1–99)
- [ ] Pratinjau kode lokasi (`A-03-2`) diperbarui langsung saat zona, rak, atau level berubah.
- [ ] Validasi di aplikasi (kosong, panjang, level 1–99) tampil saat field kehilangan fokus atau saat simpan.
- [ ] `409 DUPLICATE` dari server ditampilkan di field SKU atau barcode.
- [ ] Tombol **Simpan** ada di bawah (lebar penuh) atau di `TopAppBar`, dan nonaktif selama request berjalan.
- [ ] Mode ubah punya tombol **Hapus** (warna `error`) dengan konfirmasi "Hapus barang \"Mi Instan Goreng 85g\"? Tindakan ini tidak bisa dibatalkan."
- [ ] Meninggalkan form dengan perubahan yang belum disimpan memunculkan dialog "Buang perubahan?".

## 6. Admin › Zona & Rak (F7)

### Daftar zona
- [ ] Daftar zona menampilkan kode, nama, dan jumlah rak.
- [ ] Ada FAB **"Tambah zona"**.
- [ ] Ada **pratinjau denah** keseluruhan (komponen `WarehouseMap` yang sama, tanpa sorotan).
- [ ] Mengetuk zona membuka detail zona yang berisi form zona dan daftar raknya.

### Form zona
- [ ] Field: Kode (huruf besar otomatis), Nama, Posisi X, Posisi Y, Lebar, Tinggi (semua keyboard angka).
- [ ] Pratinjau denah langsung menyorot area zona yang sedang diedit, dan area yang bertumpuk dengan zona lain ditandai warna `error`.
- [ ] `409 GRID_CONFLICT` ditampilkan dengan pesan dari server.
- [ ] Menghapus zona yang masih punya rak: dialog `409 IN_USE` dengan pesan dari server.

### Daftar & form rak
- [ ] Rak ditampilkan di dalam detail zona, dengan kode rak dan jumlah barang.
- [ ] Ada tombol **"Tambah rak"**.
- [ ] Form rak berisi Zona (dropdown), Kode (huruf besar otomatis), Posisi X, dan Posisi Y.
- [ ] Posisi rak bisa dipilih dengan **mengetuk sel di pratinjau denah**. Hanya sel di dalam zona terpilih yang bisa dipilih, dan sel yang sudah terisi ditandai.
- [ ] `409 DUPLICATE` ("Kode rak 03 sudah ada di zona A") ditampilkan di field Kode.
- [ ] `409 GRID_CONFLICT` ditampilkan dengan pesan dari server.
- [ ] Menghapus rak yang masih dipakai: dialog `409 IN_USE` ("Rak masih dipakai oleh 7 barang…").
- [ ] Setelah zona atau rak disimpan maupun dihapus, denah di layar Detail ikut ter-update (cache denah dibuang).

## 7. Admin › Pengguna (F8)

### Daftar
- [ ] Setiap baris berisi nama, username, chip peran (**Admin** / **Picker**), dan status (**Aktif** / **Nonaktif**, dengan teks yang tampil redup bila nonaktif).
- [ ] Ada filter status: Semua, Aktif, Nonaktif.
- [ ] Ada FAB **"Tambah pengguna"**.

### Form tambah
- [ ] Field: Username, Nama, Password (dengan tampilkan/sembunyikan), dan Peran (`SegmentedButton`: Picker / Admin).
- [ ] `409 DUPLICATE` ("Username sudah dipakai") ditampilkan di field Username.

### Form ubah
- [ ] Username tampil tetapi **tidak bisa diubah**.
- [ ] Nama dan Peran bisa diubah.
- [ ] Ada switch **Aktif**.
- [ ] Bagian "Ganti password" opsional. Bila dikosongkan, password tidak berubah.
- [ ] Menonaktifkan akun didahului konfirmasi: "Nonaktifkan akun Siti? Pengguna akan langsung keluar dari aplikasi."
- [ ] Untuk akun sendiri, switch Aktif dan pilihan Peran dinonaktifkan dengan keterangan "Anda tidak bisa mengubah peran atau menonaktifkan akun sendiri".
- [ ] `409 LAST_ADMIN` ditampilkan dengan pesan dari server.
- [ ] Tidak ada tombol hapus pengguna.

---

## 8. Test UI minimum

| Layar | Compose UI test |
| ----- | --------------- |
| Login | Tombol Masuk nonaktif saat field kosong; pesan `INVALID_CREDENTIALS` tampil |
| Cari | Hasil tampil setelah mengetik; keadaan "Barang tidak ditemukan"; picker tidak melihat `NavigationBar` |
| Detail | Kode lokasi besar tampil; denah gagal dimuat tetapi kode lokasi tetap tampil |
| Scan | Keadaan izin kamera ditolak |
| Admin › Barang | Error field `DUPLICATE` tampil di field SKU |
| Admin › Pengguna | Switch Aktif nonaktif untuk akun sendiri |

ViewModel layar-layar ini juga diuji dengan use case asli dan fake repository (lihat [tech.md §5](tech.md)).
