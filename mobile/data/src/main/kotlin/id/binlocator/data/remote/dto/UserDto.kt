package id.binlocator.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `User` (api-contract.md §2.5). */
@Serializable
data class UserDto(
    @SerialName("id") val id: Long,
    @SerialName("username") val username: String,
    @SerialName("name") val name: String,
    @SerialName("role") val role: String,
    @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class UserCreateRequestDto(
    @SerialName("username") val username: String,
    @SerialName("name") val name: String,
    @SerialName("password") val password: String,
    @SerialName("role") val role: String,
)

/** `password` null = tidak diganti; selalu dikirim (PUT mengganti seluruh field). */
@Serializable
data class UserUpdateRequestDto(
    @SerialName("name") val name: String,
    @SerialName("role") val role: String,
    @SerialName("is_active") val isActive: Boolean,
    @SerialName("password") val password: String?,
)
