package id.binlocator.domain.repository

import id.binlocator.domain.model.Session
import id.binlocator.domain.model.SessionSnapshot
import id.binlocator.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Fake penyimpanan sesi di memori. */
class FakeSessionRepository(initial: Session? = null) : SessionRepository {
    val state = MutableStateFlow(SessionSnapshot(initial))

    override fun observe(): Flow<SessionSnapshot> = state

    override suspend fun save(session: Session) {
        state.value = SessionSnapshot(session)
    }

    override suspend fun updateUser(user: User) {
        val current = state.value.session ?: return
        state.value = SessionSnapshot(current.copy(user = user))
    }

    override suspend fun clear(expired: Boolean) {
        state.value = SessionSnapshot(null, expired)
    }
}
