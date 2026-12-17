package id.binlocator.feature.login

import id.binlocator.ui.text.UiText

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: UiText? = null,
) {
    /** Tombol Masuk aktif hanya bila kedua field terisi dan tidak sedang mengirim (AC-F1-06). */
    val canSubmit: Boolean get() = username.isNotBlank() && password.isNotEmpty() && !isSubmitting
}

/** Input dari pengguna — dinamai sebagai peristiwa lampau. */
sealed interface LoginAction {
    data class UsernameChanged(val value: String) : LoginAction
    data class PasswordChanged(val value: String) : LoginAction
    data object PasswordVisibilityToggled : LoginAction
    data object SubmitClicked : LoginAction
}

/**
 * Tidak ada effect: setelah login berhasil sesi tersimpan, lalu navigasi global (AppRoot)
 * membuka layar Cari dan membuang Login dari back stack.
 */
sealed interface LoginEffect
