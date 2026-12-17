package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.User
import id.binlocator.domain.repository.UserRepository
import javax.inject.Inject

/** API tidak punya `GET /users/{id}`, jadi user dicari dari daftar. */
class GetUserUseCase @Inject constructor(
    private val repository: UserRepository,
) {
    suspend operator fun invoke(id: Long): DomainResult<User> = when (val r = repository.list()) {
        is DomainResult.Success -> r.value.firstOrNull { it.id == id }
            ?.let { DomainResult.Success(it) }
            ?: DomainResult.Failure(DomainError.NotFound("Pengguna tidak ditemukan"))
        is DomainResult.Failure -> r
    }
}
