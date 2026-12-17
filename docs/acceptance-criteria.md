# Acceptance Criteria — Bin Locator Sederhana

> Versi 0.1 · 16 Desember 2026 · Status: Draf · Sumber: [prd.md](prd.md) §6 · Acuan: [api-contract.md](api-contract.md), [erd.md](erd.md), [tech.md](tech.md), [ui-checklist.md](ui-checklist.md)

Dokumen ini menjabarkan setiap fitur MVP (F1–F9) menjadi kriteria penerimaan yang bisa diuji. Sebuah fitur dianggap **diterima** bila semua kriterianya lulus.

## Cara membaca

- Setiap kriteria punya ID `AC-<fitur>-<nomor>`, misalnya `AC-F2-03`. ID ini dipakai di nama test dan di review.
- Format skenario: **Diberikan** (kondisi awal) → **Ketika** (aksi) → **Maka** (hasil yang diharapkan).
- Kolom **Uji** menyebut lapisan tempat kriteria dibuktikan (lihat [tech.md §5](tech.md)):
  `BE` = test backend (domain/use case/adapter), `API` = test HTTP `app.Test()`, `VM` = test ViewModel, `UI` = Compose UI test, `M` = uji manual di HP.
- Pesan dan kode error mengikuti [api-contract.md §2.4](api-contract.md). Pesan yang ditulis di sini harus tampil **persis** seperti tertulis.
- Data contoh memakai data seed: admin `admin`, picker `picker`, barang "Mi Instan Goreng 85g" (SKU `MKN-0012`, barcode `8991234567890`, lokasi `A-03-2`).

---

## F1 — Login & peran

User story 1. Endpoint: `POST /auth/login`, `POST /auth/logout`, `GET /auth/me`.

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F1-01 | **Diberikan** akun picker aktif, **ketika** login dengan username dan password yang benar, **maka** aplikasi menerima token dan `expires_at` 7 hari ke depan, lalu membuka layar Cari. Login tidak tersisa di back stack. | API, VM, UI |
| AC-F1-02 | **Diberikan** username yang ditulis dengan huruf besar/kecil berbeda (`PICKER`), **ketika** login dengan password benar, **maka** login berhasil. | BE |
| AC-F1-03 | **Ketika** username tidak ada atau password salah, **maka** server membalas `401 INVALID_CREDENTIALS` dan aplikasi menampilkan "Username atau password salah". Field password dikosongkan, username tetap. Pesan yang sama dipakai untuk kedua kasus. | API, VM, UI |
| AC-F1-04 | **Diberikan** akun nonaktif, **ketika** login dengan password benar, **maka** server membalas `403 ACCOUNT_INACTIVE` dan aplikasi menampilkan "Akun Anda dinonaktifkan. Hubungi admin." | API, VM |
| AC-F1-05 | **Ketika** satu IP mencoba login lebih dari 10 kali dalam satu menit, **maka** percobaan berikutnya dibalas `429 RATE_LIMITED` dan aplikasi menampilkan pesan dari server. | API |
| AC-F1-06 | **Ketika** username atau password kosong, **maka** tombol **Masuk** nonaktif dan tidak ada request yang dikirim. Selama request berjalan, tombol juga nonaktif dan menampilkan indikator. | VM, UI |
| AC-F1-07 | **Diberikan** token tersimpan yang masih valid, **ketika** aplikasi dibuka, **maka** layar Login dilewati dan layar Cari langsung tampil. | VM, M |
| AC-F1-08 | **Diberikan** pengguna sudah login, **ketika** memilih **Keluar** di menu akun dan mengonfirmasi, **maka** sesi di server dihapus (`204`), token di HP dihapus, dan aplikasi kembali ke Login. Token lama tidak bisa dipakai lagi (`401`). | API, VM |
| AC-F1-09 | **Ketika** request apa pun (selain login) dibalas `401 UNAUTHENTICATED` — token salah, kedaluwarsa, sudah logout, atau akun dinonaktifkan — **maka** token dihapus, back stack dibersihkan, dan Login tampil dengan Snackbar "Sesi berakhir, silakan login lagi". | API, VM |
| AC-F1-10 | **Diberikan** pengguna berperan picker, **ketika** memanggil endpoint admin mana pun, **maka** server membalas `403 FORBIDDEN`. Di aplikasi, menu dan layar admin tidak terlihat dan tidak bisa dibuka lewat route langsung. | API, UI |
| AC-F1-11 | Password tidak pernah disimpan dalam bentuk asli (hanya hash bcrypt), dan `password_hash` tidak pernah muncul di respons API. Token hanya disimpan sebagai hash SHA-256 di database. Password dan token tidak pernah ditulis ke log. | BE, API |
| AC-F1-12 | **Ketika** backend dijalankan atau ada login baru, **maka** sesi yang sudah kedaluwarsa dihapus dari database. | BE |

