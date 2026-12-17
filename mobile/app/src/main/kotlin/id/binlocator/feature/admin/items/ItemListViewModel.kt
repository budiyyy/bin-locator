package id.binlocator.feature.admin.items

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.ItemFilter
import id.binlocator.domain.usecase.ListItemsUseCase
import id.binlocator.domain.usecase.ListRacksUseCase
import id.binlocator.domain.usecase.ListZonesUseCase
import id.binlocator.ui.navigation.NavResultKeys
import id.binlocator.ui.navigation.consumeResults
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class ItemListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val listItems: ListItemsUseCase,
    private val listZones: ListZonesUseCase,
    private val listRacks: ListRacksUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ItemListUiState())
    val uiState: StateFlow<ItemListUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ItemListEffect>(Channel.BUFFERED)
    val effects: Flow<ItemListEffect> = _effects.receiveAsFlow()

    private val query = MutableStateFlow("")
    private var loadJob: Job? = null

    init {
        loadFilters()
        reload()
        query.drop(1).debounce(DEBOUNCE_MS).distinctUntilChanged().onEach { reload() }.launchIn(viewModelScope)
        // Pesan dari form ("Barang disimpan"/"Barang dihapus") → Snackbar + muat ulang.
        savedStateHandle.consumeResults<Int>(NavResultKeys.MESSAGE)
            .onEach {
                _effects.send(ItemListEffect.ShowSnackbar(UiText.Res(it)))
                reload()
            }
            .launchIn(viewModelScope)
    }

    fun onAction(action: ItemListAction) {
        when (action) {
            is ItemListAction.QueryChanged -> {
                _uiState.update { it.copy(query = action.query) }
                query.value = action.query.trim()
            }
            is ItemListAction.ZoneSelected -> {
                _uiState.update { s ->
                    val rackStillValid = s.racks.any { it.id == s.rackId && (action.zoneId == null || it.zone.id == action.zoneId) }
                    s.copy(zoneId = action.zoneId, rackId = s.rackId.takeIf { rackStillValid })
                }
                reload()
            }
            is ItemListAction.RackSelected -> {
                _uiState.update { it.copy(rackId = action.rackId) }
                reload()
            }
            ItemListAction.EndReached -> loadMore()
            ItemListAction.RetryClicked -> {
                if (_uiState.value.zones.isEmpty()) loadFilters()
                if (_uiState.value.items.isEmpty()) reload() else loadMore()
            }
            is ItemListAction.ItemClicked -> _effects.trySend(ItemListEffect.NavigateToForm(action.id))
            ItemListAction.AddClicked -> _effects.trySend(ItemListEffect.NavigateToForm(null))
        }
    }

    private fun currentFilter() = _uiState.value.let { ItemFilter(query = it.query, zoneId = it.zoneId, rackId = it.rackId) }

    private fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = listItems(currentFilter(), page = 1)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isLoading = false, items = result.value.items, page = 1, hasMore = result.value.hasMore)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, items = emptyList(), page = 0, hasMore = false, error = result.error.toUiText())
                }
            }
        }
    }

    /** Halaman berikutnya dimuat saat daftar di-scroll ke bawah (AC-F6-01). */
    private fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, error = null) }
            when (val result = listItems(currentFilter(), page = state.page + 1)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        items = it.items + result.value.items,
                        page = result.value.page,
                        hasMore = result.value.hasMore,
                    )
                }
                is DomainResult.Failure -> _uiState.update { it.copy(isLoadingMore = false, error = result.error.toUiText()) }
            }
        }
    }

    private fun loadFilters() {
        viewModelScope.launch {
            (listZones() as? DomainResult.Success)?.let { r -> _uiState.update { it.copy(zones = r.value) } }
            (listRacks() as? DomainResult.Success)?.let { r -> _uiState.update { it.copy(racks = r.value) } }
        }
    }

    companion object {
        const val DEBOUNCE_MS = 300L
    }
}
