package id.binlocator.feature.admin.userform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.NewUser
import id.binlocator.domain.model.SessionState
import id.binlocator.domain.model.UserUpdate
import id.binlocator.domain.usecase.GetUserUseCase
import id.binlocator.domain.usecase.ObserveSessionUseCase
import id.binlocator.domain.usecase.SaveUserUseCase
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.fieldErrors
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UserFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getUser: GetUserUseCase,
    private val saveUser: SaveUserUseCase,
    private val observeSession: ObserveSessionUseCase,
) : ViewModel() {

    private val userId: Long? = savedStateHandle.toRoute<UserFormDestination>().userId.takeIf { it != UserFormDestination.NEW }

    private val _uiState = MutableStateFlow(UserFormUiState(userId = userId, isLoading = userId != null))
    val uiState: StateFlow<UserFormUiState> = _uiState.asStateFlow()

    private val _effects = Channel<UserFormEffect>(Channel.BUFFERED)
    val effects: Flow<UserFormEffect> = _effects.receiveAsFlow()

    init {
        if (userId != null) load()
    }

    fun onAction(action: UserFormAction) {
        when (action) {
            is UserFormAction.UsernameChanged -> edit(UserField.USERNAME) { it.copy(username = action.value.lowercase().trim()) }
            is UserFormAction.NameChanged -> edit(UserField.NAME) { it.copy(name = action.value) }
            is UserFormAction.PasswordChanged -> edit(UserField.PASSWORD) { it.copy(password = action.value) }
            UserFormAction.PasswordVisibilityToggled -> _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            is UserFormAction.RoleSelected -> if (!_uiState.value.isSelf) edit(UserField.ROLE) { it.copy(role = action.role) }
            is UserFormAction.ActiveToggled -> when {
                _uiState.value.isSelf -> Unit
                // Menonaktifkan akun didahului konfirmasi (ui-checklist §7).
                !action.active -> _uiState.update { it.copy(showDeactivateDialog = true) }
                else -> edit(null) { it.copy(isActive = true) }
            }
            UserFormAction.DeactivateConfirmed -> edit(null) { it.copy(isActive = false, showDeactivateDialog = false) }
            UserFormAction.DeactivateDismissed -> _uiState.update { it.copy(showDeactivateDialog = false) }
            UserFormAction.SaveClicked -> save()
            UserFormAction.BackClicked -> if (_uiState.value.isDirty) {
                _uiState.update { it.copy(showDiscardDialog = true) }
            } else {
                _effects.trySend(UserFormEffect.NavigateBack)
            }
            UserFormAction.DiscardConfirmed -> {
                _uiState.update { it.copy(showDiscardDialog = false) }
                _effects.trySend(UserFormEffect.NavigateBack)
            }
            UserFormAction.DiscardDismissed -> _uiState.update { it.copy(showDiscardDialog = false) }
            UserFormAction.RetryClicked -> load()
        }
    }

    private fun edit(field: UserField?, transform: (UserFormUiState) -> UserFormUiState) {
        _uiState.update { s -> transform(s).copy(isDirty = true, fieldErrors = if (field != null) s.fieldErrors - field else s.fieldErrors) }
    }

    private fun load() {
        val id = userId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            val currentUserId = (observeSession().first() as? SessionState.LoggedIn)?.user?.id
            when (val result = getUser(id)) {
                is DomainResult.Success -> _uiState.update {
                    val user = result.value
                    it.copy(
                        isLoading = false,
                        username = user.username,
                        name = user.name,
                        role = user.role,
                        isActive = user.isActive,
                        isSelf = user.id == currentUserId,
                        savedName = user.name,
                    )
                }
                is DomainResult.Failure -> _uiState.update { it.copy(isLoading = false, loadError = result.error.toUiText()) }
            }
        }
    }

    private fun validate(s: UserFormUiState): Map<UserField, UiText> = buildMap {
        if (!s.isEdit) {
            when {
                s.username.isBlank() -> put(UserField.USERNAME, UiText.Res(R.string.error_required))
                !s.username.matches(USERNAME_PATTERN) -> put(UserField.USERNAME, UiText.Res(R.string.error_username_format))
            }
        }
        when {
            s.name.isBlank() -> put(UserField.NAME, UiText.Res(R.string.error_required))
            s.name.trim().length > 100 -> put(UserField.NAME, UiText.Res(R.string.error_max_length, listOf(100)))
        }
        // Saat ubah, password kosong = tidak diganti.
        val passwordRequired = !s.isEdit || s.password.isNotEmpty()
        if (passwordRequired && s.password.length !in 8..72) put(UserField.PASSWORD, UiText.Res(R.string.error_password_length))
    }

    private fun save() {
        val s = _uiState.value
        if (s.isSubmitting) return
        val errors = validate(s)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            val result = if (userId == null) {
                saveUser(NewUser(username = s.username, name = s.name, password = s.password, role = s.role))
            } else {
                saveUser(userId, UserUpdate(name = s.name, role = s.role, isActive = s.isActive, password = s.password.ifEmpty { null }))
            }
            when (result) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, isDirty = false) }
                    _effects.send(UserFormEffect.NavigateBackWithMessage(R.string.user_form_saved))
                }
                is DomainResult.Failure -> onFailure(result.error)
            }
        }
    }

    /** DUPLICATE → field Username; LAST_ADMIN / SELF_CHANGE → pesan server di Snackbar. */
    private fun onFailure(error: DomainError) {
        val fields = error.fieldErrors(SERVER_FIELDS).toMutableMap()
        if (error is DomainError.Conflict && error.code == "DUPLICATE" && fields.isEmpty()) {
            fields[UserField.USERNAME] = error.toUiText()
        }
        _uiState.update { it.copy(isSubmitting = false, fieldErrors = fields) }
        _effects.trySend(UserFormEffect.ShowSnackbar(error.toUiText()))
    }

    private companion object {
        val USERNAME_PATTERN = Regex("^[a-z0-9._-]{3,30}$")
        val SERVER_FIELDS = mapOf(
            "username" to UserField.USERNAME,
            "name" to UserField.NAME,
            "password" to UserField.PASSWORD,
            "role" to UserField.ROLE,
        )
    }
}
