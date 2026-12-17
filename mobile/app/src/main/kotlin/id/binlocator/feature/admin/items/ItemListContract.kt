package id.binlocator.feature.admin.items

import id.binlocator.domain.model.Item
import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.Zone
import id.binlocator.ui.text.UiText

data class ItemListUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val items: List<Item> = emptyList(),
    val page: Int = 0,
    val hasMore: Boolean = false,
    val error: UiText? = null,
    val query: String = "",
    val zones: List<Zone> = emptyList(),
    val racks: List<Rack> = emptyList(),
    val zoneId: Long? = null,
    val rackId: Long? = null,
) {
    val isFiltered: Boolean get() = query.isNotBlank() || zoneId != null || rackId != null
    val racksInZone: List<Rack> get() = racks.filter { zoneId == null || it.zone.id == zoneId }
}

sealed interface ItemListAction {
    data class QueryChanged(val query: String) : ItemListAction
    data class ZoneSelected(val zoneId: Long?) : ItemListAction
    data class RackSelected(val rackId: Long?) : ItemListAction
    data object EndReached : ItemListAction
    data object RetryClicked : ItemListAction
    data class ItemClicked(val id: Long) : ItemListAction
    data object AddClicked : ItemListAction
}

sealed interface ItemListEffect {
    /** [id] null = tambah barang baru. */
    data class NavigateToForm(val id: Long?) : ItemListEffect
    data class ShowSnackbar(val message: UiText) : ItemListEffect
}
