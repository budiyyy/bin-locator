# Heuristik UI/UX — Bin Locator (Compose + Material 3)

Isi:
1. Siapa penggunanya (dan mengapa itu menentukan segalanya)
2. Cara menilai — pertanyaan per layar
3. Hierarki & tipografi
4. Tata letak & ruang
5. Warna & tema
6. Bentuk, elevasi, ikon
7. Memilih komponen M3
8. Keadaan layar & umpan balik
9. Form
10. Aksesibilitas
11. Gerak (motion)
12. Pola sebelum/sesudah

---

## 1. Siapa penggunanya

**Picker** berjalan di lorong gudang, memegang HP dengan satu tangan (tangan lain membawa keranjang/barang), kadang memakai sarung tangan, cahaya bisa redup atau silau, dan ingin jawaban dalam satu lirikan: *di mana barang ini?*

Akibatnya:
- **Sekali lirik**: informasi utama (kode lokasi) harus terbaca dari jarak lengan tanpa berhenti berjalan → besar, tebal, kontras tinggi, selalu di atas lipatan.
- **Zona ibu jari**: aksi yang sering (cari, scan, simpan) di sepertiga bawah layar; aksi jarang/berbahaya (hapus, keluar) boleh di atas.
- **Toleran pada jari besar**: target ≥ 48 dp, jarak antar target ≥ 8 dp, tombol utama ≥ 56 dp.
- **Minim mengetik**: debounce pencarian, keyboard yang tepat, scan sebagai jalan pintas.
- **Tidak menghukum kesalahan**: konfirmasi sebelum hapus, pesan error yang memberi jalan keluar ("Coba lagi", "Scan lagi", "Cari manual").

**Admin** bekerja lebih lama per layar (mengelola data), sering di form. Prioritasnya: kepadatan informasi yang cukup, validasi yang jelas di bawah field, dan pratinjau hasil (kode lokasi, denah) sebelum menyimpan.

"Menarik" di aplikasi kerja **bukan** dekorasi: tampilan terasa menarik bila hierarkinya jelas, rapi (jarak & perataan konsisten), warnanya bermakna, dan setiap keadaan (termasuk kosong/error) tampak dirancang, bukan sisa.

## 2. Cara menilai — pertanyaan per layar

1. **Tujuan**: apa satu hal yang pengguna cari/lakukan di sini? Apakah elemen itu paling menonjol (ukuran, bobot, warna, posisi)?
2. **Lirikan 2 detik**: bila layar dilihat 2 detik, apa yang teringat? Bila jawabannya bukan tujuan di atas, hierarkinya salah.
3. **Ibu jari**: tandai setiap aksi — di zona mana? Seberapa besar? Seberapa sering dipakai?
4. **Keadaan**: memuat, kosong, error, sukses, sedang mengirim, data panjang (nama 2 baris), daftar panjang, font 200%, tema gelap — mana yang belum dirancang?
5. **Konsistensi**: apakah elemen yang sama (kode lokasi, tombol simpan, dialog hapus, snackbar) tampak & berperilaku sama dengan layar lain? Komponen bersama dipakai?
6. **Bahasa**: teks pendek, Bahasa Indonesia sehari-hari, kata kerja di tombol ("Simpan", bukan "OK"), pesan error menjelaskan apa yang bisa dilakukan.
7. **Kebisingan**: adakah elemen yang tidak membantu tujuan (garis pemisah berlebihan, ikon dekoratif, teks penjelas yang tidak dibaca)? Kurangi sebelum menambah.

## 3. Hierarki & tipografi

Pakai skala M3, jangan `fontSize` manual. Pemetaan yang konsisten untuk proyek ini:

| Peran | Gaya M3 | Contoh |
| ----- | ------- | ------ |
| Informasi utama layar | `displayLarge` / `displayMedium`, Bold, `primary` | Kode lokasi `A-03-2` di Detail |
| Judul layar | `TopAppBar` (title default) | "Cari barang" |
| Judul bagian | `titleMedium` | "Denah", "Rak di zona ini" |
| Baris utama daftar | `bodyLarge` (headline ListItem) | Nama barang |
| Baris pendukung | `bodyMedium`, `onSurfaceVariant` | SKU, username |
| Nilai penting di daftar | `titleMedium` Bold | Kode lokasi di kanan baris |
| Label kecil/meta | `labelMedium` / `labelLarge` | Chip, label zona di denah |

Aturan praktis:
- **Satu titik fokus per layar.** Bila dua elemen sama besar & sama tebal, tidak ada yang menonjol.
- **Kontras peran, bukan ukuran saja**: bedakan utama vs pendukung lewat bobot + warna (`onSurface` vs `onSurfaceVariant`) sebelum menambah ukuran.
- **Teks penting tidak di bawah `bodyMedium`** untuk layar picker (dibaca sambil berjalan).
- Batasi baris dengan `maxLines` + `TextOverflow.Ellipsis` untuk nama panjang, tapi jangan memotong informasi utama — kode lokasi memakai auto-size (`LocationBadge`).

