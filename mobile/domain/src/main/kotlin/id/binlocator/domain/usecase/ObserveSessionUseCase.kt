package id.binlocator.domain.usecase

import id.binlocator.domain.model.Clock
import id.binlocator.domain.model.SessionState
import id.binlocator.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Keadaan sesi untuk navigasi global. Sesi yang `expires_at`-nya sudah lewat dianggap berakhir,
 * sama seperti sesi yang dihapus karena 401.
 */
class ObserveSessionUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<SessionState> = sessionRepository.observe()
        .map { snapshot ->
            val session = snapshot.session
            when {
                session == null -> SessionState.LoggedOut(expired = snapshot.expired)
                session.expiresAt.isAfter(clock.now()) -> SessionState.LoggedIn(session.user)
                else -> SessionState.LoggedOut(expired = true)
            }
        }
        .distinctUntilChanged()
}
