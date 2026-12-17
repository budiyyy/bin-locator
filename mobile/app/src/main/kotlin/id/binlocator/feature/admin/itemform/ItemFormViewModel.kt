package id.binlocator.feature.admin.itemform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.usecase.DeleteItemUseCase
import id.binlocator.domain.usecase.GetItemUseCase
import id.binlocator.domain.usecase.ListRacksUseCase
import id.binlocator.domain.usecase.ListZonesUseCase
import id.binlocator.domain.usecase.SaveItemUseCase
import id.binlocator.ui.navigation.NavResultKeys
import id.binlocator.ui.navigation.consumeResults
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.fieldErrors
import id.binlocator.ui.text.toUiText
import kotlinx.coroutines.async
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
class ItemFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getItem: GetItemUseCase,
    private val listZones: ListZonesUseCase,
    private val listRacks: ListRacksUseCase,
    private val saveItem: SaveItemUseCase,
    private val deleteItem: DeleteItemUseCase,
) : ViewModel() {

    private val itemId: Long? = savedStateHandle.toRoute<ItemFormDestination>().itemId.takeIf { it != ItemFormDestination.NEW }

    private val _uiState = MutableStateFlow(ItemFormUiState(isEdit = itemId != null))
    val uiState: StateFlow<ItemFormUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ItemFormEffect>(Channel.BUFFERED)
    val effects: Flow<ItemFormEffect> = _effects.receiveAsFlow()

    init {
        load()
        savedStateHandle.consumeResults<String>(NavResultKeys.BARCODE)
            .onEach { barcode -> edit { it.copy(barcode = barcode, fieldErrors = it.fieldErrors - ItemField.BARCODE) } }
            .launchIn(viewModelScope)
    }

    fun onAction(action: ItemFormAction) {
        when (action) {
            is ItemFormAction.SkuChanged -> edit { it.copy(sku = action.value, fieldErrors = it.fieldErrors - ItemField.SKU) }
            is ItemFormAction.NameChanged -> edit { it.copy(name = action.value, fieldErrors = it.fieldErrors - ItemField.NAME) }
            is ItemFormAction.BarcodeChanged -> edit { it.copy(barcode = action.value, fieldErrors = it.fieldErrors - ItemField.BARCODE) }
            is ItemFormAction.ZoneSelected -> edit { s ->
                val keepRack = s.racks.any { it.id == s.rackId && it.zone.id == action.zoneId }
                s.copy(
                    zoneId = action.zoneId,
                    rackId = s.rackId.takeIf { keepRack },
                    fieldErrors = s.fieldErrors - ItemField.ZONE - ItemField.RACK,
                )
            }
            is ItemFormAction.RackSelected -> edit { it.copy(rackId = action.rackId, fieldErrors = it.fieldErrors - ItemField.RACK) }
            is ItemFormAction.LevelChanged -> edit {
                it.copy(level = action.value.filter(Char::isDigit).take(2), fieldErrors = it.fieldErrors - ItemField.LEVEL)
            }
            ItemFormAction.ScanBarcodeClicked -> _effects.trySend(ItemFormEffect.NavigateToScan)
            ItemFormAction.SaveClicked -> save()
            ItemFormAction.DeleteClicked -> _uiState.update { it.copy(showDeleteDialog = true) }
            ItemFormAction.DeleteDismissed -> _uiState.update { it.copy(showDeleteDialog = false) }
            ItemFormAction.DeleteConfirmed -> delete()
            ItemFormAction.BackClicked -> if (_uiState.value.isDirty) {
                _uiState.update { it.copy(showDiscardDialog = true) }
            } else {
                _effects.trySend(ItemFormEffect.NavigateBack)
            }
            ItemFormAction.DiscardConfirmed -> {
                _uiState.update { it.copy(showDiscardDialog = false) }
                _effects.trySend(ItemFormEffect.NavigateBack)
            }
            ItemFormAction.DiscardDismissed -> _uiState.update { it.copy(showDiscardDialog = false) }
            ItemFormAction.RetryClicked -> load()
        }
    }

    private fun edit(transform: (ItemFormUiState) -> ItemFormUiState) {
        _uiState.update { transform(it).copy(isDirty = true) }
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            val zones = async { listZones() }
            val racks = async { listRacks() }
            val item = itemId?.let { id -> async { getItem(id) } }

            val zonesResult = zones.await()
            val racksResult = racks.await()
            val itemResult = item?.await()
            val failure = listOfNotNull(zonesResult, racksResult, itemResult).filterIsInstance<DomainResult.Failure>().firstOrNull()
            if (failure != null) {
                _uiState.update { it.copy(isLoading = false, loadError = failure.error.toUiText()) }
                return@launch
            }
            _uiState.update { s ->
                var next = s.copy(
                    isLoading = false,
                    zones = (zonesResult as DomainResult.Success).value,
                    racks = (racksResult as DomainResult.Success).value,
                )
                if (itemResult is DomainResult.Success && !s.isDirty) {
                    val it = itemResult.value
                    next = next.copy(
                        sku = it.sku,
                        name = it.name,
                        barcode = it.barcode,
                        zoneId = it.location.zone.id,
                        rackId = it.location.rack.id,
                        level = it.location.level.toString(),
                        savedName = it.name,
                    )
                }
                next
            }
        }
    }

    private fun validate(s: ItemFormUiState): Map<ItemField, UiText> = buildMap {
        fun text(field: ItemField, value: String, max: Int, noSpaces: Boolean) {
            when {
                value.isBlank() -> put(field, UiText.Res(R.string.error_required))
                noSpaces && value.trim().any(Char::isWhitespace) -> put(field, UiText.Res(R.string.error_no_spaces))
                value.trim().length > max -> put(field, UiText.Res(R.string.error_max_length, listOf(max)))
            }
        }
        text(ItemField.SKU, s.sku, max = 50, noSpaces = true)
        text(ItemField.NAME, s.name, max = 200, noSpaces = false)
        text(ItemField.BARCODE, s.barcode, max = 64, noSpaces = true)
        if (s.zoneId == null) put(ItemField.ZONE, UiText.Res(R.string.error_required))
        if (s.rackId == null) put(ItemField.RACK, UiText.Res(R.string.error_required))
        if (s.level.toIntOrNull() !in 1..99) put(ItemField.LEVEL, UiText.Res(R.string.error_level_range))
    }

    private fun save() {
        val s = _uiState.value
        if (s.isSubmitting) return
        val errors = validate(s)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }
        val draft = ItemDraft(sku = s.sku, name = s.name, barcode = s.barcode, rackId = s.rackId!!, level = s.level.toInt())
        _uiState.update { it.copy(isSubmitting = true, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            when (val result = saveItem(itemId, draft)) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, isDirty = false) }
                    _effects.send(ItemFormEffect.NavigateBackWithMessage(R.string.item_form_saved))
                }
                is DomainResult.Failure -> onFailure(result.error)
            }
        }
    }

    private fun delete() {
        val id = itemId ?: return
        _uiState.update { it.copy(showDeleteDialog = false, isSubmitting = true) }
        viewModelScope.launch {
            when (val result = deleteItem(id)) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, isDirty = false) }
                    _effects.send(ItemFormEffect.NavigateBackWithMessage(R.string.item_form_deleted))
                }
                is DomainResult.Failure -> onFailure(result.error)
            }
        }
    }

    /** 400/409 dengan `fields` → di bawah input; pesan server → Snackbar (ui-checklist §0). */
    private fun onFailure(error: DomainError) {
        val fields = error.fieldErrors(SERVER_FIELDS)
        _uiState.update { it.copy(isSubmitting = false, fieldErrors = fields) }
        _effects.trySend(ItemFormEffect.ShowSnackbar(error.toUiText()))
    }

    private companion object {
        val SERVER_FIELDS = mapOf(
            "sku" to ItemField.SKU,
            "name" to ItemField.NAME,
            "barcode" to ItemField.BARCODE,
            "rack_id" to ItemField.RACK,
            "level" to ItemField.LEVEL,
        )
    }
}