## 4. Tata letak & ruang

- **Grid 4/8 dp** lewat token `Spacing` (`xs 4, sm 8, md 12, lg 16, xl 24, xxl 32`). Angka dp mentah di fitur = tanda inkonsistensi.
- **Kedekatan = hubungan**: elemen yang berkaitan berjarak `sm`, antar kelompok `lg`–`xl`. Bila semua berjarak sama, layar terasa datar/polos.
- **Tepi layar `lg` (16 dp)**, konten satu kolom, tanpa scroll horizontal di 360 dp.
- **Perataan**: satu garis kiri untuk teks; jangan campur rata tengah dan rata kiri dalam satu kelompok.
- **Ruang kosong bukan pemborosan**: ia yang membuat informasi utama "bernapas". Tapi di daftar admin, kepadatan wajar (`ListItem` standar) lebih baik dari kartu besar.
- **Insets**: konten tidak tertutup status/navigation bar; form memakai `imePadding()` sehingga keyboard tidak menutupi input aktif & tombol simpan.

## 5. Warna & tema

Selalu dari `MaterialTheme.colorScheme`; dynamic color aktif di Android 12+.

| Kebutuhan | Peran warna |
| --------- | ----------- |
| Informasi/aksi utama | `primary` (teks/ikon), `primaryContainer` + `onPrimaryContainer` (latar sorotan) |
| Kelompok/kartu netral | `surfaceContainer*` / `secondaryContainer` |
| Teks pendukung | `onSurfaceVariant` |
| Garis/pembatas | `outlineVariant` (lembut), `outline` (tegas) |
| Bahaya/hapus/error | `error`, `errorContainer` |
| Latar gelap kamera | `scrim` |

Aturan praktis:
- **Warna = makna**: `primary` dipakai hemat untuk hal terpenting; bila semuanya biru, tidak ada yang penting.
- **Jangan hanya warna**: status juga punya teks/ikon/bentuk (rak tujuan: warna + label + cincin; nonaktif: redup + kata "Nonaktif").
- **Kontras ≥ 4.5:1** untuk teks. Pasangan `onX` di atas `X` sudah aman; teks `primary` di atas `primaryContainer` perlu dicek.
- **Cek tema gelap**: warna yang di-hardcode (`Color.White`, hex) hampir selalu rusak di tema gelap.

## 6. Bentuk, elevasi, ikon

- Bentuk dari `MaterialTheme.shapes` (`medium` untuk kartu/chip info, `extraLarge`/pil untuk FAB & tombol utama). Jangan campur radius acak.
- Elevasi M3 terutama **tonal** (`tonalElevation`/`surfaceContainer`), bukan bayangan tebal. Bar bawah yang memuat aksi diberi tonal agar terpisah dari konten.
- Ikon Material Symbols dengan gaya konsisten (Filled di proyek ini). Ikon aksi selalu disertai label bila ruang cukup (ExtendedFAB "Scan" lebih jelas dari FAB ikon saja).
- Ikon dekoratif: `contentDescription = null`; ikon yang bisa disentuh: deskripsi Bahasa Indonesia dari `strings.xml`.

## 7. Memilih komponen M3

| Kebutuhan | Komponen | Catatan |
| --------- | -------- | ------- |
| Aksi utama layar | `ExtendedFloatingActionButton` / `PrimaryBottomButton` | Di bawah, label kata kerja |
| Navigasi admin antar bagian | `NavigationBar` | 3–5 tujuan, ikon + label |
| Daftar data | `LazyColumn` + `ListItem` + `HorizontalDivider` | `key = { it.id }` |
| Mengelompokkan info terkait | `Card` / `Surface` dengan `shape` | Bukan untuk setiap baris daftar |
| Filter | `FilterChip` (bisa dengan menu) | Status terpilih terlihat |
| Pilihan 2–3 opsi eksklusif | `SingleChoiceSegmentedButtonRow` | Peran Picker/Admin |
| Pilihan dari daftar | `ExposedDropdownMenuBox` (`DropdownField`) | Zona, rak |
| Nilai boolean | `Switch` dalam baris `toggleable` | Seluruh baris bisa disentuh |
| Konfirmasi hapus/nonaktif | `AlertDialog` (`ConfirmDialog`, `isDestructive`) | Sebut nama datanya |
| Hasil aksi singkat | `Snackbar` | "Barang disimpan" |
| Penolakan yang harus dibaca | `AlertDialog` (`MessageDialog`) | 409 IN_USE |
| Status/label kecil | `AssistChip`/`SuggestionChip`, `Badge` | Peran pengguna |
| Progres tanpa memblokir | `LinearProgressIndicator` tipis | Daftar lama tetap tampil |

