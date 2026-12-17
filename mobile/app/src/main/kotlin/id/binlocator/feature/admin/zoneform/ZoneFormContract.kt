package id.binlocator.feature.admin.zoneform

import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.model.Rack
import id.binlocator.ui.text.UiText

enum class ZoneField { CODE, NAME, X, Y, WIDTH, HEIGHT }

data class ZoneFormUiState(
    val zoneId: Long? = null,
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    val code: String = "",
    val name: String = "",
    val x: String = "",
    val y: String = "",
    val width: String = "",
    val height: String = "",
    val map: MapLayout? = null,
    val racks: List<Rack> = emptyList(),
    val fieldErrors: Map<ZoneField, UiText> = emptyMap(),
    val isSubmitting: Boolean = false,
    val isDirty: Boolean = false,
    val savedCode: String = "",
    val savedName: String = "",
    val showDeleteDialog: Boolean = false,
    val showDiscardDialog: Boolean = false,
    /** Penolakan dari server yang perlu dibaca (409 IN_USE), ditampilkan sebagai dialog. */
    val blockingMessage: UiText? = null,
) {
    val isEdit: Boolean get() = zoneId != null

    /** Area dari input, null bila belum valid (untuk pratinjau). */
    val area: GridArea?
        get() {
            val gx = x.toIntOrNull() ?: return null
            val gy = y.toIntOrNull() ?: return null
            val w = width.toIntOrNull()?.takeIf { it >= 1 } ?: return null
            val h = height.toIntOrNull()?.takeIf { it >= 1 } ?: return null
            return GridArea(gx, gy, w, h)
        }

    /** Kode zona lain yang bertumpuk dengan area yang sedang diedit. */
    val overlappingZoneCodes: List<String>
        get() {
            val a = area ?: return emptyList()
            return map?.zones.orEmpty().filter { it.id != zoneId && it.area.overlaps(a) }.map { it.code }
        }
}

sealed interface ZoneFormAction {
    data class CodeChanged(val value: String) : ZoneFormAction
    data class NameChanged(val value: String) : ZoneFormAction
    data class XChanged(val value: String) : ZoneFormAction
    data class YChanged(val value: String) : ZoneFormAction
    data class WidthChanged(val value: String) : ZoneFormAction
    data class HeightChanged(val value: String) : ZoneFormAction
    data object SaveClicked : ZoneFormAction
    data object DeleteClicked : ZoneFormAction
    data object DeleteConfirmed : ZoneFormAction
    data object DeleteDismissed : ZoneFormAction
    data object BackClicked : ZoneFormAction
    data object DiscardConfirmed : ZoneFormAction
    data object DiscardDismissed : ZoneFormAction
    data object MessageDismissed : ZoneFormAction
    data object RetryClicked : ZoneFormAction
    data class RackClicked(val rackId: Long) : ZoneFormAction
    data object AddRackClicked : ZoneFormAction
}

sealed interface ZoneFormEffect {
    data object NavigateBack : ZoneFormEffect
    data class NavigateBackWithMessage(val messageRes: Int) : ZoneFormEffect
    /** [rackId] null = tambah rak di zona [zoneId]. */
    data class NavigateToRackForm(val rackId: Long?, val zoneId: Long) : ZoneFormEffect
    data class ShowSnackbar(val message: UiText) : ZoneFormEffect
}
