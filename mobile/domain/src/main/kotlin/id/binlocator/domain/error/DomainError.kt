package id.binlocator.domain.error

/**
 * Error yang boleh sampai ke ViewModel. Dibuat oleh ErrorMapper di :data (conventions.md §2.4).
 * [message] berasal dari server (Bahasa Indonesia) dan boleh ditampilkan apa adanya.
 */
sealed interface DomainError {
    val message: String?

    /** Tidak ada koneksi / timeout. */
    data object Network : DomainError {
        override val message: String? = null
    }

    /** 401 UNAUTHENTICATED: sesi berakhir. Ditangani global, bukan per layar. */
    data object Unauthenticated : DomainError {
        override val message: String? = null
    }

    /** 403 FORBIDDEN / ACCOUNT_INACTIVE. */
    data class Forbidden(override val message: String) : DomainError

    /** 404 NOT_FOUND. */
    data class NotFound(override val message: String) : DomainError

    /** 400 VALIDATION_ERROR, dan 401 INVALID_CREDENTIALS (input login salah). */
    data class Validation(
        override val message: String,
        val fields: Map<String, String> = emptyMap(),
    ) : DomainError

    /** 409 DUPLICATE / IN_USE / GRID_CONFLICT / LAST_ADMIN / SELF_CHANGE. */
    data class Conflict(
        val code: String,
        override val message: String,
        val fields: Map<String, String> = emptyMap(),
    ) : DomainError

    /** 429, 5xx, atau respons yang tidak bisa dibaca. */
    data class Server(override val message: String?) : DomainError
}
