package id.binlocator.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `Zone` admin (api-contract.md §7). */
@Serializable
data class ZoneDto(
    @SerialName("id") val id: Long,
    @SerialName("code") val code: String,
    @SerialName("name") val name: String,
    @SerialName("grid_x") val gridX: Int,
    @SerialName("grid_y") val gridY: Int,
    @SerialName("grid_w") val gridW: Int,
    @SerialName("grid_h") val gridH: Int,
    @SerialName("rack_count") val rackCount: Int = 0,
)

@Serializable
data class ZoneRequestDto(
    @SerialName("code") val code: String,
    @SerialName("name") val name: String,
    @SerialName("grid_x") val gridX: Int,
    @SerialName("grid_y") val gridY: Int,
    @SerialName("grid_w") val gridW: Int,
    @SerialName("grid_h") val gridH: Int,
)
