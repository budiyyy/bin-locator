# Konvensi Layar Android (MVVM + Compose + M3) — Bin Locator

Acuan induk: `docs/tech.md` §2 & §4, `docs/ui-checklist.md`, `docs/api-contract.md`.
Bila ada yang bertentangan, **dokumen di `docs/` yang menang**. Perbarui dulu dokumennya, baru file ini.

`<pkg>` = package root aplikasi (sama dengan `namespace` di `app/build.gradle.kts`).

---

## 1. Struktur folder

### 1.1 Modul

| Modul | Jenis | Boleh bergantung ke | Isi |
| ----- | ----- | ------------------- | --- |
| `:domain` | Kotlin/JVM murni + `java-test-fixtures` | `kotlinx-coroutines-core`, `javax.inject` saja | model, `DomainError` & `DomainResult` (paket `domain.error`), interface repository, use case; `Fake*Repository` di `testFixtures` |
| `:data` | Android library | `:domain` | Retrofit API, DTO, mapper, DataStore, `*RepositoryImpl` |
| `:app` | Android application | `:domain`, `:data` (hanya untuk DI) | Hilt module, theme, navigasi, komponen bersama, fitur |

Di `:app`, kode di luar `di/` **tidak boleh** mengimpor apa pun dari `:data`.

### 1.2 Satu fitur = satu paket

```
app/src/main/kotlin/<pkg>/feature/<fitur>/
├── <Nama>Route.kt        Composable stateful: ambil ViewModel, collect state & effect
├── <Nama>Screen.kt       Composable stateless: (state, onAction) → UI, plus @Preview
├── <Nama>ViewModel.kt
├── <Nama>Contract.kt     <Nama>UiState, <Nama>Action, <Nama>Effect
├── <Nama>Destination.kt  route navigasi (@Serializable) + NavGraphBuilder.<nama>Screen()
└── component/            composable yang HANYA dipakai fitur ini (opsional)

app/src/test/kotlin/<pkg>/feature/<fitur>/<Nama>ViewModelTest.kt
app/src/androidTest/kotlin/<pkg>/feature/<fitur>/<Nama>ScreenTest.kt
```

Paket fitur yang ada (sesuai tech.md §4.2):

| Paket | Isi |
| ----- | --- |
| `feature/login` | layar Login |
| `feature/search` | layar Cari |
| `feature/scan` | layar Scan |
| `feature/detail` | layar Detail barang + denah |
| `feature/admin/items` | daftar barang (admin) |
| `feature/admin/itemform` | form tambah/ubah barang |
| `feature/admin/zones` | daftar zona |
| `feature/admin/zoneform` | form zona |
| `feature/admin/rackform` | form rak |
| `feature/admin/users` | daftar pengguna |
| `feature/admin/userform` | form tambah/ubah pengguna |

Form dipisah dari daftar karena keduanya punya `UiState` yang berbeda.

### 1.3 Bagian bersama

```
app/.../ui/theme/       Theme.kt, Color.kt, Type.kt, Spacing.kt
app/.../ui/component/   LoadingState, EmptyState, ErrorState, ConfirmDialog,
                        AppTextField, LocationBadge, WarehouseMap, PrimaryBottomButton
app/.../ui/navigation/  AppNavHost.kt, guard peran admin
app/.../ui/text/        UiText.kt, DomainError.toUiText()
app/.../di/             Hilt module (@Binds *RepositoryImpl → interface)

domain/.../model/  error/  repository/  usecase/
domain/src/testFixtures/kotlin/.../  Fake<Nama>Repository (dipakai test :domain & :app)

data/.../remote/  remote/dto/  local/  mapper/  repository/
```

Komponen baru masuk ke `ui/component/` hanya bila dipakai **≥ 2 fitur**. Bila tidak, taruh di `feature/<fitur>/component/`.

---

## 2. Aturan alur data (Unidirectional Data Flow)

```
 ┌────────── Screen (stateless) ──────────┐
 │  render(UiState)        onAction(Action)│
 └───────▲───────────────────────┬────────┘
         │ StateFlow<UiState>    │
         │ Flow<Effect>          ▼
 ┌───────┴────────── ViewModel ───────────┐
 │  reduce: DomainResult → UiState         │
 └───────▲───────────────────────┬────────┘
         │ DomainResult<T>       │ invoke(...)
 ┌───────┴────────── UseCase (:domain) ───┐
 └───────▲───────────────────────┬────────┘
         │                       ▼
 ┌───────┴── Repository interface (:domain)
 │           ← RepositoryImpl (:data) → Retrofit / DataStore
 └────────────────────────────────────────┘
```

