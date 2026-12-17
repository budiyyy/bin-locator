package id.binlocator.feature.admin.users

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.usecase.ListUsersUseCase
import id.binlocator.ui.navigation.NavResultKeys
import id.binlocator.ui.navigation.consumeResults
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UserListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val listUsers: ListUsersUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserListUiState())
    val uiState: StateFlow<UserListUiState> = _uiState.asStateFlow()

    private val _effects = Channel<UserListEffect>(Channel.BUFFERED)
    val effects: Flow<UserListEffect> = _effects.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        load()
        savedStateHandle.consumeResults<Int>(NavResultKeys.MESSAGE)
            .onEach {
                _effects.send(UserListEffect.ShowSnackbar(UiText.Res(it)))
                load()
            }
            .launchIn(viewModelScope)
    }

    fun onAction(action: UserListAction) {
        when (action) {
            is UserListAction.FilterSelected -> {
                _uiState.update { it.copy(filter = action.filter) }
                load()
            }
            UserListAction.RetryClicked -> load()
            is UserListAction.UserClicked -> _effects.trySend(UserListEffect.NavigateToForm(action.id))
            UserListAction.AddClicked -> _effects.trySend(UserListEffect.NavigateToForm(null))
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = listUsers(_uiState.value.filter.isActive)) {
                is DomainResult.Success -> _uiState.update { it.copy(isLoading = false, users = result.value) }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, users = emptyList(), error = result.error.toUiText())
                }
            }
        }
    }
}
