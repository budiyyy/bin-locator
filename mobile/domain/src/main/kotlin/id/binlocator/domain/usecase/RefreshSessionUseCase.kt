package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.User
import id.binlocator.domain.repository.AuthRepository
import id.binlocator.domain.repository.SessionRepository
import javax.inject.Inject

/** Memperbarui data user tersimpan dari `GET /auth/me` (mis. peran berubah). 401 ditangani global. */
class RefreshSessionUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionRepository: SessionRepository,
) {
    suspend operator fun invoke(): DomainResult<User> {
        val result = authRepository.me()
        if (result is DomainResult.Success) sessionRepository.updateUser(result.value)
        return result
    }
}