### 2.1 Screen & Route
1. `<Nama>Route` adalah **satu-satunya** composable yang menyentuh ViewModel:
   - mengambil ViewModel dengan `hiltViewModel()`;
   - membaca state dengan `collectAsStateWithLifecycle()`;
   - mengumpulkan effect di `LaunchedEffect` (lihat contoh di §5).
2. `<Nama>Screen(state, onAction, modifier)` **tidak** mengenal ViewModel, Hilt, `NavController`, maupun use case. Semua kejadian dari pengguna diteruskan lewat `onAction(...)`.
3. Composable tidak berisi logika bisnis. Boleh ada logika tampilan sederhana, misalnya `if (state.isLoading)`.
4. State lokal yang murni visual (expanded, scroll, fokus) boleh memakai `remember`/`rememberSaveable` di Screen. Semua yang lain ada di `UiState`.

### 2.2 ViewModel
1. Diberi anotasi `@HiltViewModel` dan bergantung **hanya** pada use case dan `SavedStateHandle`.
   - Dilarang bergantung ke `Context`, `Resources`, repository, DTO, atau Retrofit.
2. State diekspos sebagai `val uiState: StateFlow<<Nama>UiState>`, dari `private val _uiState = MutableStateFlow(...)` yang diubah dengan `_uiState.update { it.copy(...) }`.
3. Input pengguna masuk lewat **satu** pintu, `fun onAction(action: <Nama>Action)`, yang di dalamnya memakai `when`.
4. Kejadian sekali jalan (navigasi, snackbar, getar) diekspos sebagai `val effects: Flow<<Nama>Effect>` dari `Channel<<Nama>Effect>(Channel.BUFFERED)` lewat `receiveAsFlow()`. Kejadian ini **tidak** disimpan di `UiState`.
5. Coroutine dijalankan di `viewModelScope.launch {}`. ViewModel tidak memanggil `withContext(Dispatchers.IO)`, karena perpindahan thread menjadi urusan `:data`.
6. Argumen navigasi dibaca dengan `savedStateHandle.toRoute<<Nama>Destination>()`.
7. Pencarian atau input berantai memakai `MutableStateFlow` + `debounce` + `distinctUntilChanged` + `flatMapLatest`, lalu `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ...)`.
8. Data dimuat awal di `init {}`. Untuk mencoba lagi, panggil fungsi `load()` yang sama lewat action `RetryClicked`.

### 2.3 Use case & repository
1. Use case adalah `class <Kerja><Objek>UseCase @Inject constructor(repo: ...)` dengan satu `suspend operator fun invoke(...)`, atau `operator fun invoke(...): Flow<...>` untuk aliran data.
2. Use case dan repository mengembalikan `DomainResult<T>`:
   ```kotlin
   sealed interface DomainResult<out T> {
       data class Success<T>(val value: T) : DomainResult<T>
       data class Failure(val error: DomainError) : DomainResult<Nothing>
   }
   ```
3. `RepositoryImpl` menangkap semua exception (`HttpException`, `IOException`, serialisasi) dan mengubahnya menjadi `DomainError` lewat `ErrorMapper`. **Tidak ada exception yang bocor** ke luar `:data`.
4. Mapping DTO ↔ domain hanya ada di `:data/mapper`, dalam bentuk extension function `ItemDto.toDomain()` dan `Item.toRequestDto()`.
5. ViewModel selalu memanggil use case, bahkan bila use case itu hanya meneruskan panggilan ke repository.

### 2.4 Error ke UI
1. `DomainError` (di `:domain`):
   - `Network`
   - `Unauthenticated`
   - `Forbidden(message)`
   - `NotFound(message)`
   - `Validation(message, fields: Map<String, String>)`
   - `Conflict(code, message, fields)`
   - `Server(message)`
   Pemetaan HTTP ke `DomainError` di `ErrorMapper`:

   | Respons | `DomainError` |
   | ------- | ------------- |
   | 400 | `Validation` |
   | 401 `INVALID_CREDENTIALS` | `Validation` (pesan ditampilkan di layar Login) |
   | 401 lain | `Unauthenticated` |
   | 403 (termasuk `ACCOUNT_INACTIVE`) | `Forbidden` |
   | 404 | `NotFound` |
   | 409 | `Conflict(code)` |
   | 429 dan 5xx | `Server` |
   | `IOException` | `Network` |

