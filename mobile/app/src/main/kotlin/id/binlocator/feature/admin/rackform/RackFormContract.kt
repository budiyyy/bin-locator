package id.binlocator.feature.admin.rackform

import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.model.Zone
import id.binlocator.ui.text.UiText

enum class RackField { ZONE, CODE, X, Y }

data class RackFormUiState(
    val rackId: Long? = null,
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    val zoneId: Long? = null,
    val code: String = "",
    val x: String = "",
    val y: String = "",
    val zones: List<Zone> = emptyList(),
    val map: MapLayout? = null,
    val fieldErrors: Map<RackField, UiText> = emptyMap(),
    val isSubmitting: Boolean = false,
    val isDirty: Boolean = false,
    /** Kode tersimpan, contoh `A-03` (judul & dialog hapus). */
    val savedCode: String = "",
    val showDeleteDialog: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val blockingMessage: UiText? = null,
) {
    val isEdit: Boolean get() = rackId != null
    val selectedZone: Zone? get() = zones.firstOrNull { it.id == zoneId }
    val selectedCell: Pair<Int, Int>?
        get() {
            val cx = x.toIntOrNull() ?: return null
            val cy = y.toIntOrNull() ?: return null
            return cx to cy
        }
}

sealed interface RackFormAction {
    data class ZoneSelected(val zoneId: Long) : RackFormAction
    data class CodeChanged(val value: String) : RackFormAction
    data class XChanged(val value: String) : RackFormAction
    data class YChanged(val value: String) : RackFormAction
    data class CellTapped(val x: Int, val y: Int) : RackFormAction
    data object SaveClicked : RackFormAction
    data object DeleteClicked : RackFormAction
    data object DeleteConfirmed : RackFormAction
    data object DeleteDismissed : RackFormAction
    data object BackClicked : RackFormAction
    data object DiscardConfirmed : RackFormAction
    data object DiscardDismissed : RackFormAction
    data object MessageDismissed : RackFormAction
    data object RetryClicked : RackFormAction
}

sealed interface RackFormEffect {
    data object NavigateBack : RackFormEffect
    data class NavigateBackWithMessage(val messageRes: Int) : RackFormEffect
    data class ShowSnackbar(val message: UiText) : RackFormEffect
}
