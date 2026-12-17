package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.User
import id.binlocator.domain.repository.AuthRepository
import id.binlocator.domain.repository.SessionRepository
import javax.inject.Inject

/** Validasi input kosong, login ke server, lalu simpan sesi (tech.md §4.2). */
class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionRepository: SessionRepository,
) {
    suspend operator fun invoke(username: String, password: String): DomainResult<User> {
        val trimmed = username.trim()
        if (trimmed.isEmpty() || password.isEmpty()) {
            val fields = buildMap {
                if (trimmed.isEmpty()) put("username", "Username wajib diisi")
                if (password.isEmpty()) put("password", "Password wajib diisi")
            }
            return DomainResult.Failure(DomainError.Validation("Data tidak valid", fields))
        }
        return when (val result = authRepository.login(trimmed, password)) {
            is DomainResult.Success -> {
                sessionRepository.save(result.value)
                DomainResult.Success(result.value.user)
            }
            is DomainResult.Failure -> result
        }
    }
}
