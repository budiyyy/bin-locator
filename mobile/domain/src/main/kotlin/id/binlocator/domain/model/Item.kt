package id.binlocator.domain.model

/** Barang beserta satu lokasi picking-nya (api-contract.md §2.5 `Item`). */
data class Item(
    val id: Long,
    val sku: String,
    val name: String,
    val barcode: String,
    val location: Location,
)

/** Data barang yang dikirim saat tambah/ubah (api-contract.md §6 `POST /items`). */
data class ItemDraft(
    val sku: String,
    val name: String,
    val barcode: String,
    val rackId: Long,
    val level: Int,
)

/** Filter daftar barang admin (`GET /items`). */
data class ItemFilter(
    val query: String = "",
    val zoneId: Long? = null,
    val rackId: Long? = null,
)

/** Satu halaman data berpaginasi. */
data class Page<T>(
    val items: List<T>,
    val page: Int,
    val perPage: Int,
    val total: Int,
) {
    val hasMore: Boolean get() = page * perPage < total
}
