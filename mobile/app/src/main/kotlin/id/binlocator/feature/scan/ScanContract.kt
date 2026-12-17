package id.binlocator.feature.scan

import id.binlocator.ui.text.UiText

enum class CameraPermission { Unknown, Granted, Denied, PermanentlyDenied }

data class ScanUiState(
    val permission: CameraPermission = CameraPermission.Unknown,
    val isTorchOn: Boolean = false,
    /** Barcode yang sedang/sudah diproses; selama tidak null, analisis kamera berhenti. */
    val scannedBarcode: String? = null,
    val isLookingUp: Boolean = false,
    /** 404: "Barang dengan barcode … tidak ditemukan" + tombol Scan lagi / Cari manual. */
    val notFound: UiText? = null,
    /** Error lain (jaringan, server) + tombol Coba lagi. */
    val error: UiText? = null,
    /** Mode isi barcode untuk form barang: hasil dikembalikan, tidak membuka Detail. */
    val pickOnly: Boolean = false,
) {
    val isAnalyzing: Boolean get() = permission == CameraPermission.Granted && scannedBarcode == null
}

sealed interface ScanAction {
    data class PermissionResult(val granted: Boolean, val permanentlyDenied: Boolean = false) : ScanAction
    data object RequestPermissionClicked : ScanAction
    data object OpenSettingsClicked : ScanAction
    data class BarcodeDetected(val value: String) : ScanAction
    data object TorchToggled : ScanAction
    data object ScanAgainClicked : ScanAction
    data object RetryClicked : ScanAction
    data object SearchManuallyClicked : ScanAction
    data object CloseClicked : ScanAction
}

sealed interface ScanEffect {
    data class NavigateToDetail(val id: Long) : ScanEffect
    data class ReturnBarcode(val barcode: String) : ScanEffect
    data object NavigateBack : ScanEffect
    data object Vibrate : ScanEffect
    data object RequestPermission : ScanEffect
    data object OpenAppSettings : ScanEffect
}
