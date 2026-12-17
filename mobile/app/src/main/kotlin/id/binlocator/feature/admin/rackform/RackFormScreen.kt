package id.binlocator.feature.admin.rackform

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.ui.component.AppTextField
import id.binlocator.ui.component.ConfirmDialog
import id.binlocator.ui.component.DropdownField
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.LoadingState
import id.binlocator.ui.component.MessageDialog
import id.binlocator.ui.component.PrimaryBottomButton
import id.binlocator.ui.component.WarehouseMap
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object RackFormTestTags {
    const val ZONE = "rack_form:zone"
    const val CODE = "rack_form:code"
    const val X = "rack_form:x"
    const val Y = "rack_form:y"
    const val SAVE = "rack_form:save"
    const val DELETE = "rack_form:delete"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RackFormScreen(
    state: RackFormUiState,
    onAction: (RackFormAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    BackHandler(enabled = state.isDirty) { onAction(RackFormAction.BackClicked) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (state.isEdit) stringResource(R.string.rack_form_title_edit, state.savedCode)
                        else stringResource(R.string.rack_form_title_new),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onAction(RackFormAction.BackClicked) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    if (state.isEdit && !state.isLoading) {
                        IconButton(
                            onClick = { onAction(RackFormAction.DeleteClicked) },
                            enabled = !state.isSubmitting,
                            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag(RackFormTestTags.DELETE),
                        ) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete)) }
                    }
                },
            )
        },
        bottomBar = {
            if (!state.isLoading && state.loadError == null) {
                Surface(tonalElevation = Spacing.xs) {
                    PrimaryBottomButton(
                        text = stringResource(R.string.common_save),
                        onClick = { onAction(RackFormAction.SaveClicked) },
                        isLoading = state.isSubmitting,
                        modifier = Modifier.navigationBarsPadding().imePadding().padding(Spacing.lg).testTag(RackFormTestTags.SAVE),
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding)
        val loadError = state.loadError
        when {
            state.isLoading -> LoadingState(contentModifier)
            loadError != null -> ErrorState(loadError.asString(), { onAction(RackFormAction.RetryClicked) }, contentModifier)
            else -> FormContent(state, onAction, contentModifier)
        }
    }

    if (state.showDeleteDialog) {
        ConfirmDialog(
            title = stringResource(R.string.rack_form_delete_title),
            text = stringResource(R.string.rack_form_delete_text, state.savedCode),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { onAction(RackFormAction.DeleteConfirmed) },
            onDismiss = { onAction(RackFormAction.DeleteDismissed) },
            isDestructive = true,
        )
    }
    if (state.showDiscardDialog) {
        ConfirmDialog(
            title = stringResource(R.string.common_discard_title),
            text = stringResource(R.string.common_discard_text),
            confirmLabel = stringResource(R.string.common_discard_confirm),
            onConfirm = { onAction(RackFormAction.DiscardConfirmed) },
            onDismiss = { onAction(RackFormAction.DiscardDismissed) },
            isDestructive = true,
        )
    }
    state.blockingMessage?.let { message ->
        MessageDialog(
            title = stringResource(R.string.common_cannot_delete),
            text = message.asString(),
            onDismiss = { onAction(RackFormAction.MessageDismissed) },
        )
    }
}

@Composable
private fun FormContent(state: RackFormUiState, onAction: (RackFormAction) -> Unit, modifier: Modifier) {
    val errors = state.fieldErrors.mapValues { it.value.asString() }
    val number = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
    Column(
        modifier.imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        DropdownField(
            label = stringResource(R.string.rack_form_zone),
            options = state.zones,
            selected = state.selectedZone,
            optionLabel = { "${it.code} · ${it.name}" },
            onSelect = { onAction(RackFormAction.ZoneSelected(it.id)) },
            required = true,
            error = errors[RackField.ZONE],
            modifier = Modifier.testTag(RackFormTestTags.ZONE),
        )
        AppTextField(
            value = state.code,
            onValueChange = { onAction(RackFormAction.CodeChanged(it)) },
            label = stringResource(R.string.rack_form_code),
            required = true,
            error = errors[RackField.CODE],
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
            modifier = Modifier.testTag(RackFormTestTags.CODE),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppTextField(
                value = state.x, onValueChange = { onAction(RackFormAction.XChanged(it)) },
                label = stringResource(R.string.rack_form_x), required = true, error = errors[RackField.X],
                keyboardOptions = number, modifier = Modifier.weight(1f).testTag(RackFormTestTags.X),
            )
            AppTextField(
                value = state.y, onValueChange = { onAction(RackFormAction.YChanged(it)) },
                label = stringResource(R.string.rack_form_y), required = true, error = errors[RackField.Y],
                keyboardOptions = number.copy(imeAction = ImeAction.Done), modifier = Modifier.weight(1f).testTag(RackFormTestTags.Y),
            )
        }
        Text(
            stringResource(R.string.rack_form_pick_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.map?.let { map ->
            WarehouseMap(
                layout = map,
                selectableArea = state.selectedZone?.area,
                selectedCell = state.selectedCell,
                onCellClick = { cx, cy -> onAction(RackFormAction.CellTapped(cx, cy)) },
                maxHeight = 320.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private val previewState = RackFormUiState(
    rackId = 5,
    isLoading = false,
    zoneId = 1,
    code = "03",
    x = "2",
    y = "1",
    zones = PreviewData.zones,
    map = PreviewData.map,
    savedCode = "A-03",
)

@PreviewLightDark
@Composable
private fun RackFormContentPreview() = BinLocatorTheme(dynamicColor = false) {
    RackFormScreen(state = previewState, onAction = {})
}

@PreviewLightDark
@Composable
private fun RackFormDuplicatePreview() = BinLocatorTheme(dynamicColor = false) {
    RackFormScreen(
        state = previewState.copy(fieldErrors = mapOf(RackField.CODE to UiText.Dynamic("Kode rak 03 sudah ada di zona A"))),
        onAction = {},
    )
}

@PreviewLightDark
@Composable
private fun RackFormLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    RackFormScreen(state = RackFormUiState(isLoading = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun RackFormErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    RackFormScreen(state = RackFormUiState(isLoading = false, loadError = UiText.Dynamic("Rak tidak ditemukan")), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun RackFormLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    RackFormScreen(state = previewState, onAction = {})
}
