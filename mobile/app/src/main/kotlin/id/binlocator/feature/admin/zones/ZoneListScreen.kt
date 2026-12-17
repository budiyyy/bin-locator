package id.binlocator.feature.admin.zones

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.ui.component.EmptyState
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.InitialAvatar
import id.binlocator.ui.component.LoadingState
import id.binlocator.ui.component.WarehouseMap
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object ZoneListTestTags {
    const val LIST = "zone_list:list"
    const val ADD = "zone_list:add"
    const val MAP = "zone_list:map"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZoneListScreen(
    state: ZoneListUiState,
    onAction: (ZoneListAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.zone_list_title)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAction(ZoneListAction.AddClicked) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.zone_list_add)) },
                modifier = Modifier.testTag(ZoneListTestTags.ADD),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding)
        val error = state.error
        when {
            state.isLoading && state.zones.isEmpty() -> LoadingState(contentModifier)
            error != null && state.zones.isEmpty() -> ErrorState(error.asString(), { onAction(ZoneListAction.RetryClicked) }, contentModifier)
            state.zones.isEmpty() -> EmptyState(stringResource(R.string.zone_list_empty), contentModifier, icon = Icons.Filled.Place)
            else -> LazyColumn(contentModifier.testTag(ZoneListTestTags.LIST)) {
                state.map?.let { map ->
                    item(key = "map") {
                        Text(
                            stringResource(R.string.zone_list_map_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                        )
                        WarehouseMap(
                            layout = map,
                            maxHeight = 200.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.lg)
                                .padding(bottom = Spacing.sm)
                                .testTag(ZoneListTestTags.MAP),
                        )
                    }
                }
                items(state.zones, key = { it.id }) { zone ->
                    ListItem(
                        leadingContent = { InitialAvatar(zone.code) },
                        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                        headlineContent = { Text(zone.name) },
                        supportingContent = { Text(stringResource(R.string.zone_list_rack_count, zone.rackCount)) },
                        modifier = Modifier.clickable { onAction(ZoneListAction.ZoneClicked(zone.id)) },
                    )
                    HorizontalDivider()
                }
                item(key = "fab_space") { Box(Modifier.heightIn(min = 88.dp)) }
            }
        }
    }
}

private val previewState = ZoneListUiState(isLoading = false, zones = PreviewData.zones, map = PreviewData.map)

@PreviewLightDark
@Composable
private fun ZoneListContentPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneListScreen(state = previewState, onAction = {})
}

@PreviewLightDark
@Composable
private fun ZoneListLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneListScreen(state = ZoneListUiState(isLoading = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun ZoneListEmptyPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneListScreen(state = ZoneListUiState(isLoading = false), onAction = {})
}

@PreviewLightDark
@Composable
private fun ZoneListErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneListScreen(state = ZoneListUiState(isLoading = false, error = UiText.Dynamic("Terjadi kesalahan pada server")), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun ZoneListLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    ZoneListScreen(state = previewState, onAction = {})
}
