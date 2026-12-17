package id.binlocator.feature.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.usecase.LoginUseCase
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val login: LoginUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onAction(action: LoginAction) {
        when (action) {
            is LoginAction.UsernameChanged -> _uiState.update { it.copy(username = action.value, error = null) }
            is LoginAction.PasswordChanged -> _uiState.update { it.copy(password = action.value, error = null) }
            LoginAction.PasswordVisibilityToggled -> _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            LoginAction.SubmitClicked -> submit()
        }
    }

    private fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        _uiState.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            when (val result = login(state.username, state.password)) {
                // Navigasi ke Cari dilakukan AppRoot saat sesi berubah menjadi LoggedIn.
                is DomainResult.Success -> _uiState.update { it.copy(isSubmitting = false) }
                // INVALID_CREDENTIALS, ACCOUNT_INACTIVE, RATE_LIMITED: pesan dari server; password dikosongkan.
                is DomainResult.Failure -> _uiState.update {
                    it.copy(isSubmitting = false, password = "", error = result.error.toUiText())
                }
            }
        }
    }
}
