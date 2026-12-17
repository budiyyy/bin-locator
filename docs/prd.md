# PRD — Bin Locator Sederhana

> Versi 0.2 · 16 Desember 2026 · Status: Draf
>
> Perubahan 0.2: klien berupa aplikasi Android native (bukan web app), backend Go Fiber, akun hanya bisa dinonaktifkan, barcode wajib, level lokasi dicatat. Detail teknis di [tech.md](tech.md), model data di [erd.md](erd.md).

## 1. Latar belakang

Picker baru sering lama mencari barang di gudang karena belum hafal letak rak. Akibatnya waktu picking jadi lama dan picker sering harus bertanya ke rekan yang lebih senior.

## 2. Tujuan

- Picker bisa menemukan lokasi picking barang (zona → rak → level) dengan mengetik nama atau SKU, atau dengan memindai barcode.
- Picker dibantu denah sederhana yang menunjukkan arah ke zona dan rak tujuan.
- Data barang dan lokasi dikelola oleh admin, sehingga informasi yang dilihat picker selalu benar.
- Aplikasi nyaman dipakai di HP dengan satu tangan.

**Indikator keberhasilan**

- Hasil pencarian tampil dalam ≤ 1 detik setelah pengguna selesai mengetik atau memindai.
- Waktu yang dibutuhkan picker baru untuk menemukan barang turun dibandingkan sebelum aplikasi dipakai (diukur saat uji coba).

## 3. Pengguna & peran

| Peran      | Hak akses                                                       |
| ---------- | --------------------------------------------------------------- |
| **Picker** | Login, mencari barang, melihat lokasi dan denah. Hanya bisa membaca. |
| **Admin**  | Semua hak picker, ditambah membuat, mengubah, dan menghapus data barang serta lokasi, juga membuat, mengubah, dan menonaktifkan akun pengguna. |

## 4. User story

**Picker**

1. Sebagai picker, saya ingin login dengan akun saya agar hanya orang berwenang yang bisa memakai aplikasi.
2. Sebagai picker, saya ingin mengetik nama atau SKU barang dan langsung melihat hasilnya, meskipun ejaan saya tidak persis (pencarian fuzzy), agar cepat menemukan barang.
3. Sebagai picker, saya ingin memindai barcode barang dengan kamera HP agar tidak perlu mengetik.
4. Sebagai picker, saya ingin melihat lokasi picking barang (zona, rak, level) dengan jelas dan dalam huruf besar agar mudah dibaca sambil berjalan.
5. Sebagai picker, saya ingin melihat denah gudang yang menyorot zona dan rak tujuan agar tahu ke mana harus berjalan.
6. Sebagai picker, saya ingin melihat pesan yang jelas jika barang tidak ditemukan agar tidak bingung.

**Admin**

7. Sebagai admin, saya ingin menambah, mengubah, dan menghapus data barang (SKU, nama, barcode) agar data selalu akurat.
8. Sebagai admin, saya ingin menetapkan dan memindahkan lokasi picking sebuah barang agar picker diarahkan ke tempat yang benar.
9. Sebagai admin, saya ingin mengelola data zona dan rak beserta posisinya di denah agar denah sesuai dengan kondisi gudang.
10. Sebagai admin, saya ingin membuat akun pengguna, menentukan perannya (picker/admin), dan menonaktifkannya bila tidak dipakai lagi.

## 5. Alur utama (picker)

1. Picker membuka aplikasi Android di HP lalu login.
2. Picker masuk ke halaman pencarian. Kolom pencarian dan tombol **Scan** berada dalam jangkauan ibu jari.
3. Picker mengetik nama/SKU (hasil muncul saat mengetik) **atau** menekan **Scan** dan memindai barcode.
4. Jika ada beberapa barang yang cocok, picker memilih salah satu dari daftar. Hasil scan barcode yang cocok persis langsung membuka detail barang.
5. Halaman detail menampilkan nama barang, SKU, lokasi picking **Zona – Rak – Level**, dan denah dengan zona serta rak tujuan disorot.
6. Picker berjalan ke lokasi dan mengambil barang.

