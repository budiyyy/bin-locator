package id.binlocator.domain.usecase

import id.binlocator.domain.repository.AuthRepository
import id.binlocator.domain.repository.SessionRepository
import javax.inject.Inject

/** Menghapus sesi di server lalu di HP. Sesi lokal tetap dihapus walau server gagal dihubungi. */
class LogoutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionRepository: SessionRepository,
) {
    suspend operator fun invoke() {
        authRepository.logout()
        sessionRepository.clear()
    }
}
