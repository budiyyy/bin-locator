package id.binlocator.domain.model

import java.time.Instant

/** Sesi login yang disimpan di HP. Token hanya dikirim sekali oleh server saat login. */
data class Session(
    val token: String,
    val expiresAt: Instant,
    val user: User,
)

/** Isi penyimpanan sesi. [expired] true bila sesi terakhir dihapus karena server membalas 401. */
data class SessionSnapshot(
    val session: Session?,
    val expired: Boolean = false,
)

/** Keadaan sesi untuk navigasi global (ObserveSessionUseCase). */
sealed interface SessionState {
    data object Loading : SessionState
    data class LoggedIn(val user: User) : SessionState
    data class LoggedOut(val expired: Boolean = false) : SessionState
}
