package id.binlocator.feature.admin.rackform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.RackDraft
import id.binlocator.domain.usecase.DeleteRackUseCase
import id.binlocator.domain.usecase.GetMapUseCase
import id.binlocator.domain.usecase.GetRackUseCase
import id.binlocator.domain.usecase.ListZonesUseCase
import id.binlocator.domain.usecase.SaveRackUseCase
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.fieldErrors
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
class RackFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getRack: GetRackUseCase,
    private val listZones: ListZonesUseCase,
    private val getMap: GetMapUseCase,
    private val saveRack: SaveRackUseCase,
    private val deleteRack: DeleteRackUseCase,
) : ViewModel() {

    private val args = savedStateHandle.toRoute<RackFormDestination>()
    private val rackId: Long? = args.rackId.takeIf { it != RackFormDestination.NEW }

    private val _uiState = MutableStateFlow(
        RackFormUiState(rackId = rackId, zoneId = args.zoneId.takeIf { it != RackFormDestination.NEW }),
    )
    val uiState: StateFlow<RackFormUiState> = _uiState.asStateFlow()

    private val _effects = Channel<RackFormEffect>(Channel.BUFFERED)
    val effects: Flow<RackFormEffect> = _effects.receiveAsFlow()

    init {
        load()
    }

    fun onAction(action: RackFormAction) {
        when (action) {
            is RackFormAction.ZoneSelected -> edit(RackField.ZONE) { it.copy(zoneId = action.zoneId) }
            is RackFormAction.CodeChanged -> edit(RackField.CODE) { it.copy(code = action.value.uppercase().take(10)) }
            is RackFormAction.XChanged -> edit(RackField.X) { it.copy(x = action.value.filter(Char::isDigit).take(3)) }
            is RackFormAction.YChanged -> edit(RackField.Y) { it.copy(y = action.value.filter(Char::isDigit).take(3)) }
            is RackFormAction.CellTapped -> onCellTapped(action.x, action.y)
            RackFormAction.SaveClicked -> save()
            RackFormAction.DeleteClicked -> _uiState.update { it.copy(showDeleteDialog = true) }
            RackFormAction.DeleteDismissed -> _uiState.update { it.copy(showDeleteDialog = false) }
            RackFormAction.DeleteConfirmed -> delete()
            RackFormAction.BackClicked -> if (_uiState.value.isDirty) {
                _uiState.update { it.copy(showDiscardDialog = true) }
            } else {
                _effects.trySend(RackFormEffect.NavigateBack)
            }
            RackFormAction.DiscardConfirmed -> {
                _uiState.update { it.copy(showDiscardDialog = false) }
                _effects.trySend(RackFormEffect.NavigateBack)
            }
            RackFormAction.DiscardDismissed -> _uiState.update { it.copy(showDiscardDialog = false) }
            RackFormAction.MessageDismissed -> _uiState.update { it.copy(blockingMessage = null) }
            RackFormAction.RetryClicked -> load()
        }
    }

    private fun edit(field: RackField, transform: (RackFormUiState) -> RackFormUiState) {
        _uiState.update { transform(it).copy(isDirty = true, fieldErrors = it.fieldErrors - field) }
    }

    /** Hanya sel di dalam zona terpilih yang bisa dipilih; sel yang terisi rak lain ditolak. */
    private fun onCellTapped(cx: Int, cy: Int) {
        val s = _uiState.value
        val zone = s.selectedZone ?: return
        if (!zone.area.contains(cx, cy)) {
            _effects.trySend(RackFormEffect.ShowSnackbar(UiText.Res(R.string.rack_form_cell_outside, listOf(zone.code))))
            return
        }
        val occupant = s.map?.findRackAt(cx, cy)
        if (occupant != null && occupant.second.id != rackId) {
            val label = "${occupant.first.code}-${occupant.second.code}"
            _effects.trySend(RackFormEffect.ShowSnackbar(UiText.Res(R.string.rack_form_cell_occupied, listOf(cx, cy, label))))
            return
        }
        _uiState.update {
            it.copy(x = cx.toString(), y = cy.toString(), isDirty = true, fieldErrors = it.fieldErrors - RackField.X - RackField.Y)
        }
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            val zonesResult = listZones()
            val mapResult = getMap()
            val rackResult = rackId?.let { getRack(it) }
            val failure = listOfNotNull(zonesResult, mapResult, rackResult).filterIsInstance<DomainResult.Failure>().firstOrNull()
            if (failure != null) {
                _uiState.update { it.copy(isLoading = false, loadError = failure.error.toUiText()) }
                return@launch
            }
            _uiState.update { s ->
                val base = s.copy(
                    isLoading = false,
                    zones = (zonesResult as DomainResult.Success).value,
                    map = (mapResult as DomainResult.Success).value,
                )
                val rack = (rackResult as? DomainResult.Success)?.value
                if (rack != null && !s.isDirty) {
                    base.copy(
                        zoneId = rack.zone.id,
                        code = rack.code,
                        x = rack.x.toString(),
                        y = rack.y.toString(),
                        savedCode = "${rack.zone.code}-${rack.code}",
                    )
                } else {
                    base
                }
            }
        }
    }

    private fun validate(s: RackFormUiState): Map<RackField, UiText> = buildMap {
        val zone = s.selectedZone
        if (zone == null) put(RackField.ZONE, UiText.Res(R.string.error_required))
        when {
            s.code.isBlank() -> put(RackField.CODE, UiText.Res(R.string.error_required))
            !s.code.trim().matches(CODE_PATTERN) -> put(RackField.CODE, UiText.Res(R.string.error_code_format))
        }
        val cx = s.x.toIntOrNull()
        val cy = s.y.toIntOrNull()
        if (cx == null || cx !in 0..199) put(RackField.X, UiText.Res(R.string.error_grid_range))
        if (cy == null || cy !in 0..199) put(RackField.Y, UiText.Res(R.string.error_grid_range))
        if (zone != null && cx != null && cy != null && !zone.area.contains(cx, cy)) {
            put(RackField.X, UiText.Res(R.string.rack_form_cell_outside, listOf(zone.code)))
        }
    }

    private fun save() {
        val s = _uiState.value
        if (s.isSubmitting) return
        val errors = validate(s)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }
        val draft = RackDraft(zoneId = s.zoneId!!, code = s.code, x = s.x.toInt(), y = s.y.toInt())
        _uiState.update { it.copy(isSubmitting = true, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            when (val result = saveRack(rackId, draft)) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, isDirty = false) }
                    _effects.send(RackFormEffect.NavigateBackWithMessage(R.string.rack_form_saved))
                }
                is DomainResult.Failure -> onFailure(result.error)
            }
        }
    }

    private fun delete() {
        val id = rackId ?: return
        _uiState.update { it.copy(showDeleteDialog = false, isSubmitting = true) }
        viewModelScope.launch {
            when (val result = deleteRack(id)) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, isDirty = false) }
                    _effects.send(RackFormEffect.NavigateBackWithMessage(R.string.rack_form_deleted))
                }
                is DomainResult.Failure -> onFailure(result.error)
            }
        }
    }

    private fun onFailure(error: DomainError) {
        if (error is DomainError.Conflict && error.code == "IN_USE") {
            _uiState.update { it.copy(isSubmitting = false, blockingMessage = error.toUiText()) }
            return
        }
        val fields = error.fieldErrors(SERVER_FIELDS).toMutableMap()
        // "Kode rak 03 sudah ada di zona A" ditampilkan di field Kode walau server tidak mengirim fields.
        if (error is DomainError.Conflict && error.code == "DUPLICATE" && fields.isEmpty()) {
            fields[RackField.CODE] = error.toUiText()
        }
        _uiState.update { it.copy(isSubmitting = false, fieldErrors = fields) }
        _effects.trySend(RackFormEffect.ShowSnackbar(error.toUiText()))
    }

    private companion object {
        val CODE_PATTERN = Regex("^[A-Z0-9]{1,10}$")
        val SERVER_FIELDS = mapOf(
            "zone_id" to RackField.ZONE,
            "code" to RackField.CODE,
            "grid_x" to RackField.X,
            "grid_y" to RackField.Y,
        )
    }
}
