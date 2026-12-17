package id.binlocator.domain.model

/** Rak (api-contract.md §8 `Rack`). Satu rak menempati tepat satu sel grid. */
data class Rack(
    val id: Long,
    val zone: ZoneRef,
    val code: String,
    val x: Int,
    val y: Int,
    val itemCount: Int = 0,
)

data class RackDraft(
    val zoneId: Long,
    val code: String,
    val x: Int,
    val y: Int,
)
