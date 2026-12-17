package id.binlocator.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.usecase.GetItemUseCase
import id.binlocator.domain.usecase.GetMapUseCase
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getItem: GetItemUseCase,
    private val getMap: GetMapUseCase,
) : ViewModel() {

    private val itemId = savedStateHandle.toRoute<ItemDetailDestination>().itemId

    private val _uiState = MutableStateFlow(ItemDetailUiState())
    val uiState: StateFlow<ItemDetailUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ItemDetailEffect>(Channel.BUFFERED)
    val effects: Flow<ItemDetailEffect> = _effects.receiveAsFlow()

    init {
        loadItem()
        loadMap()
    }

    fun onAction(action: ItemDetailAction) {
        when (action) {
            ItemDetailAction.RetryClicked -> {
                loadItem()
                if (_uiState.value.map == null) loadMap()
            }
            ItemDetailAction.RetryMapClicked -> loadMap()
            ItemDetailAction.BackClicked -> _effects.trySend(ItemDetailEffect.NavigateBack)
        }
    }

    private fun loadItem() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, isNotFound = false) }
            when (val result = getItem(itemId)) {
                is DomainResult.Success -> _uiState.update { it.copy(isLoading = false, item = result.value) }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = result.error.toUiText(),
                        isNotFound = result.error is DomainError.NotFound,
                    )
                }
            }
        }
    }

    /** Denah dimuat terpisah: bila gagal, kode lokasi tetap tampil (AC-F5-06). */
    private fun loadMap() {
        viewModelScope.launch {
            _uiState.update { it.copy(isMapLoading = true, mapError = null) }
            when (val result = getMap()) {
                is DomainResult.Success -> _uiState.update { it.copy(isMapLoading = false, map = result.value) }
                is DomainResult.Failure -> _uiState.update { it.copy(isMapLoading = false, mapError = result.error.toUiText()) }
            }
        }
    }
}
