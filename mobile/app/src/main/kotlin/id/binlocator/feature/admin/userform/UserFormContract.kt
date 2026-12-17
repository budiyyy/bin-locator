package id.binlocator.feature.admin.userform

import id.binlocator.domain.model.Role
import id.binlocator.ui.text.UiText

enum class UserField { USERNAME, NAME, PASSWORD, ROLE }

data class UserFormUiState(
    val userId: Long? = null,
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    val username: String = "",
    val name: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val role: Role = Role.PICKER,
    val isActive: Boolean = true,
    /** Akun yang diedit adalah akun admin yang sedang login: peran & status dikunci. */
    val isSelf: Boolean = false,
    val savedName: String = "",
    val fieldErrors: Map<UserField, UiText> = emptyMap(),
    val isSubmitting: Boolean = false,
    val isDirty: Boolean = false,
    val showDeactivateDialog: Boolean = false,
    val showDiscardDialog: Boolean = false,
) {
    val isEdit: Boolean get() = userId != null
}

sealed interface UserFormAction {
    data class UsernameChanged(val value: String) : UserFormAction
    data class NameChanged(val value: String) : UserFormAction
    data class PasswordChanged(val value: String) : UserFormAction
    data object PasswordVisibilityToggled : UserFormAction
    data class RoleSelected(val role: Role) : UserFormAction
    data class ActiveToggled(val active: Boolean) : UserFormAction
    data object DeactivateConfirmed : UserFormAction
    data object DeactivateDismissed : UserFormAction
    data object SaveClicked : UserFormAction
    data object BackClicked : UserFormAction
    data object DiscardConfirmed : UserFormAction
    data object DiscardDismissed : UserFormAction
    data object RetryClicked : UserFormAction
}

sealed interface UserFormEffect {
    data object NavigateBack : UserFormEffect
    data class NavigateBackWithMessage(val messageRes: Int) : UserFormEffect
    data class ShowSnackbar(val message: UiText) : UserFormEffect
}
