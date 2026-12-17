package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.NewUser
import id.binlocator.domain.model.User
import id.binlocator.domain.model.UserUpdate

/** Tidak ada hapus: akun hanya dinonaktifkan (erd.md §2.1). */
interface UserRepository {
    suspend fun list(isActive: Boolean? = null): DomainResult<List<User>>
    suspend fun create(user: NewUser): DomainResult<User>
    suspend fun update(id: Long, update: UserUpdate): DomainResult<User>
}