## F2 — Pencarian teks fuzzy

User story 2 dan 6. Endpoint: `GET /items/search?q=&limit=`. Aturan skor: [tech.md §3.7](tech.md).

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F2-01 | **Ketika** picker mengetik di kolom pencarian, **maka** hasil diperbarui otomatis 250 ms setelah berhenti mengetik, tanpa menekan tombol cari. Ketikan beruntun hanya menghasilkan satu request untuk teks terakhir. | VM |
| AC-F2-02 | **Ketika** query cocok persis dengan SKU (`MKN-0012`), **maka** barang itu berada di urutan pertama dengan skor 100. | BE |
| AC-F2-03 | **Ketika** query tidak peka huruf besar/kecil (`mi instan`, `MI INSTAN`), **maka** hasilnya sama. | BE |
| AC-F2-04 | **Ketika** query berupa awalan atau potongan kata (`goreng`, `mkn-00`), **maka** barang yang nama atau SKU-nya mengandung teks tersebut ikut tampil. | BE |
| AC-F2-05 | **Ketika** query mengandung salah ketik kecil (`mi instn goreng`), **maka** "Mi Instan Goreng 85g" tetap tampil. Toleransi: jarak ≤ 1 untuk kata 4–6 huruf, ≤ 2 untuk kata ≥ 7 huruf. Kata ≤ 3 huruf tidak ditoleransi. | BE |
| AC-F2-06 | Hasil diurutkan dari skor tertinggi, lalu nama (A–Z) bila skornya sama. Barang dengan skor 0 tidak tampil. Jumlah hasil default 20, maksimal 50. | BE, API |
| AC-F2-07 | **Ketika** tidak ada barang yang cocok, **maka** server membalas `200` dengan `data: []` dan aplikasi menampilkan "Barang tidak ditemukan. Periksa ejaan atau coba scan barcode." | API, VM, UI |
| AC-F2-08 | **Diberikan** kolom pencarian kosong (atau hanya spasi), **maka** tidak ada request yang dikirim dan aplikasi menampilkan "Ketik nama/SKU atau tekan Scan". | VM, UI |
| AC-F2-09 | **Ketika** `q` kosong setelah di-trim, lebih dari 100 karakter, atau `limit` di luar 1–50, **maka** server membalas `400 VALIDATION_ERROR`. | API |
| AC-F2-10 | Setiap baris hasil menampilkan nama (baris utama), SKU (di bawahnya), dan kode lokasi `A-03-2` di sisi kanan. Mengetuk baris membuka Detail barang tersebut. | UI |
| AC-F2-11 | Selama memuat, daftar lama tetap tampil dengan indikator tipis (tidak berkedip kosong). Tombol ✕ muncul bila kolom berisi teks dan mengosongkannya bila diketuk. | VM, UI |
| AC-F2-12 | **Diberikan** data seed di HP uji, **ketika** picker berhenti mengetik, **maka** hasil tampil ≤ 1 detik. | M |

## F3 — Scan barcode

