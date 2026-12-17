package id.binlocator.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `Rack` admin (api-contract.md §8). */
@Serializable
data class RackDto(
    @SerialName("id") val id: Long,
    @SerialName("zone") val zone: ZoneRefDto,
    @SerialName("code") val code: String,
    @SerialName("grid_x") val gridX: Int,
    @SerialName("grid_y") val gridY: Int,
    @SerialName("item_count") val itemCount: Int = 0,
)

@Serializable
data class RackRequestDto(
    @SerialName("zone_id") val zoneId: Long,
    @SerialName("code") val code: String,
    @SerialName("grid_x") val gridX: Int,
    @SerialName("grid_y") val gridY: Int,
)
