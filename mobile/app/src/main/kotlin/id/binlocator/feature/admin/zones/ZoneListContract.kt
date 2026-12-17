package id.binlocator.feature.admin.zones

import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.model.Zone
import id.binlocator.ui.text.UiText

data class ZoneListUiState(
    val isLoading: Boolean = true,
    val zones: List<Zone> = emptyList(),
    val map: MapLayout? = null,
    val error: UiText? = null,
)

sealed interface ZoneListAction {
    data object RetryClicked : ZoneListAction
    data class ZoneClicked(val id: Long) : ZoneListAction
    data object AddClicked : ZoneListAction
}

sealed interface ZoneListEffect {
    /** [id] null = tambah zona. */
    data class NavigateToForm(val id: Long?) : ZoneListEffect
    data class ShowSnackbar(val message: UiText) : ZoneListEffect
}