## 6. Fitur MVP

| #  | Fitur | Keterangan |
| -- | ----- | ---------- |
| F1 | Login & peran | Login dengan username dan password. Ada dua peran, picker dan admin. Halaman admin tertutup untuk picker. |
| F2 | Pencarian teks fuzzy | Mencari berdasarkan nama atau SKU, tidak peka huruf besar/kecil, toleran terhadap salah ketik dan kata yang tidak lengkap. Hasil diperbarui saat mengetik. |
| F3 | Scan barcode | Memindai barcode dengan kamera HP. Hasil yang cocok persis langsung membuka detail barang. |
| F4 | Detail lokasi | Menampilkan nama, SKU, dan **satu lokasi picking** (zona–rak–level) dalam teks besar. |
| F5 | Denah petunjuk | Denah gudang sederhana (grid zona dan rak) yang menyorot zona dan rak tujuan. |
| F6 | Kelola barang (admin) | CRUD barang: SKU (unik), nama, barcode (wajib, unik), dan lokasi picking (wajib). |
| F7 | Kelola lokasi & denah (admin) | CRUD zona (beserta area di grid denah) dan rak (beserta posisinya di grid denah). Zona/rak yang masih dipakai tidak bisa dihapus. |
| F8 | Kelola pengguna (admin) | Membuat, mengubah, dan menonaktifkan akun, serta menentukan peran. Akun tidak pernah dihapus. |
| F9 | Aplikasi Android satu tangan | Aplikasi native Android (Material Design 3): tata letak satu kolom, tombol besar, dan aksi utama di bagian bawah layar. Halaman admin ada di aplikasi yang sama dan hanya tampil untuk admin. |

**Aturan data**

- Satu barang hanya punya **satu lokasi picking** dan lokasi itu wajib diisi. Lokasi cadangan/overstock tidak dicatat. Satu lokasi boleh dipakai beberapa barang.
- Format lokasi: **Zona – Rak – Level**, contoh `A-03-2`. Kode rak unik per zona. Denah menunjukkan arah sampai ke zona dan rak; level ditampilkan sebagai teks.
- Setiap barang wajib punya satu barcode yang unik.
- Semua teks UI dan pesan error memakai Bahasa Indonesia.

## 7. Di luar cakupan (MVP)

- Manajemen stok (barang masuk/keluar, jumlah stok, stock opname).
- Integrasi dengan WMS/ERP atau sistem lain.
- Mode offline.
- Riwayat pencarian dan barang favorit.
- Lokasi cadangan/overstock dan banyak lokasi per barang.
- Navigasi rute langkah demi langkah atau peta indoor real-time.
- Impor/ekspor massal (Excel/CSV).
- Pencetakan label barcode.
- Aplikasi iOS dan web app. MVP hanya berupa aplikasi Android.
- Harga barang dan transaksi dalam bentuk apa pun.

## 8. Batasan & asumsi

- Klien: aplikasi Android native (Kotlin, Jetpack Compose, Material Design 3). Backend: Go + Fiber + SQLite (Docker opsional). Lihat [tech.md](tech.md).
- Scan barcode memakai kamera HP lewat ML Kit, tanpa membutuhkan HTTPS. Di produksi, HP dan server tetap terhubung lewat HTTPS.
- Target respons pencarian ≤ 1 detik.
- **Asumsi:** jumlah data skala satu gudang (ratusan hingga beberapa ribu SKU). Perlu dikonfirmasi.

## 9. Pertanyaan terbuka

1. Berapa perkiraan jumlah SKU, zona, dan rak?
2. Jenis barcode apa yang dipakai (EAN-13, Code 128, QR)? ML Kit mendukung semuanya, tetapi membatasi format mempercepat scan.

**Terjawab**

- ~~Apakah level perlu dicatat?~~ Ya. Level dicatat sebagai angka pada barang dan ditampilkan sebagai teks; denah hanya menyorot zona dan rak.