2. Di ViewModel, error diubah menjadi `UiText` lewat `DomainError.toUiText()`. Pesan dari server dipakai apa adanya (`UiText.Dynamic`). `Network` memakai `UiText.Res(R.string.error_network)`.
3. `UiText` di-resolve di composable dengan `asString()`. `UiState` tidak boleh berisi `String` hasil `getString()`.
4. `Validation.fields` dan `Conflict.fields` dimasukkan ke `UiState.fieldErrors: Map<FormField, UiText>`, lalu ditampilkan di bawah input terkait.
5. `Unauthenticated` **tidak** ditangani per layar. Error ini ditangani secara global oleh `ObserveSessionUseCase` di `AppNavHost`.

### 2.5 Bentuk `UiState`
- `data class` yang immutable dengan nilai default untuk semua field, misalnya `<Nama>UiState()`.
- Daftar memakai `List` (atau `ImmutableList` bila sudah memakai `kotlinx.collections.immutable`), dan tidak pernah memakai `MutableList`.
- Pola field standar:

| Field | Tipe | Kegunaan |
| ----- | ---- | -------- |
| `isLoading` | `Boolean` | Memuat data awal |
| `isSubmitting` | `Boolean` | Mengirim form; menonaktifkan tombol |
| `error` | `UiText?` | Error satu layar, ditampilkan dengan `ErrorState` |
| `fieldErrors` | `Map<FormField, UiText>` | Error per input |
| data | — | Contoh: `items: List<Item>`, `item: Item?` |

- Bila keadaan layar saling eksklusif (memuat / konten / error), boleh memakai `sealed interface` di dalam state. Pilih satu gaya per layar, jangan dicampur.

---

## 3. Penamaan

| Hal | Pola | Contoh |
| --- | ---- | ------ |
| Paket fitur | huruf kecil, tanpa `_` | `feature/admin/itemform` |
| Composable stateful | `<Nama>Route` | `ItemDetailRoute` |
| Composable stateless | `<Nama>Screen` | `ItemDetailScreen` |
| ViewModel | `<Nama>ViewModel` | `ItemDetailViewModel` |
| State | `<Nama>UiState` | `ItemDetailUiState` |
| Action (input) | `sealed interface <Nama>Action`; anggota berupa **peristiwa lampau** | `QueryChanged(query)`, `ItemClicked(id)`, `RetryClicked`, `SaveClicked` |
| Effect (sekali jalan) | `sealed interface <Nama>Effect`; anggota berupa **perintah** | `NavigateToDetail(id)`, `ShowSnackbar(text)`, `NavigateBack` |
| Destination | `@Serializable data object/class <Nama>Destination` | `ItemDetailDestination(itemId: Long)` |
| Fungsi nav graph | `NavGraphBuilder.<nama>Screen(...)`, `NavController.navigateTo<Nama>(...)` | `itemDetailScreen()`, `navigateToItemDetail(id)` |
| Use case | `<Kerja><Objek>UseCase` | `SearchItemsUseCase`, `GetItemByBarcodeUseCase`, `SaveItemUseCase` |
| Interface repository | `<Objek>Repository` | `ItemRepository` |
| Implementasi | `<Objek>RepositoryImpl` | `ItemRepositoryImpl` |
| Fake untuk test | `Fake<Objek>Repository` | `FakeItemRepository` |
| DTO | `<Objek>Dto`, `<Objek>RequestDto` | `ItemDto`, `ItemRequestDto` |
| Mapper | `fun <Dto>.toDomain()`, `fun <Model>.toRequestDto()` | `ItemDto.toDomain()` |
| Komponen bersama | kata benda, tanpa awalan `App` kecuali membungkus komponen M3 | `LocationBadge`, `AppTextField` |
| Callback composable | `on<Peristiwa>` | `onRetry`, `onItemClick` |
| Test class | `<Kelas>Test` | `ItemDetailViewModelTest` |
| Nama fungsi test (JVM: `src/test`) | backtick, kalimat Indonesia: kondisi → hasil | `` `barcode tidak ditemukan menampilkan pesan dan tombol scan lagi`() `` |
| Nama fungsi test (`src/androidTest`) | `kondisi_hasil` tanpa spasi (runtime Android lama tidak mendukung spasi) | `error_menampilkanPesan_danRetryMengirimAction()` |
| String resource | `<fitur>_<elemen>[_<keterangan>]`, bersama: `common_*`, error: `error_*` | `search_placeholder`, `detail_level_label`, `common_retry`, `error_network` |
| Test tag | `"<fitur>:<elemen>"` di konstanta `<Nama>TestTags` | `"search:input"`, `"detail:location_code"` |