User story 3 dan 6. Endpoint: `GET /items/by-barcode/{barcode}`.

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F3-01 | **Diberikan** izin kamera belum pernah diminta, **ketika** picker menekan **Scan**, **maka** aplikasi meminta izin dengan penjelasan "Kamera dipakai untuk memindai barcode barang". | M |
| AC-F3-02 | **Diberikan** izin kamera ditolak permanen, **ketika** membuka Scan, **maka** aplikasi menampilkan penjelasan dan tombol **Buka Pengaturan**. | UI |
| AC-F3-03 | **Ketika** barcode yang terdaftar (`8991234567890`) dipindai, **maka** analisis kamera berhenti, HP bergetar singkat, indikator memuat tampil, lalu Detail barang terbuka. Layar Scan diganti Detail, sehingga Back dari Detail kembali ke Cari. | VM, M |
| AC-F3-04 | Pencocokan barcode **persis** dan peka huruf besar/kecil. Spasi di awal/akhir hasil scan di-trim sebelum dikirim. | BE, VM |
| AC-F3-05 | **Ketika** barcode tidak terdaftar, **maka** server membalas `404 NOT_FOUND` dan aplikasi menampilkan "Barang dengan barcode <barcode> tidak ditemukan" beserta tombol **Scan lagi** dan **Cari manual**. | API, VM |
| AC-F3-06 | Satu barcode yang sama tidak diproses dua kali selama satu proses scan (tidak ada request ganda). | VM |
| AC-F3-07 | Preview kamera memenuhi layar dengan bingkai panduan dan teks "Arahkan kamera ke barcode". Tombol senter (toggle) dan **Tutup** ada di bagian bawah. | M |
| AC-F3-08 | Kamera dilepas saat layar Scan ditinggalkan atau aplikasi masuk background. | M |
| AC-F3-09 | Format yang dikenali: semua format 1D dan QR (sampai pertanyaan terbuka PRD #2 terjawab). | M |

## F4 — Detail lokasi

User story 4. Endpoint: `GET /items/{id}`.

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F4-01 | **Ketika** Detail dibuka, **maka** kode lokasi `A-03-2` tampil dengan gaya `displayLarge`, tebal, warna `primary`, dan terlihat tanpa scroll. | UI |
| AC-F4-02 | Kode lokasi dibentuk dari kode zona – kode rak – level. Nol di depan kode rak tetap ada (`03`, bukan `3`). | BE |
| AC-F4-03 | Di bawah kode tampil tiga label: **Zona A** (beserta nama zona), **Rak 03**, dan **Level 2**. Nama barang, SKU, dan barcode juga tampil. `TopAppBar` berisi tombol kembali dan nama barang (elipsis bila panjang). | UI |
| AC-F4-04 | Setiap barang menampilkan tepat **satu** lokasi picking. | API |
| AC-F4-05 | **Ketika** barang tidak ada (misalnya baru dihapus admin), **maka** server membalas `404 NOT_FOUND` "Barang tidak ditemukan" dan aplikasi menampilkan pesan itu beserta tombol kembali. | API, VM |
| AC-F4-06 | TalkBack membacakan lokasi per bagian: "Zona A, Rak 03, Level 2". | M |
| AC-F4-07 | Dengan ukuran font sistem 200%, kode lokasi tetap utuh dan terbaca. | M |

## F5 — Denah petunjuk

User story 5. Endpoint: `GET /map`.

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F5-01 | `GET /map` mengembalikan semua zona (urut `code`) beserta raknya (urut `code`). `grid.cols` = maks `grid_x + grid_w`, `grid.rows` = maks `grid_y + grid_h`; bila belum ada zona, keduanya 0. | BE, API |
| AC-F5-02 | **Ketika** Detail dibuka, **maka** seluruh denah tampil muat di lebar layar, setiap zona digambar dengan label kodenya. | UI, M |
| AC-F5-03 | Zona tujuan berwarna `primaryContainer`. Rak tujuan berwarna `primary`, berkedip pelan, dan diberi label kodenya. Rak lain berwarna `outline`. Tujuan tidak hanya dibedakan lewat warna. | UI, M |
| AC-F5-04 | Denah bisa di-zoom (pinch) dan digeser. Tombol **Reset tampilan** mengembalikan tampilan awal. | M |
| AC-F5-05 | Di bawah denah tampil ringkasan "Menuju Zona A → Rak 03 → Level 2". Level tidak digambar di denah. | UI |
| AC-F5-06 | **Ketika** denah gagal dimuat, **maka** kode lokasi tetap tampil, dan area denah menampilkan pesan beserta tombol **Coba lagi**. | VM, UI |
| AC-F5-07 | Denah disimpan di memori. **Ketika** admin menyimpan atau menghapus zona/rak, **maka** cache dibuang dan denah berikutnya memakai data terbaru. | VM |

## F6 — Kelola barang (admin)

User story 7 dan 8. Endpoint: `GET/POST /items`, `PUT/DELETE /items/{id}`.

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F6-01 | **Ketika** admin membuka daftar barang, **maka** barang tampil urut SKU, 50 per halaman, dan halaman berikutnya dimuat saat di-scroll. Setiap baris berisi nama, SKU, dan kode lokasi. | API, VM |
| AC-F6-02 | Kolom pencarian memfilter substring pada SKU, nama, atau barcode (`q`). Filter zona dan rak bisa dipakai bersamaan. | API, VM |
| AC-F6-03 | **Diberikan** belum ada barang, **maka** tampil "Belum ada barang" beserta tombol **Tambah barang**. | UI |
| AC-F6-04 | **Ketika** admin menyimpan barang baru dengan SKU, nama, barcode, rak, dan level yang valid, **maka** server membalas `201`, aplikasi menampilkan Snackbar "Barang disimpan", dan barang langsung bisa dicari picker. | API, VM |
| AC-F6-05 | Validasi field (ditampilkan di bawah field terkait): SKU 1–50 karakter tanpa spasi; nama 1–200 karakter; barcode 1–64 karakter tanpa spasi; rak wajib; level bilangan bulat 1–99. Pelanggaran dibalas `400 VALIDATION_ERROR` dengan `fields`. | BE, API, VM |
| AC-F6-06 | **Ketika** `rack_id` tidak ada, **maka** server membalas `400 VALIDATION_ERROR` dengan pesan "Rak tidak ditemukan" pada field `rack_id`. | API |
| AC-F6-07 | **Ketika** SKU sudah dipakai (tidak peka huruf besar/kecil), **maka** server membalas `409 DUPLICATE` dan field SKU menampilkan "SKU sudah dipakai". Untuk barcode: "Barcode sudah dipakai barang lain". | BE, API, UI |
| AC-F6-08 | Di form, dropdown Rak hanya berisi rak dari zona terpilih, dan pratinjau kode lokasi (`A-03-2`) berubah langsung saat zona, rak, atau level diganti. | VM, UI |
| AC-F6-09 | **Ketika** admin mengubah rak dan/atau level barang lalu menyimpan, **maka** lokasi barang berpindah, dan picker yang membuka barang itu melihat lokasi baru. Barang lain di lokasi lama tidak berubah. | API, BE |
| AC-F6-10 | Satu lokasi (rak + level) boleh dipakai beberapa barang. | BE |
| AC-F6-11 | **Ketika** admin menekan **Hapus**, **maka** muncul konfirmasi "Hapus barang \"<nama>\"? Tindakan ini tidak bisa dibatalkan.". Setelah dikonfirmasi, barang dihapus permanen (`204`) dan Snackbar tampil. | API, UI |
| AC-F6-12 | **Ketika** meninggalkan form dengan perubahan belum disimpan, **maka** muncul dialog "Buang perubahan?". | UI |
| AC-F6-13 | Barcode bisa diisi lewat ikon kamera di field Barcode (memakai alur scan F3). | M |
| AC-F6-14 | Tombol **Simpan** nonaktif selama request berjalan, sehingga data tidak terkirim dua kali. | VM |

## F7 — Kelola lokasi & denah (admin)

User story 9. Endpoint: `/zones`, `/racks`.

### Zona

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F7-01 | Daftar zona menampilkan kode, nama, dan jumlah rak, urut kode, beserta pratinjau denah keseluruhan tanpa sorotan. | API, UI |
| AC-F7-02 | Validasi zona: kode 1–5 karakter `A-Z 0-9` (disimpan huruf besar), nama 1–100 karakter, `grid_x/grid_y` 0–199, `grid_w/grid_h` 1–200 dan area tidak melewati sel 199. | BE, API |
| AC-F7-03 | **Ketika** kode zona sudah dipakai (tidak peka huruf besar/kecil), **maka** server membalas `409 DUPLICATE`. | BE, API |
| AC-F7-04 | **Ketika** area zona bertumpuk dengan zona lain, **maka** server membalas `409 GRID_CONFLICT` "Area zona bertumpuk dengan zona <kode>". Di form, area yang bertumpuk ditandai warna `error` pada pratinjau sebelum disimpan. | BE, API, UI |
| AC-F7-05 | **Ketika** area zona diubah sehingga ada rak miliknya di luar area baru, **maka** server membalas `409 GRID_CONFLICT` "<n> rak akan berada di luar area zona" dan zona tidak berubah. | BE, API |
| AC-F7-06 | **Ketika** menghapus zona yang masih punya rak, **maka** server membalas `409 IN_USE` "Zona masih memiliki <n> rak. Hapus atau pindahkan raknya dulu." dan aplikasi menampilkannya dalam dialog. Zona kosong terhapus (`204`). | BE, API, UI |

### Rak

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F7-07 | Rak tampil di detail zona dengan kode dan jumlah barang, urut kode zona lalu kode rak. | API, UI |
| AC-F7-08 | Validasi rak: zona wajib dan ada, kode 1–10 karakter `A-Z 0-9` (disimpan huruf besar, nol di depan dipertahankan), `grid_x/grid_y` 0–199. | BE, API |
| AC-F7-09 | **Ketika** posisi rak di luar area zonanya, **maka** server membalas `400 VALIDATION_ERROR` "Posisi rak harus berada di dalam area zona <kode>". | BE, API |
| AC-F7-10 | **Ketika** kode rak sudah ada di zona yang sama, **maka** server membalas `409 DUPLICATE` "Kode rak <kode> sudah ada di zona <zona>" dan pesan tampil di field Kode. Kode yang sama di zona berbeda (A-03 dan B-03) diterima. | BE, API, UI |
| AC-F7-11 | **Ketika** sel sudah ditempati rak lain, **maka** server membalas `409 GRID_CONFLICT` "Sel (x,y) sudah ditempati rak <lokasi>". | BE, API |
| AC-F7-12 | Di form rak, posisi bisa dipilih dengan mengetuk sel pada pratinjau denah. Hanya sel di dalam zona terpilih yang bisa dipilih, dan sel terisi ditandai. | UI, M |
| AC-F7-13 | **Ketika** rak dipindah ke zona lain, **maka** semua barang di rak itu ikut pindah dan kode lokasinya berubah (mis. `A-03-2` → `B-03-2`). | BE, API |
| AC-F7-14 | **Ketika** menghapus rak yang masih dipakai barang, **maka** server membalas `409 IN_USE` "Rak masih dipakai oleh <n> barang. Pindahkan barangnya dulu." dan aplikasi menampilkannya dalam dialog. Rak kosong terhapus (`204`). | BE, API, UI |
| AC-F7-15 | Setelah zona atau rak disimpan maupun dihapus, denah di layar Detail ikut ter-update (AC-F5-07). | VM |

## F8 — Kelola pengguna (admin)

User story 10. Endpoint: `GET/POST /users`, `PUT /users/{id}`.

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F8-01 | Daftar pengguna urut username. Setiap baris berisi nama, username, chip peran (**Admin**/**Picker**), dan status (**Aktif**/**Nonaktif**; teks redup bila nonaktif). Filter: Semua, Aktif, Nonaktif. | API, UI |
| AC-F8-02 | **Ketika** admin membuat pengguna dengan data valid, **maka** server membalas `201`, akun langsung aktif, dan bisa login. | API, BE |
| AC-F8-03 | Validasi: username 3–30 karakter `a-z 0-9 . _ -`; nama 1–100 karakter; password 8–72 karakter; peran `picker` atau `admin`. | BE, API |
| AC-F8-04 | **Ketika** username sudah dipakai (tidak peka huruf besar/kecil), **maka** server membalas `409 DUPLICATE` dan field Username menampilkan "Username sudah dipakai". | BE, API, UI |
| AC-F8-05 | Di form ubah, username tampil tetapi tidak bisa diubah. Nama, peran, dan status aktif bisa diubah. | UI, API |
| AC-F8-06 | **Ketika** password dikosongkan (`null`), **maka** password tidak berubah. **Ketika** diisi, **maka** password diganti dan semua sesi pengguna itu dihapus. | BE, API |
| AC-F8-07 | **Ketika** admin menonaktifkan akun, **maka** muncul konfirmasi "Nonaktifkan akun <nama>? Pengguna akan langsung keluar dari aplikasi.". Setelah disimpan, semua sesi pengguna itu dihapus dan request berikutnya darinya dibalas `401` (AC-F1-09). | BE, API, UI |
| AC-F8-08 | **Ketika** admin mencoba menonaktifkan atau mengubah peran akunnya sendiri, **maka** server membalas `409 SELF_CHANGE` "Anda tidak bisa menonaktifkan atau mengubah peran akun sendiri". Di aplikasi, switch Aktif dan pilihan Peran untuk akun sendiri sudah nonaktif sejak awal. | BE, API, UI |
| AC-F8-09 | **Ketika** perubahan akan menyisakan 0 admin aktif, **maka** server membalas `409 LAST_ADMIN` "Harus ada minimal satu admin aktif" dan tidak ada data yang berubah. | BE, API |
| AC-F8-10 | Tidak ada endpoint maupun tombol untuk menghapus pengguna. | API, UI |

## F9 — Aplikasi Android satu tangan

Berlaku untuk semua layar. Rincian per layar ada di [ui-checklist.md](ui-checklist.md).

| ID | Skenario | Uji |
| -- | -------- | --- |
| AC-F9-01 | Kolom pencarian dan tombol **Scan** berada di sepertiga bawah layar Cari, dalam jangkauan ibu jari. Aksi utama di layar lain (FAB, Simpan) juga di bagian bawah. | UI, M |
| AC-F9-02 | Target sentuh ≥ 48 × 48 dp, tombol aksi utama ≥ 56 dp, jarak antar elemen yang bisa disentuh ≥ 8 dp. | UI, M |
| AC-F9-03 | Tata letak satu kolom tanpa scroll horizontal di lebar 360 dp. Keyboard tidak menutupi input aktif maupun tombol simpan. Konten tidak tertutup status bar atau navigation bar. | M |
| AC-F9-04 | Admin melihat `NavigationBar` di bawah (Cari, Barang, Lokasi, Pengguna). Picker hanya melihat layar Cari, tanpa `NavigationBar`. | UI |
| AC-F9-05 | Hanya komponen Material Design 3. Dynamic color aktif di Android 12+ dengan skema bawaan sebagai fallback. Tampilan benar di tema terang dan gelap. | M |
| AC-F9-06 | Semua teks UI dan pesan error berbahasa Indonesia, berasal dari `strings.xml` atau `message` server. Kode teknis (`VALIDATION_ERROR`, HTTP 500, stack trace) tidak pernah tampil. | UI, M |
| AC-F9-07 | **Ketika** tidak ada koneksi atau timeout, **maka** tampil "Tidak dapat terhubung ke server. Periksa koneksi Anda." beserta tombol **Coba lagi**. **Ketika** server membalas 500, **maka** tampil `message` dari server. | VM |
| AC-F9-08 | Setiap layar yang memuat data punya keadaan memuat, kosong, dan error (dengan **Coba lagi**). Tombol aksi nonaktif selama memuat. | VM, UI |
| AC-F9-09 | Simpan/hapus yang berhasil memunculkan Snackbar singkat. Setiap hapus didahului dialog konfirmasi yang menyebut nama datanya, dengan tombol berwarna `error`. | UI |
| AC-F9-10 | Semua ikon yang bisa disentuh punya `contentDescription` berbahasa Indonesia. Layar tetap terbaca dengan ukuran font sistem 200%. | UI, M |
| AC-F9-11 | Tombol Back: dari Detail kembali ke Cari; dari Cari keluar aplikasi (tidak kembali ke Login). | UI, M |

---

## Di luar cakupan

Kriteria berikut **tidak** diuji karena di luar cakupan MVP ([prd.md §7](prd.md)): stok dan transaksi, harga, integrasi WMS/ERP, mode offline, riwayat/favorit, lokasi cadangan, navigasi rute, impor/ekspor massal, cetak label, iOS, dan web app.

## Ringkasan jumlah kriteria

| Fitur | Jumlah AC |
| ----- | --------- |
| F1 Login & peran | 12 |
| F2 Pencarian fuzzy | 12 |
| F3 Scan barcode | 9 |
| F4 Detail lokasi | 7 |
| F5 Denah | 7 |
| F6 Kelola barang | 14 |
| F7 Kelola zona & rak | 15 |
| F8 Kelola pengguna | 10 |
| F9 Android satu tangan | 11 |
| **Total** | **97** |
