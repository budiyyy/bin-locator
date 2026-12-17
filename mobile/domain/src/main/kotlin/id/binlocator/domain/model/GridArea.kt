package id.binlocator.domain.model

/** Area persegi di grid denah (dalam sel). */
data class GridArea(val x: Int, val y: Int, val width: Int, val height: Int) {

    val right: Int get() = x + width
    val bottom: Int get() = y + height

    fun contains(cellX: Int, cellY: Int): Boolean =
        cellX in x until right && cellY in y until bottom

    fun overlaps(other: GridArea): Boolean =
        x < other.right && other.x < right && y < other.bottom && other.y < bottom
}
