package id.binlocator.feature.admin.zoneform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.ZoneDraft
import id.binlocator.domain.usecase.DeleteZoneUseCase
import id.binlocator.domain.usecase.GetMapUseCase
import id.binlocator.domain.usecase.GetZoneUseCase
import id.binlocator.domain.usecase.ListRacksUseCase
import id.binlocator.domain.usecase.SaveZoneUseCase
import id.binlocator.ui.navigation.NavResultKeys
import id.binlocator.ui.navigation.consumeResults
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.fieldErrors
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ZoneFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getZone: GetZoneUseCase,
    private val listRacks: ListRacksUseCase,
    private val getMap: GetMapUseCase,
    private val saveZone: SaveZoneUseCase,
    private val deleteZone: DeleteZoneUseCase,
) : ViewModel() {

    private val zoneId: Long? = savedStateHandle.toRoute<ZoneFormDestination>().zoneId.takeIf { it != ZoneFormDestination.NEW }

    private val _uiState = MutableStateFlow(ZoneFormUiState(zoneId = zoneId))
    val uiState: StateFlow<ZoneFormUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ZoneFormEffect>(Channel.BUFFERED)
    val effects: Flow<ZoneFormEffect> = _effects.receiveAsFlow()

    init {
        load()
        // Pesan dari form rak ("Rak disimpan"/"Rak dihapus") → Snackbar + muat ulang rak & denah.
        savedStateHandle.consumeResults<Int>(NavResultKeys.MESSAGE)
            .onEach {
                _effects.send(ZoneFormEffect.ShowSnackbar(UiText.Res(it)))
                load(fields = false)
            }
            .launchIn(viewModelScope)
    }

    fun onAction(action: ZoneFormAction) {
        when (action) {
            is ZoneFormAction.CodeChanged -> edit(ZoneField.CODE) { it.copy(code = action.value.uppercase().take(5)) }
            is ZoneFormAction.NameChanged -> edit(ZoneField.NAME) { it.copy(name = action.value) }
            is ZoneFormAction.XChanged -> edit(ZoneField.X) { it.copy(x = action.value.digits()) }
            is ZoneFormAction.YChanged -> edit(ZoneField.Y) { it.copy(y = action.value.digits()) }
            is ZoneFormAction.WidthChanged -> edit(ZoneField.WIDTH) { it.copy(width = action.value.digits()) }
            is ZoneFormAction.HeightChanged -> edit(ZoneField.HEIGHT) { it.copy(height = action.value.digits()) }
            ZoneFormAction.SaveClicked -> save()
            ZoneFormAction.DeleteClicked -> _uiState.update { it.copy(showDeleteDialog = true) }
            ZoneFormAction.DeleteDismissed -> _uiState.update { it.copy(showDeleteDialog = false) }
            ZoneFormAction.DeleteConfirmed -> delete()
            ZoneFormAction.BackClicked -> if (_uiState.value.isDirty) {
                _uiState.update { it.copy(showDiscardDialog = true) }
            } else {
                _effects.trySend(ZoneFormEffect.NavigateBack)
            }
            ZoneFormAction.DiscardConfirmed -> {
                _uiState.update { it.copy(showDiscardDialog = false) }
                _effects.trySend(ZoneFormEffect.NavigateBack)
            }
            ZoneFormAction.DiscardDismissed -> _uiState.update { it.copy(showDiscardDialog = false) }
            ZoneFormAction.MessageDismissed -> _uiState.update { it.copy(blockingMessage = null) }
            ZoneFormAction.RetryClicked -> load()
            is ZoneFormAction.RackClicked -> zoneId?.let { _effects.trySend(ZoneFormEffect.NavigateToRackForm(action.rackId, it)) }
            ZoneFormAction.AddRackClicked -> zoneId?.let { _effects.trySend(ZoneFormEffect.NavigateToRackForm(null, it)) }
        }
    }

    private fun String.digits() = filter(Char::isDigit).take(3)

    private fun edit(field: ZoneField, transform: (ZoneFormUiState) -> ZoneFormUiState) {
        _uiState.update { transform(it).copy(isDirty = true, fieldErrors = it.fieldErrors - field) }
    }

    /** @param fields false = hanya muat ulang rak & denah (input yang sedang diedit tidak ditimpa). */
    private fun load(fields: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.map == null, loadError = null) }
            val mapResult = getMap()
            if (zoneId == null) {
                _uiState.update {
                    when (mapResult) {
                        is DomainResult.Success -> it.copy(isLoading = false, map = mapResult.value)
                        is DomainResult.Failure -> it.copy(isLoading = false, loadError = mapResult.error.toUiText())
                    }
                }
                return@launch
            }
            val zoneResult = getZone(zoneId)
            val racksResult = listRacks(zoneId)
            val failure = listOf(mapResult, zoneResult, racksResult).filterIsInstance<DomainResult.Failure>().firstOrNull()
            if (failure != null) {
                _uiState.update { it.copy(isLoading = false, loadError = failure.error.toUiText()) }
                return@launch
            }
            val zone = (zoneResult as DomainResult.Success).value
            _uiState.update { s ->
                val base = s.copy(
                    isLoading = false,
                    map = (mapResult as DomainResult.Success).value,
                    racks = (racksResult as DomainResult.Success).value,
                    savedCode = zone.code,
                    savedName = zone.name,
                )
                if (fields && !s.isDirty) {
                    base.copy(
                        code = zone.code,
                        name = zone.name,
                        x = zone.area.x.toString(),
                        y = zone.area.y.toString(),
                        width = zone.area.width.toString(),
                        height = zone.area.height.toString(),
                    )
                } else {
                    base
                }
            }
        }
    }

    private fun validate(s: ZoneFormUiState): Map<ZoneField, UiText> = buildMap {
        val required = UiText.Res(R.string.error_required)
        when {
            s.code.isBlank() -> put(ZoneField.CODE, required)
            !s.code.trim().matches(CODE_PATTERN) -> put(ZoneField.CODE, UiText.Res(R.string.error_code_format))
        }
        when {
            s.name.isBlank() -> put(ZoneField.NAME, required)
            s.name.trim().length > 100 -> put(ZoneField.NAME, UiText.Res(R.string.error_max_length, listOf(100)))
        }
        val gx = s.x.toIntOrNull()
        val gy = s.y.toIntOrNull()
        if (gx == null || gx !in 0..199) put(ZoneField.X, UiText.Res(R.string.error_grid_range))
        if (gy == null || gy !in 0..199) put(ZoneField.Y, UiText.Res(R.string.error_grid_range))
        val w = s.width.toIntOrNull()
        val h = s.height.toIntOrNull()
        if (w == null || w !in 1..200 || (gx != null && gx + w > 200)) put(ZoneField.WIDTH, UiText.Res(R.string.error_size_range))
        if (h == null || h !in 1..200 || (gy != null && gy + h > 200)) put(ZoneField.HEIGHT, UiText.Res(R.string.error_size_range))
    }

    private fun save() {
        val s = _uiState.value
        if (s.isSubmitting) return
        val errors = validate(s)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }
        val draft = ZoneDraft(s.code, s.name, GridArea(s.x.toInt(), s.y.toInt(), s.width.toInt(), s.height.toInt()))
        _uiState.update { it.copy(isSubmitting = true, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            when (val result = saveZone(zoneId, draft)) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, isDirty = false) }
                    _effects.send(ZoneFormEffect.NavigateBackWithMessage(R.string.zone_form_saved))
                }
                is DomainResult.Failure -> onFailure(result.error)
            }
        }
    }

    private fun delete() {
        val id = zoneId ?: return
        _uiState.update { it.copy(showDeleteDialog = false, isSubmitting = true) }
        viewModelScope.launch {
            when (val result = deleteZone(id)) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, isDirty = false) }
                    _effects.send(ZoneFormEffect.NavigateBackWithMessage(R.string.zone_form_deleted))
                }
                is DomainResult.Failure -> onFailure(result.error)
            }
        }
    }

    private fun onFailure(error: DomainError) {
        val fields = error.fieldErrors(SERVER_FIELDS)
        if (error is DomainError.Conflict && error.code == "IN_USE") {
            _uiState.update { it.copy(isSubmitting = false, blockingMessage = error.toUiText()) }
        } else {
            _uiState.update { it.copy(isSubmitting = false, fieldErrors = fields) }
            _effects.trySend(ZoneFormEffect.ShowSnackbar(error.toUiText()))
        }
    }

    private companion object {
        val CODE_PATTERN = Regex("^[A-Z0-9]{1,5}$")
        val SERVER_FIELDS = mapOf(
            "code" to ZoneField.CODE,
            "name" to ZoneField.NAME,
            "grid_x" to ZoneField.X,
            "grid_y" to ZoneField.Y,
            "grid_w" to ZoneField.WIDTH,
            "grid_h" to ZoneField.HEIGHT,
        )
    }
}