## 8. Keadaan layar & umpan balik

Setiap layar data punya keadaan yang **dirancang**:
- **Memuat**: `LoadingState` / skeleton; tombol aksi nonaktif agar tidak dikirim dua kali. Memuat ulang saat data ada → indikator tipis, konten lama tetap.
- **Kosong**: ikon + satu kalimat + aksi bila relevan ("Belum ada barang" + "Tambah barang"). Keadaan kosong tanpa ikon/aksi terasa "rusak", bukan "kosong".
- **Error**: pesan dari server apa adanya + "Coba lagi". Error sebagian (denah gagal) tidak boleh menghapus informasi yang berhasil (kode lokasi).
- **Sukses**: Snackbar singkat setelah simpan/hapus; navigasi kembali ke daftar yang sudah dimuat ulang.
- **Sedang mengirim**: indikator di dalam tombol, tombol nonaktif.
- **Haptic** untuk peristiwa fisik (barcode terbaca).

## 9. Form

- Label selalu terlihat (`OutlinedTextField` label), field wajib ditandai "*".
- `keyboardOptions` sesuai isi (`Number` untuk level/posisi, `Characters` untuk kode/SKU, `Password`), `ImeAction.Next` berantai dan `Done` di field terakhir.
- Validasi saat simpan atau saat field kehilangan fokus — jangan memerahkan field saat pengguna baru mulai mengetik.
- Pesan error di `supportingText` field terkait, berisi cara memperbaiki ("Level harus angka 1–99").
- **Pratinjau hasil** di form yang hasilnya abstrak (kode lokasi `A-03-2`, area zona di denah) mencegah salah simpan.
- Tombol Simpan di bawah, lebar penuh, selalu terlihat di atas keyboard; perubahan belum disimpan → dialog "Buang perubahan?".

## 10. Aksesibilitas

- Target sentuh ≥ 48×48 dp (`IconButton` sudah 48 dp; jangan perkecil dengan `size()`), aksi utama ≥ 56 dp.
- Font sistem 200%: tidak ada teks terpotong; baris boleh membungkus; informasi utama tetap terlihat (auto-size).
- TalkBack: urutan fokus logis; elemen gabungan memakai `semantics(mergeDescendants = true)` atau `clearAndSetSemantics`; kode lokasi dibacakan per bagian ("Zona A, Rak 03, Level 2").
- Kontras teks ≥ 4.5:1; informasi tidak hanya lewat warna.
- `liveRegion` untuk pesan error yang muncul tanpa navigasi (mis. error login).

## 11. Gerak (motion)

- Gerak harus **bermakna**: menarik perhatian ke tujuan (rak berkedip pelan), menjelaskan perubahan (`AnimatedVisibility` untuk panel hasil, `Crossfade` antar keadaan memuat → konten).
- Durasi pendek (150–300 ms) untuk transisi; animasi berulang lambat dan lembut (≥ 800 ms per siklus), tidak berkedip cepat.
- Jangan menganimasikan hal yang dilihat berulang kali tiap hari secara berlebihan — picker membuka Detail ratusan kali.

## 12. Pola sebelum/sesudah

**Keadaan kosong yang terasa dirancang**
```kotlin
// Sebelum: hanya teks
Text("Belum ada barang")

// Sesudah: ikon + kalimat + aksi, memakai komponen bersama
EmptyState(text = stringResource(R.string.item_list_empty), modifier = contentModifier) {
    FilledTonalButton(onClick = { onAction(ItemListAction.AddClicked) }) {
        Text(stringResource(R.string.item_list_add))
    }
}
```

**Hierarki baris daftar**
```kotlin
// Sebelum: semua teks sama gaya, lokasi tenggelam
Row { Text(item.name); Text(item.sku); Text(item.location.code) }

// Sesudah: ListItem dengan peran jelas
ListItem(
    headlineContent = { Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
    supportingContent = { Text(item.sku) },              // onSurfaceVariant otomatis
    trailingContent = { LocationBadge(item.location) },  // titleMedium Bold
    modifier = Modifier.clickable { onAction(ItemClicked(item.id)) },
)
```

**Aksi utama di zona ibu jari**
```kotlin
// Sebelum: tombol simpan di akhir konten yang di-scroll (bisa tersembunyi)
Column(Modifier.verticalScroll(...)) { /* field */ Button(onClick = save) { Text("Simpan") } }

// Sesudah: tombol di bottomBar, selalu terlihat, di atas keyboard
Scaffold(bottomBar = {
    PrimaryBottomButton(
        text = stringResource(R.string.common_save),
        onClick = { onAction(SaveClicked) },
        isLoading = state.isSubmitting,
        modifier = Modifier.navigationBarsPadding().imePadding().padding(Spacing.lg),
    )
}) { padding -> /* field */ }
```
