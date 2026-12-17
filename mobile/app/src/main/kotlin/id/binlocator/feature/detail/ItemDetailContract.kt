package id.binlocator.feature.detail

import id.binlocator.domain.model.Item
import id.binlocator.domain.model.MapLayout
import id.binlocator.ui.text.UiText

data class ItemDetailUiState(
    val isLoading: Boolean = true,
    val item: Item? = null,
    val error: UiText? = null,
    /** 404: barang sudah tidak ada; tampilkan pesan + tombol kembali (AC-F4-05). */
    val isNotFound: Boolean = false,
    val isMapLoading: Boolean = false,
    val map: MapLayout? = null,
    val mapError: UiText? = null,
)

sealed interface ItemDetailAction {
    data object RetryClicked : ItemDetailAction
    data object RetryMapClicked : ItemDetailAction
    data object BackClicked : ItemDetailAction
}

sealed interface ItemDetailEffect {
    data object NavigateBack : ItemDetailEffect
}
