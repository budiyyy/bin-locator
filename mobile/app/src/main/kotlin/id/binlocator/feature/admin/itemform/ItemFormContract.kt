package id.binlocator.feature.admin.itemform

import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.Zone
import id.binlocator.ui.text.UiText

enum class ItemField { SKU, NAME, BARCODE, ZONE, RACK, LEVEL }

data class ItemFormUiState(
    val isEdit: Boolean = false,
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    val sku: String = "",
    val name: String = "",
    val barcode: String = "",
    val zoneId: Long? = null,
    val rackId: Long? = null,
    val level: String = "",
    val zones: List<Zone> = emptyList(),
    val racks: List<Rack> = emptyList(),
    val fieldErrors: Map<ItemField, UiText> = emptyMap(),
    val isSubmitting: Boolean = false,
    val isDirty: Boolean = false,
    /** Nama tersimpan, untuk dialog hapus. */
    val savedName: String = "",
    val showDeleteDialog: Boolean = false,
    val showDiscardDialog: Boolean = false,
) {
    val racksInZone: List<Rack> get() = racks.filter { it.zone.id == zoneId }
    val selectedZone: Zone? get() = zones.firstOrNull { it.id == zoneId }
    val selectedRack: Rack? get() = racks.firstOrNull { it.id == rackId }

    /** Pratinjau kode lokasi `A-03-2`, null bila belum lengkap. */
    val locationPreview: String?
        get() {
            val zone = selectedZone ?: return null
            val rack = selectedRack ?: return null
            val lvl = level.toIntOrNull()?.takeIf { it in 1..99 } ?: return null
            return "${zone.code}-${rack.code}-$lvl"
        }
}

sealed interface ItemFormAction {
    data class SkuChanged(val value: String) : ItemFormAction
    data class NameChanged(val value: String) : ItemFormAction
    data class BarcodeChanged(val value: String) : ItemFormAction
    data class ZoneSelected(val zoneId: Long) : ItemFormAction
    data class RackSelected(val rackId: Long) : ItemFormAction
    data class LevelChanged(val value: String) : ItemFormAction
    data object ScanBarcodeClicked : ItemFormAction
    data object SaveClicked : ItemFormAction
    data object DeleteClicked : ItemFormAction
    data object DeleteConfirmed : ItemFormAction
    data object DeleteDismissed : ItemFormAction
    data object BackClicked : ItemFormAction
    data object DiscardConfirmed : ItemFormAction
    data object DiscardDismissed : ItemFormAction
    data object RetryClicked : ItemFormAction
}

sealed interface ItemFormEffect {
    data object NavigateBack : ItemFormEffect
    /** Kembali ke daftar dan tampilkan Snackbar di sana. */
    data class NavigateBackWithMessage(val messageRes: Int) : ItemFormEffect
    data object NavigateToScan : ItemFormEffect
    data class ShowSnackbar(val message: UiText) : ItemFormEffect
}
