package id.binlocator.domain.model

enum class Role { PICKER, ADMIN }

/** Pengguna (api-contract.md §2.5 `User`). Password tidak pernah ada di model ini. */
data class User(
    val id: Long,
    val username: String,
    val name: String,
    val role: Role,
    val isActive: Boolean = true,
)

/** Data akun baru (`POST /users`). */
data class NewUser(
    val username: String,
    val name: String,
    val password: String,
    val role: Role,
)

/** Perubahan akun (`PUT /users/{id}`). [password] null berarti tidak diganti. */
data class UserUpdate(
    val name: String,
    val role: Role,
    val isActive: Boolean,
    val password: String?,
)
