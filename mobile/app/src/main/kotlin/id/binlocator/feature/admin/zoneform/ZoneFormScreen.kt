package id.binlocator.feature.admin.zoneform

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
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
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.LoadingState
import id.binlocator.ui.component.MessageDialog
import id.binlocator.ui.component.PrimaryBottomButton
import id.binlocator.ui.component.StatusLabel
import id.binlocator.ui.component.WarehouseMap
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object ZoneFormTestTags {
    const val CODE = "zone_form:code"
    const val NAME = "zone_form:name"
    const val X = "zone_form:x"
    const val Y = "zone_form:y"
    const val WIDTH = "zone_form:width"
    const val HEIGHT = "zone_form:height"
    const val OVERLAP = "zone_form:overlap"
    const val SAVE = "zone_form:save"
    const val DELETE = "zone_form:delete"
    const val ADD_RACK = "zone_form:add_rack"
    const val RACKS = "zone_form:racks"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZoneFormScreen(
    state: ZoneFormUiState,
    onAction: (ZoneFormAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    BackHandler(enabled = state.isDirty) { onAction(ZoneFormAction.BackClicked) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (state.isEdit) {
                            stringResource(R.string.zone_form_title_edit, state.savedCode)
                        } else {
                            stringResource(R.string.zone_form_title_new)
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onAction(ZoneFormAction.BackClicked) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    if (state.isEdit && !state.isLoading) {
                        IconButton(
                            onClick = { onAction(ZoneFormAction.DeleteClicked) },
                            enabled = !state.isSubmitting,
                            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag(ZoneFormTestTags.DELETE),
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
                        onClick = { onAction(ZoneFormAction.SaveClicked) },
                        isLoading = state.isSubmitting,
                        modifier = Modifier.navigationBarsPadding().imePadding().padding(Spacing.lg).testTag(ZoneFormTestTags.SAVE),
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
            loadError != null -> ErrorState(loadError.asString(), { onAction(ZoneFormAction.RetryClicked) }, contentModifier)
            else -> FormContent(state, onAction, contentModifier)
        }
    }

    if (state.showDeleteDialog) {
        ConfirmDialog(
            title = stringResource(R.string.zone_form_delete_title),
            text = stringResource(R.string.zone_form_delete_text, state.savedCode, state.savedName),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { onAction(ZoneFormAction.DeleteConfirmed) },
            onDismiss = { onAction(ZoneFormAction.DeleteDismissed) },
            isDestructive = true,
        )
    }
    if (state.showDiscardDialog) {
        ConfirmDialog(
            title = stringResource(R.string.common_discard_title),
            text = stringResource(R.string.common_discard_text),
            confirmLabel = stringResource(R.string.common_discard_confirm),
            onConfirm = { onAction(ZoneFormAction.DiscardConfirmed) },
            onDismiss = { onAction(ZoneFormAction.DiscardDismissed) },
            isDestructive = true,
        )
    }
    state.blockingMessage?.let { message ->
        MessageDialog(
            title = stringResource(R.string.common_cannot_delete),
            text = message.asString(),
            onDismiss = { onAction(ZoneFormAction.MessageDismissed) },
        )
    }
}

@Composable
private fun FormContent(state: ZoneFormUiState, onAction: (ZoneFormAction) -> Unit, modifier: Modifier) {
    val errors = state.fieldErrors.mapValues { it.value.asString() }
    val number = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
    Column(
        modifier.imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        AppTextField(
            value = state.code,
            onValueChange = { onAction(ZoneFormAction.CodeChanged(it)) },
            label = stringResource(R.string.zone_form_code),
            required = true,
            error = errors[ZoneField.CODE],
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
            modifier = Modifier.testTag(ZoneFormTestTags.CODE),
        )
        AppTextField(
            value = state.name,
            onValueChange = { onAction(ZoneFormAction.NameChanged(it)) },
            label = stringResource(R.string.zone_form_name),
            required = true,
            error = errors[ZoneField.NAME],
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            modifier = Modifier.testTag(ZoneFormTestTags.NAME),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppTextField(
                value = state.x, onValueChange = { onAction(ZoneFormAction.XChanged(it)) },
                label = stringResource(R.string.zone_form_x), required = true, error = errors[ZoneField.X],
                keyboardOptions = number, modifier = Modifier.weight(1f).testTag(ZoneFormTestTags.X),
            )
            AppTextField(
                value = state.y, onValueChange = { onAction(ZoneFormAction.YChanged(it)) },
                label = stringResource(R.string.zone_form_y), required = true, error = errors[ZoneField.Y],
                keyboardOptions = number, modifier = Modifier.weight(1f).testTag(ZoneFormTestTags.Y),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppTextField(
                value = state.width, onValueChange = { onAction(ZoneFormAction.WidthChanged(it)) },
                label = stringResource(R.string.zone_form_width), required = true, error = errors[ZoneField.WIDTH],
                keyboardOptions = number, modifier = Modifier.weight(1f).testTag(ZoneFormTestTags.WIDTH),
            )
            AppTextField(
                value = state.height, onValueChange = { onAction(ZoneFormAction.HeightChanged(it)) },
                label = stringResource(R.string.zone_form_height), required = true, error = errors[ZoneField.HEIGHT],
                keyboardOptions = number.copy(imeAction = ImeAction.Done), modifier = Modifier.weight(1f).testTag(ZoneFormTestTags.HEIGHT),
            )
        }

        Text(stringResource(R.string.zone_form_preview), style = MaterialTheme.typography.titleMedium)
        state.map?.let { map ->
            WarehouseMap(layout = map, editingArea = state.area, editingZoneId = state.zoneId, maxHeight = 280.dp, modifier = Modifier.fillMaxWidth())
        }
        if (state.overlappingZoneCodes.isNotEmpty()) {
            Text(
                stringResource(R.string.zone_form_overlap, state.overlappingZoneCodes.joinToString()),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(ZoneFormTestTags.OVERLAP),
            )
        }

        if (state.isEdit) {
            HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
            Text(stringResource(R.string.zone_form_racks), style = MaterialTheme.typography.titleMedium)
            Column(Modifier.testTag(ZoneFormTestTags.RACKS)) {
                if (state.racks.isEmpty()) {
                    Text(stringResource(R.string.zone_form_racks_empty), style = MaterialTheme.typography.bodyMedium)
                }
                state.racks.forEach { rack ->
                    ListItem(
                        headlineContent = { Text("${rack.zone.code}-${rack.code}", style = MaterialTheme.typography.titleMedium) },
                        trailingContent = {
                            StatusLabel(
                                text = stringResource(R.string.zone_form_rack_item_count, rack.itemCount),
                                emphasized = rack.itemCount > 0,
                            )
                        },
                        modifier = Modifier.clickable { onAction(ZoneFormAction.RackClicked(rack.id)) },
                    )
                }
            }
            FilledTonalButton(
                onClick = { onAction(ZoneFormAction.AddRackClicked) },
                modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.primaryButtonHeight).testTag(ZoneFormTestTags.ADD_RACK),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.zone_form_add_rack), modifier = Modifier.padding(start = Spacing.sm))
            }
        }
    }
}

private val previewState = ZoneFormUiState(
    zoneId = 1,
    isLoading = false,
    code = "A",
    name = "Makanan Kering",
    x = "0",
    y = "0",
    width = "7",
    height = "5",
    map = PreviewData.map,
    racks = PreviewData.racks,
    savedCode = "A",
    savedName = "Makanan Kering",
)

@PreviewLightDark
@Composable
private fun ZoneFormContentPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneFormScreen(state = previewState, onAction = {})
}

@PreviewLightDark
@Composable
private fun ZoneFormNewPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneFormScreen(state = ZoneFormUiState(isLoading = false, map = PreviewData.map), onAction = {})
}

@PreviewLightDark
@Composable
private fun ZoneFormLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneFormScreen(state = ZoneFormUiState(isLoading = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun ZoneFormErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneFormScreen(state = ZoneFormUiState(isLoading = false, loadError = UiText.Dynamic("Zona tidak ditemukan")), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun ZoneFormLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneFormScreen(state = previewState, onAction = {})
}
