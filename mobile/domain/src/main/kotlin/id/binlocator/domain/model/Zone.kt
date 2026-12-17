package id.binlocator.domain.model

/** Zona (api-contract.md §7 `Zone`). */
data class Zone(
    val id: Long,
    val code: String,
    val name: String,
    val area: GridArea,
    val rackCount: Int = 0,
) {
    fun toRef(): ZoneRef = ZoneRef(id, code, name)
}

data class ZoneDraft(
    val code: String,
    val name: String,
    val area: GridArea,
)
