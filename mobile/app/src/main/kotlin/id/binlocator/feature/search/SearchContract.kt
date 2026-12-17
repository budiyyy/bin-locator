package id.binlocator.feature.search

import id.binlocator.domain.model.Item
import id.binlocator.domain.model.User
import id.binlocator.ui.text.UiText

data class SearchUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val results: List<Item> = emptyList(),
    /** Query (sudah di-trim) yang hasilnya sedang ditampilkan; null bila belum ada pencarian. */
    val searchedQuery: String? = null,
    val error: UiText? = null,
    val user: User? = null,
) {
    val showHint: Boolean get() = query.isBlank()
    val showNotFound: Boolean
        get() = !showHint && !isLoading && error == null && searchedQuery != null && results.isEmpty()
}

sealed interface SearchAction {
    data class QueryChanged(val query: String) : SearchAction
    data object ClearClicked : SearchAction
    data class ItemClicked(val id: Long) : SearchAction
    data object ScanClicked : SearchAction
    data object RetryClicked : SearchAction
    data object LogoutConfirmed : SearchAction
}

sealed interface SearchEffect {
    data class NavigateToDetail(val id: Long) : SearchEffect
    data object NavigateToScan : SearchEffect
}
