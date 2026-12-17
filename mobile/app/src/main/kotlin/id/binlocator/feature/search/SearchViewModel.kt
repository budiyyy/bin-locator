package id.binlocator.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.SessionState
import id.binlocator.domain.usecase.LogoutUseCase
import id.binlocator.domain.usecase.ObserveSessionUseCase
import id.binlocator.domain.usecase.SearchItemsUseCase
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchItems: SearchItemsUseCase,
    private val logout: LogoutUseCase,
    observeSession: ObserveSessionUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _effects = Channel<SearchEffect>(Channel.BUFFERED)
    val effects: Flow<SearchEffect> = _effects.receiveAsFlow()

    private val query = MutableStateFlow("")
    private val retry = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        observeSession()
            .onEach { session -> if (session is SessionState.LoggedIn) _uiState.update { it.copy(user = session.user) } }
            .launchIn(viewModelScope)

        // Debounce 250 ms → satu request untuk teks terakhir (AC-F2-01).
        query.debounce(DEBOUNCE_MS)
            .map { it.trim() }
            .distinctUntilChanged()
            .combine(retry.onStart { emit(Unit) }) { q, _ -> q }
            .flatMapLatest { q -> if (q.isEmpty()) flowOf(Step.Idle) else search(q) }
            .onEach(::reduce)
            .launchIn(viewModelScope)
    }

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.QueryChanged -> {
                _uiState.update { it.copy(query = action.query) }
                query.value = action.query
            }
            SearchAction.ClearClicked -> {
                _uiState.update { it.copy(query = "", results = emptyList(), searchedQuery = null, error = null, isLoading = false) }
                query.value = ""
            }
            is SearchAction.ItemClicked -> _effects.trySend(SearchEffect.NavigateToDetail(action.id))
            SearchAction.ScanClicked -> _effects.trySend(SearchEffect.NavigateToScan)
            SearchAction.RetryClicked -> retry.tryEmit(Unit)
            // AppRoot kembali ke Login saat sesi berubah menjadi LoggedOut.
            SearchAction.LogoutConfirmed -> viewModelScope.launch { logout() }
        }
    }

    private fun search(q: String): Flow<Step> = flow {
        emit(Step.Loading)
        emit(Step.Done(q, searchItems(q)))
    }

    private fun reduce(step: Step) {
        when (step) {
            Step.Idle -> _uiState.update { it.copy(isLoading = false, results = emptyList(), searchedQuery = null, error = null) }
            // Daftar lama tetap tampil selama memuat (AC-F2-11).
            Step.Loading -> _uiState.update { it.copy(isLoading = true, error = null) }
            is Step.Done -> when (val r = step.result) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isLoading = false, results = r.value, searchedQuery = step.query, error = null)
                }
                is DomainResult.Failure -> _uiState.update { it.copy(isLoading = false, error = r.error.toUiText()) }
            }
        }
    }

    private sealed interface Step {
        data object Idle : Step
        data object Loading : Step
        data class Done(val query: String, val result: DomainResult<List<Item>>) : Step
    }

    companion object {
        const val DEBOUNCE_MS = 250L
    }
}
