package id.binlocator.domain.model

data class ZoneRef(val id: Long, val code: String, val name: String)

data class RackRef(val id: Long, val code: String)

/** Lokasi picking: zona – rak – level, contoh `A-03-2` (erd.md §1). */
data class Location(
    val zone: ZoneRef,
    val rack: RackRef,
    val level: Int,
) {
    /** Kode lokasi; nol di depan kode rak tetap dipertahankan. */
    val code: String get() = "${zone.code}-${rack.code}-$level"
}
