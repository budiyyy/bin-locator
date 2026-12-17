package id.binlocator.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ZoneRefDto(
    @SerialName("id") val id: Long,
    @SerialName("code") val code: String,
    @SerialName("name") val name: String,
)

@Serializable
data class RackRefDto(
    @SerialName("id") val id: Long,
    @SerialName("code") val code: String,
)

/** `Location` (api-contract.md §2.5). */
@Serializable
data class LocationDto(
    @SerialName("code") val code: String,
    @SerialName("zone") val zone: ZoneRefDto,
    @SerialName("rack") val rack: RackRefDto,
    @SerialName("level") val level: Int,
)

/** `Item` (api-contract.md §2.5); `score` hanya ada di hasil pencarian. */
@Serializable
data class ItemDto(
    @SerialName("id") val id: Long,
    @SerialName("sku") val sku: String,
    @SerialName("name") val name: String,
    @SerialName("barcode") val barcode: String,
    @SerialName("location") val location: LocationDto,
    @SerialName("score") val score: Int? = null,
)

/** Body `POST /items` dan `PUT /items/{id}`. */
@Serializable
data class ItemRequestDto(
    @SerialName("sku") val sku: String,
    @SerialName("name") val name: String,
    @SerialName("barcode") val barcode: String,
    @SerialName("rack_id") val rackId: Long,
    @SerialName("level") val level: Int,
)

@Serializable
data class PageMetaDto(
    @SerialName("page") val page: Int,
    @SerialName("per_page") val perPage: Int,
    @SerialName("total") val total: Int,
)

/** Daftar berpaginasi: {"data": [...], "meta": {...}} (api-contract.md §2.3). */
@Serializable
data class PagedResponse<T>(
    @SerialName("data") val data: List<T>,
    @SerialName("meta") val meta: PageMetaDto,
)
