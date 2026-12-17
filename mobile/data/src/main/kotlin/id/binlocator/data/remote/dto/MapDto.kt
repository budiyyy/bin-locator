package id.binlocator.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET /map` (api-contract.md §5). */
@Serializable
data class MapDto(
    @SerialName("grid") val grid: GridSizeDto,
    @SerialName("zones") val zones: List<MapZoneDto>,
)

@Serializable
data class GridSizeDto(
    @SerialName("cols") val cols: Int,
    @SerialName("rows") val rows: Int,
)

@Serializable
data class MapZoneDto(
    @SerialName("id") val id: Long,
    @SerialName("code") val code: String,
    @SerialName("name") val name: String,
    @SerialName("grid_x") val gridX: Int,
    @SerialName("grid_y") val gridY: Int,
    @SerialName("grid_w") val gridW: Int,
    @SerialName("grid_h") val gridH: Int,
    @SerialName("racks") val racks: List<MapRackDto> = emptyList(),
)

@Serializable
data class MapRackDto(
    @SerialName("id") val id: Long,
    @SerialName("code") val code: String,
    @SerialName("grid_x") val gridX: Int,
    @SerialName("grid_y") val gridY: Int,
)
