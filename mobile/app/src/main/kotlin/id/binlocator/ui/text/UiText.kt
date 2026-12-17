package id.binlocator.ui.text

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import id.binlocator.R
import id.binlocator.domain.error.DomainError

/** Teks untuk UI tanpa butuh Context di ViewModel. Di-resolve di composable dengan [asString]. */
sealed interface UiText {
    /** Teks apa adanya, mis. pesan dari server. */
    data class Dynamic(val value: String) : UiText

    /** Teks dari strings.xml. */
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Dynamic -> value
    is UiText.Res -> stringResource(id, *args.toTypedArray())
}

/** Mengubah error domain menjadi teks untuk pengguna (conventions.md §2.4). */
fun DomainError.toUiText(): UiText = when (this) {
    DomainError.Network -> UiText.Res(R.string.error_network)
    DomainError.Unauthenticated -> UiText.Res(R.string.error_session_expired)
    else -> message?.takeIf { it.isNotBlank() }?.let { UiText.Dynamic(it) }
        ?: UiText.Res(R.string.error_unknown)
}

/** Resolve di luar komposisi (mis. pesan Snackbar di Route). */
fun UiText.resolve(context: android.content.Context): String = when (this) {
    is UiText.Dynamic -> value
    is UiText.Res -> context.getString(id, *args.toTypedArray())
}
