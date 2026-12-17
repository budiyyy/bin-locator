package id.binlocator.feature.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.MapLayout
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.LoadingState
import id.binlocator.ui.component.LocationBadge
import id.binlocator.ui.component.WarehouseMap
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object ItemDetailTestTags {
    const val CONTENT = "detail:content"
    const val NOT_FOUND = "detail:not_found"
    const val NOT_FOUND_BACK = "detail:not_found_back"
    const val MAP_ERROR = "detail:map_error"
    const val MAP_RETRY = "detail:map_retry"
    const val ROUTE_SUMMARY = "detail:route_summary"
    const val BACK = "detail:back"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    state: ItemDetailUiState,
    onAction: (ItemDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(state.item?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { onAction(ItemDetailAction.BackClicked) }, modifier = Modifier.testTag(ItemDetailTestTags.BACK)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding)
        val item = state.item
        val error = state.error
        when {
            state.isLoading && item == null -> LoadingState(contentModifier)
            state.isNotFound && error != null -> NotFound(error.asString(), onAction, contentModifier)
            error != null && item == null -> ErrorState(error.asString(), { onAction(ItemDetailAction.RetryClicked) }, contentModifier)
            item != null -> DetailContent(item, state, onAction, contentModifier)
        }
    }
}

@Composable
private fun NotFound(message: String, onAction: (ItemDetailAction) -> Unit, modifier: Modifier) {
    Column(
        modifier.padding(Spacing.xl).testTag(ItemDetailTestTags.NOT_FOUND),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge)
        Button(
            onClick = { onAction(ItemDetailAction.BackClicked) },
            modifier = Modifier.heightIn(min = Spacing.primaryButtonHeight).testTag(ItemDetailTestTags.NOT_FOUND_BACK),
        ) { Text(stringResource(R.string.common_back)) }
    }
}

@Composable
private fun DetailContent(item: Item, state: ItemDetailUiState, onAction: (ItemDetailAction) -> Unit, modifier: Modifier) {
    val location = item.location
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg)
            .testTag(ItemDetailTestTags.CONTENT),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        // Kode lokasi selalu terlihat tanpa scroll (AC-F4-01).
        LocationBadge(location, large = true)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            LocationPart(
                title = stringResource(R.string.detail_zone_label, location.zone.code),
                subtitle = location.zone.name,
            )
            LocationPart(title = stringResource(R.string.detail_rack_label, location.rack.code))
            LocationPart(title = stringResource(R.string.detail_level_label, location.level))
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(item.name, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.detail_sku, item.sku), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.detail_barcode, item.barcode), style = MaterialTheme.typography.bodyLarge)
        }

        Text(stringResource(R.string.detail_map_title), style = MaterialTheme.typography.titleMedium)
        MapSection(state.map, state.isMapLoading, state.mapError, item, onAction)
        Text(
            stringResource(R.string.detail_route_summary, location.zone.code, location.rack.code, location.level),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.testTag(ItemDetailTestTags.ROUTE_SUMMARY),
        )
        Text(
            stringResource(R.string.detail_level_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LocationPart(title: String, subtitle: String? = null) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
        Column(
            Modifier
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                .clearAndSetSemantics { },
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun MapSection(map: MapLayout?, isLoading: Boolean, error: UiText?, item: Item, onAction: (ItemDetailAction) -> Unit) {
    when {
        map != null -> WarehouseMap(layout = map, target = item.location, zoomable = true, modifier = Modifier.fillMaxWidth())
        error != null -> Card(Modifier.fillMaxWidth().testTag(ItemDetailTestTags.MAP_ERROR)) {
            Column(
                Modifier.fillMaxWidth().padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(error.asString(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                Button(
                    onClick = { onAction(ItemDetailAction.RetryMapClicked) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(ItemDetailTestTags.MAP_RETRY),
                ) { Text(stringResource(R.string.common_retry)) }
            }
        }
        isLoading -> Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}

private val previewState = ItemDetailUiState(isLoading = false, item = PreviewData.items.first(), map = PreviewData.map)

@PreviewLightDark
@Composable
private fun ItemDetailContentPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemDetailScreen(state = previewState, onAction = {})
}

@PreviewLightDark
@Composable
private fun ItemDetailLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemDetailScreen(state = ItemDetailUiState(isLoading = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun ItemDetailMapErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemDetailScreen(
        state = previewState.copy(map = null, mapError = UiText.Dynamic("Tidak dapat terhubung ke server. Periksa koneksi Anda.")),
        onAction = {},
    )
}

@PreviewLightDark
@Composable
private fun ItemDetailNotFoundPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemDetailScreen(
        state = ItemDetailUiState(isLoading = false, isNotFound = true, error = UiText.Dynamic("Barang tidak ditemukan")),
        onAction = {},
    )
}

@Preview(fontScale = 2f)
@Composable
private fun ItemDetailLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemDetailScreen(state = previewState, onAction = {})
}
