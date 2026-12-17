package id.binlocator.feature.scan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.usecase.GetItemByBarcodeUseCase
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ScanViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getItemByBarcode: GetItemByBarcodeUseCase,
) : ViewModel() {

    private val pickOnly = savedStateHandle.toRoute<ScanDestination>().pickOnly

    private val _uiState = MutableStateFlow(ScanUiState(pickOnly = pickOnly))
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ScanEffect>(Channel.BUFFERED)
    val effects: Flow<ScanEffect> = _effects.receiveAsFlow()

    fun onAction(action: ScanAction) {
        when (action) {
            is ScanAction.PermissionResult -> _uiState.update {
                it.copy(
                    permission = when {
                        action.granted -> CameraPermission.Granted
                        action.permanentlyDenied -> CameraPermission.PermanentlyDenied
                        else -> CameraPermission.Denied
                    },
                )
            }
            ScanAction.RequestPermissionClicked -> _effects.trySend(ScanEffect.RequestPermission)
            ScanAction.OpenSettingsClicked -> _effects.trySend(ScanEffect.OpenAppSettings)
            is ScanAction.BarcodeDetected -> onBarcode(action.value)
            ScanAction.TorchToggled -> _uiState.update { it.copy(isTorchOn = !it.isTorchOn) }
            ScanAction.ScanAgainClicked -> _uiState.update {
                it.copy(scannedBarcode = null, isLookingUp = false, notFound = null, error = null)
            }
            ScanAction.RetryClicked -> _uiState.value.scannedBarcode?.let(::lookUp)
            ScanAction.SearchManuallyClicked, ScanAction.CloseClicked -> _effects.trySend(ScanEffect.NavigateBack)
        }
    }

    /** Barcode pertama menghentikan analisis; deteksi berikutnya diabaikan (AC-F3-06). */
    private fun onBarcode(raw: String) {
        if (_uiState.value.scannedBarcode != null) return
        val barcode = raw.trim()
        if (barcode.isEmpty()) return
        _uiState.update { it.copy(scannedBarcode = barcode) }
        _effects.trySend(ScanEffect.Vibrate)
        if (pickOnly) {
            _effects.trySend(ScanEffect.ReturnBarcode(barcode))
        } else {
            lookUp(barcode)
        }
    }

    private fun lookUp(barcode: String) {
        _uiState.update { it.copy(isLookingUp = true, notFound = null, error = null) }
        viewModelScope.launch {
            when (val result = getItemByBarcode(barcode)) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isLookingUp = false) }
                    _effects.send(ScanEffect.NavigateToDetail(result.value.id))
                }
                is DomainResult.Failure -> _uiState.update {
                    if (result.error is DomainError.NotFound) {
                        it.copy(isLookingUp = false, notFound = result.error.toUiText())
                    } else {
                        it.copy(isLookingUp = false, error = result.error.toUiText())
                    }
                }
            }
        }
    }
}
