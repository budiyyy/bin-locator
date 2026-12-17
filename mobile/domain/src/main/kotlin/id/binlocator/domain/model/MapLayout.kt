package id.binlocator.domain.model

/** Seluruh denah gudang (`GET /map`). */
data class MapLayout(
    val cols: Int,
    val rows: Int,
    val zones: List<MapZone>,
) {
    fun findRackAt(x: Int, y: Int): Pair<MapZone, MapRack>? =
        zones.firstNotNullOfOrNull { z -> z.racks.firstOrNull { it.x == x && it.y == y }?.let { z to it } }

    companion object {
        val EMPTY = MapLayout(cols = 0, rows = 0, zones = emptyList())
    }
}

data class MapZone(
    val id: Long,
    val code: String,
    val name: String,
    val area: GridArea,
    val racks: List<MapRack>,
)

data class MapRack(val id: Long, val code: String, val x: Int, val y: Int)
