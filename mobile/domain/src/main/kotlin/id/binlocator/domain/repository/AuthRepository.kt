package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Session
import id.binlocator.domain.model.User

/** Endpoint auth (`/auth/login`, `/auth/logout`, `/auth/me`). Penyimpanan sesi lokal ada di [SessionRepository]. */
interface AuthRepository {
    suspend fun login(username: String, password: String): DomainResult<Session>
    suspend fun logout(): DomainResult<Unit>
    suspend fun me(): DomainResult<User>
}
