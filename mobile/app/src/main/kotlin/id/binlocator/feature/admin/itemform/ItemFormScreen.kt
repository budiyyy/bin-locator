package id.binlocator.feature.admin.itemform

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Place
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import id.binlocator.R
import id.binlocator.ui.component.AppTextField
import id.binlocator.ui.component.ConfirmDialog
import id.binlocator.ui.component.DropdownField
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.LoadingState
import id.binlocator.ui.component.PrimaryBottomButton
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object ItemFormTestTags {
    const val SKU = "item_form:sku"
    const val NAME = "item_form:name"
    const val BARCODE = "item_form:barcode"
    const val SCAN = "item_form:scan"
    const val ZONE = "item_form:zone"
    const val RACK = "item_form:rack"
    const val LEVEL = "item_form:level"
    const val PREVIEW = "item_form:preview"
    const val SAVE = "item_form:save"
    const val DELETE = "item_form:delete"
    const val BACK = "item_form:back"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemFormScreen(
    state: ItemFormUiState,
    onAction: (ItemFormAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    BackHandler(enabled = state.isDirty) { onAction(ItemFormAction.BackClicked) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.isEdit) R.string.item_form_title_edit else R.string.item_form_title_new)) },
                navigationIcon = {
                    IconButton(onClick = { onAction(ItemFormAction.BackClicked) }, modifier = Modifier.testTag(ItemFormTestTags.BACK)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    if (state.isEdit && !state.isLoading) {
                        IconButton(
                            onClick = { onAction(ItemFormAction.DeleteClicked) },
                            enabled = !state.isSubmitting,
                            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag(ItemFormTestTags.DELETE),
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
                        onClick = { onAction(ItemFormAction.SaveClicked) },
                        isLoading = state.isSubmitting,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(Spacing.lg)
                            .testTag(ItemFormTestTags.SAVE),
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
            loadError != null -> ErrorState(loadError.asString(), { onAction(ItemFormAction.RetryClicked) }, contentModifier)
            else -> FormContent(state, onAction, contentModifier)
        }
    }

    if (state.showDeleteDialog) {
        ConfirmDialog(
            title = stringResource(R.string.item_form_delete_title),
            text = stringResource(R.string.item_form_delete_text, state.savedName),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { onAction(ItemFormAction.DeleteConfirmed) },
            onDismiss = { onAction(ItemFormAction.DeleteDismissed) },
            isDestructive = true,
        )
    }
    if (state.showDiscardDialog) {
        ConfirmDialog(
            title = stringResource(R.string.common_discard_title),
            text = stringResource(R.string.common_discard_text),
            confirmLabel = stringResource(R.string.common_discard_confirm),
            onConfirm = { onAction(ItemFormAction.DiscardConfirmed) },
            onDismiss = { onAction(ItemFormAction.DiscardDismissed) },
            isDestructive = true,
        )
    }
}

@Composable
private fun FormContent(state: ItemFormUiState, onAction: (ItemFormAction) -> Unit, modifier: Modifier) {
    val errors = state.fieldErrors.mapValues { it.value.asString() }
    Column(
        modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        AppTextField(
            value = state.sku,
            onValueChange = { onAction(ItemFormAction.SkuChanged(it)) },
            label = stringResource(R.string.item_form_sku),
            required = true,
            error = errors[ItemField.SKU],
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
            modifier = Modifier.testTag(ItemFormTestTags.SKU),
        )
        AppTextField(
            value = state.name,
            onValueChange = { onAction(ItemFormAction.NameChanged(it)) },
            label = stringResource(R.string.item_form_name),
            required = true,
            error = errors[ItemField.NAME],
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            modifier = Modifier.testTag(ItemFormTestTags.NAME),
        )
        AppTextField(
            value = state.barcode,
            onValueChange = { onAction(ItemFormAction.BarcodeChanged(it)) },
            label = stringResource(R.string.item_form_barcode),
            required = true,
            error = errors[ItemField.BARCODE],
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
            trailingIcon = {
                IconButton(onClick = { onAction(ItemFormAction.ScanBarcodeClicked) }, modifier = Modifier.testTag(ItemFormTestTags.SCAN)) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = stringResource(R.string.item_form_scan_barcode))
                }
            },
            modifier = Modifier.testTag(ItemFormTestTags.BARCODE),
        )
        DropdownField(
            label = stringResource(R.string.item_form_zone),
            options = state.zones,
            selected = state.selectedZone,
            optionLabel = { "${it.code} · ${it.name}" },
            onSelect = { onAction(ItemFormAction.ZoneSelected(it.id)) },
            required = true,
            error = errors[ItemField.ZONE],
            modifier = Modifier.testTag(ItemFormTestTags.ZONE),
        )
        DropdownField(
            label = stringResource(R.string.item_form_rack),
            options = state.racksInZone,
            selected = state.selectedRack,
            optionLabel = { "${it.zone.code}-${it.code}" },
            onSelect = { onAction(ItemFormAction.RackSelected(it.id)) },
            required = true,
            enabled = state.zoneId != null,
            error = errors[ItemField.RACK],
            modifier = Modifier.testTag(ItemFormTestTags.RACK),
        )
        AppTextField(
            value = state.level,
            onValueChange = { onAction(ItemFormAction.LevelChanged(it)) },
            label = stringResource(R.string.item_form_level),
            required = true,
            error = errors[ItemField.LEVEL],
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.testTag(ItemFormTestTags.LEVEL),
        )
        val complete = state.locationPreview != null
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (complete) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
        ) {
            Row(
                Modifier.padding(Spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Place,
                    contentDescription = null,
                    tint = if (complete) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = state.locationPreview?.let { stringResource(R.string.item_form_location_preview, it) }
                        ?: stringResource(R.string.item_form_location_incomplete),
                    style = if (complete) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                    fontWeight = if (complete) FontWeight.Bold else FontWeight.Normal,
                    color = if (complete) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(ItemFormTestTags.PREVIEW),
                )
            }
        }
    }
}

private val previewState = ItemFormUiState(
    isEdit = true,
    isLoading = false,
    sku = "MKN-0012",
    name = "Mi Instan Goreng 85g",
    barcode = "8991234567890",
    zoneId = 1,
    rackId = 5,
    level = "2",
    zones = PreviewData.zones,
    racks = PreviewData.racks,
    savedName = "Mi Instan Goreng 85g",
)

@PreviewLightDark
@Composable
private fun ItemFormContentPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemFormScreen(state = previewState, onAction = {})
}

@PreviewLightDark
@Composable
private fun ItemFormErrorFieldPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemFormScreen(state = previewState.copy(fieldErrors = mapOf(ItemField.SKU to UiText.Dynamic("SKU sudah dipakai"))), onAction = {})
}

@PreviewLightDark
@Composable
private fun ItemFormLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemFormScreen(state = ItemFormUiState(isLoading = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun ItemFormLoadErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemFormScreen(state = ItemFormUiState(isLoading = false, loadError = UiText.Dynamic("Barang tidak ditemukan")), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun ItemFormLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemFormScreen(state = previewState, onAction = {})
}