Kode dan identifier ditulis dalam bahasa Inggris. **Teks yang tampil ke pengguna** dan nama fungsi test ditulis dalam Bahasa Indonesia.

---

## 4. UI standar

Checklist lengkap per layar ada di `docs/ui-checklist.md`. Bagian ini berisi cara implementasinya.

### 4.1 Tema & token
- Hanya memakai `androidx.compose.material3`, tanpa mengimpor `androidx.compose.material.*` (M2).
- Warna hanya dari `MaterialTheme.colorScheme.*`, dan tipografi hanya dari `MaterialTheme.typography.*`. Tidak ada `Color(0x...)` atau `fontSize = ..sp` di fitur.
- Jarak memakai token `Spacing`:

| Token | Nilai | Pemakaian |
| ----- | ----- | --------- |
| `xs` | 4.dp | — |
| `sm` | 8.dp | — |
| `md` | 12.dp | — |
| `lg` | 16.dp | Padding tepi layar |
| `xl` | 24.dp | — |
| `xxl` | 32.dp | — |

- Ukuran:
  - Target sentuh minimal 48.dp.
  - Tombol aksi utama setinggi minimal 56.dp, memakai `PrimaryBottomButton`.
- Kode lokasi selalu memakai `LocationBadge`: `displayLarge` di layar Detail dan `titleMedium` di daftar.

### 4.2 Kerangka layar
```kotlin
Scaffold(
    topBar = { TopAppBar(...) },                 // judul + navigasi kembali / menu akun
    bottomBar = { /* aksi utama / input cari */ },// zona ibu jari
    floatingActionButton = { /* aksi tambah / Scan */ },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    contentWindowInsets = WindowInsets.safeDrawing,
) { padding -> /* konten pakai Modifier.padding(padding) */ }
```
- Aksi utama berada di `bottomBar` atau FAB, **tidak** di bagian atas konten.
- Form diberi `Modifier.imePadding()`, dan kolomnya bisa di-scroll.

### 4.3 Keadaan wajib
Render dengan urutan berikut dan pakai komponen bersama:

| Kondisi | Tampilan |
| ------- | -------- |
| `isLoading` dan data belum ada | `LoadingState()` |
| `error != null` dan data belum ada | `ErrorState(message, onRetry = { onAction(RetryClicked) })` |
| Data kosong | `EmptyState(icon, text, action?)` |
| Lainnya | Konten |

Saat memuat ulang padahal data sudah ada, pakai `LinearProgressIndicator` tipis dan biarkan konten lama tetap terlihat.

### 4.4 Daftar & form
- `LazyColumn` dengan `key = { it.id }`. Setiap baris memakai `ListItem` dari M3.
- Input memakai `AppTextField` (pembungkus `OutlinedTextField`): `isError` dan `supportingText` diambil dari `fieldErrors`, label untuk field wajib diberi "*", dan `keyboardOptions` disesuaikan (`KeyboardType.Number` untuk angka; `ImeAction.Next/Done`).
- Hapus atau nonaktifkan selalu memakai `ConfirmDialog(title, text, confirmLabel, isDestructive = true)`.
- Tombol simpan `enabled = !state.isSubmitting`, dengan indikator kecil di dalam tombol saat submit berjalan.

### 4.5 Aksesibilitas
- Ikon yang bisa disentuh punya `contentDescription = stringResource(...)`. Ikon dekoratif memakai `null`.
- Kode lokasi diberi `Modifier.semantics { contentDescription = "Zona A, Rak 03, Level 2" }`.
- Tidak membedakan informasi hanya lewat warna.

### 4.6 Composable API
- Parameter wajib diletakkan pertama, lalu `modifier: Modifier = Modifier` sebagai **parameter opsional pertama**, lalu parameter opsional lain, lalu lambda konten terakhir.
- `modifier` hanya diteruskan ke elemen terluar.
- Parameter berupa nilai stabil (model domain atau `UiState`), bukan ViewModel atau `Flow`.

