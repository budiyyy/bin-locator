package id.binlocator.data.repository

import id.binlocator.data.local.SessionDataStore
import id.binlocator.domain.model.Session
import id.binlocator.domain.model.SessionSnapshot
import id.binlocator.domain.model.User
import id.binlocator.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class SessionRepositoryImpl @Inject constructor(
    private val store: SessionDataStore,
) : SessionRepository {
    override fun observe(): Flow<SessionSnapshot> = store.observe()
    override suspend fun save(session: Session) = store.save(session)
    override suspend fun updateUser(user: User) = store.update { it.copy(user = user) }
    override suspend fun clear(expired: Boolean) = store.clear(expired)
}
