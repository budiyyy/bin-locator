package id.binlocator.domain.repository

import id.binlocator.domain.model.Session
import id.binlocator.domain.model.SessionSnapshot
import id.binlocator.domain.model.User
import kotlinx.coroutines.flow.Flow

/** Penyimpanan sesi di HP (token + user). */
interface SessionRepository {
    fun observe(): Flow<SessionSnapshot>
    suspend fun save(session: Session)
    suspend fun updateUser(user: User)

    /** Menghapus sesi. [expired] = true bila dihapus karena 401 (ditampilkan "Sesi berakhir"). */
    suspend fun clear(expired: Boolean = false)
}