### 4.7 Preview
- Setiap `<Nama>Screen` punya `@PreviewLightDark` untuk keadaan: konten, memuat, kosong, dan error.
- Ada satu preview dengan `fontScale = 2f`.
- Data preview diambil dari `PreviewData` di `ui/preview/`, tanpa jaringan.

---

## 5. Kerangka kode referensi

```kotlin
// ItemDetailContract.kt
data class ItemDetailUiState(
    val isLoading: Boolean = true,
    val item: Item? = null,
    val map: MapLayout? = null,
    val mapError: UiText? = null,
    val error: UiText? = null,
)
sealed interface ItemDetailAction {
    data object RetryClicked : ItemDetailAction
    data object BackClicked : ItemDetailAction
}
sealed interface ItemDetailEffect {
    data object NavigateBack : ItemDetailEffect
}

// ItemDetailViewModel.kt
@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getItem: GetItemUseCase,
    private val getMap: GetMapUseCase,
) : ViewModel() {
    private val itemId = savedStateHandle.toRoute<ItemDetailDestination>().itemId

    private val _uiState = MutableStateFlow(ItemDetailUiState())
    val uiState: StateFlow<ItemDetailUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ItemDetailEffect>(Channel.BUFFERED)
    val effects: Flow<ItemDetailEffect> = _effects.receiveAsFlow()

    init { load() }

    fun onAction(action: ItemDetailAction) = when (action) {
        ItemDetailAction.RetryClicked -> load()
        ItemDetailAction.BackClicked -> { _effects.trySend(ItemDetailEffect.NavigateBack); Unit }
    }

    private fun load() = viewModelScope.launch {
        _uiState.update { it.copy(isLoading = true, error = null) }
        when (val r = getItem(itemId)) {
            is DomainResult.Success -> _uiState.update { it.copy(isLoading = false, item = r.value) }
            is DomainResult.Failure -> _uiState.update { it.copy(isLoading = false, error = r.error.toUiText()) }
        }
        when (val m = getMap()) {
            is DomainResult.Success -> _uiState.update { it.copy(map = m.value, mapError = null) }
            is DomainResult.Failure -> _uiState.update { it.copy(mapError = m.error.toUiText()) }
        }
    }
}

// ItemDetailRoute.kt
@Composable
fun ItemDetailRoute(onNavigateBack: () -> Unit, viewModel: ItemDetailViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel.effects, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) { ItemDetailEffect.NavigateBack -> onNavigateBack() }
            }
        }
    }
    ItemDetailScreen(state = state, onAction = viewModel::onAction)
}

// ItemDetailScreen.kt
@Composable
fun ItemDetailScreen(
    state: ItemDetailUiState,
    onAction: (ItemDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) { /* Scaffold + LoadingState / ErrorState / konten (LocationBadge, WarehouseMap) */ }
```

---

## 6. Test

| File | Wajib menguji | Alat |
| ---- | ------------- | ---- |
| `<Nama>ViewModelTest` (`app/src/test`) | State awal; sukses; setiap `DomainError` yang relevan diubah ke `UiText`/`fieldErrors`; setiap `Action`; `Effect` yang dikirim | JUnit4, `MainDispatcherRule` (`StandardTestDispatcher`), Turbine, use case **asli** + `Fake<Objek>Repository` dari `testFixtures` `:domain`. ViewModel yang memakai `toRoute()` diberi `@RunWith(RobolectricTestRunner::class)` dan `SavedStateHandle(mapOf("<arg>" to nilai))` |
| `<Nama>ScreenTest` (`app/src/androidTest`) | Render setiap keadaan (memuat/kosong/error/konten) dengan memanggil `<Nama>Screen` langsung dan state statis; klik memanggil `onAction` yang tepat | `createComposeRule()`, `onNodeWithTag(<Nama>TestTags.X)` |
| Use case baru (`domain/src/test`) | Logika selain sekadar meneruskan panggilan | JUnit4, fake repository |
| Repository/mapper baru (`data/src/test`) | Mapping DTO, `ErrorMapper` untuk 400/401/403/404/409/500/IOException | `MockWebServer` |

Fake repository punya properti yang bisa diatur, misalnya `var itemResult: DomainResult<Item>`, dan mencatat panggilan untuk assert. MockK tidak dipakai untuk kelas yang kita tulis sendiri.
