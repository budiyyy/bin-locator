package id.binlocator.feature.admin.zones

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.usecase.GetMapUseCase
import id.binlocator.domain.usecase.ListZonesUseCase
import id.binlocator.ui.navigation.NavResultKeys
import id.binlocator.ui.navigation.consumeResults
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.async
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
class ZoneListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val listZones: ListZonesUseCase,
    private val getMap: GetMapUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ZoneListUiState())
    val uiState: StateFlow<ZoneListUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ZoneListEffect>(Channel.BUFFERED)
    val effects: Flow<ZoneListEffect> = _effects.receiveAsFlow()

    init {
        load()
        savedStateHandle.consumeResults<Int>(NavResultKeys.MESSAGE)
            .onEach {
                _effects.send(ZoneListEffect.ShowSnackbar(UiText.Res(it)))
                load()
            }
            .launchIn(viewModelScope)
    }

    fun onAction(action: ZoneListAction) {
        when (action) {
            ZoneListAction.RetryClicked -> load()
            is ZoneListAction.ZoneClicked -> _effects.trySend(ZoneListEffect.NavigateToForm(action.id))
            ZoneListAction.AddClicked -> _effects.trySend(ZoneListEffect.NavigateToForm(null))
        }
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val zones = async { listZones() }
            val map = async { getMap() }
            when (val z = zones.await()) {
                is DomainResult.Success -> _uiState.update { it.copy(isLoading = false, zones = z.value) }
                is DomainResult.Failure -> _uiState.update { it.copy(isLoading = false, error = z.error.toUiText()) }
            }
            (map.await() as? DomainResult.Success)?.let { m -> _uiState.update { it.copy(map = m.value) } }
        }
    }
}
