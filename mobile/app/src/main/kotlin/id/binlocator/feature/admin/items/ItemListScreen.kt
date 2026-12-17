package id.binlocator.feature.admin.items

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.ui.component.EmptyState
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.LoadingState
import id.binlocator.ui.component.LocationBadge
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object ItemListTestTags {
    const val LIST = "item_list:list"
    const val SEARCH = "item_list:search"
    const val ADD = "item_list:add"
    const val ZONE_FILTER = "item_list:zone_filter"
    const val RACK_FILTER = "item_list:rack_filter"
    const val EMPTY_ADD = "item_list:empty_add"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemListScreen(
    state: ItemListUiState,
    onAction: (ItemListAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.item_list_title)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAction(ItemListAction.AddClicked) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.item_list_add)) },
                modifier = Modifier.testTag(ItemListTestTags.ADD),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Filters(state, onAction)
            Box(Modifier.fillMaxWidth().heightIn(min = 4.dp)) {
                if (state.isLoading && state.items.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            val error = state.error
            val contentModifier = Modifier.fillMaxSize()
            when {
                state.isLoading && state.items.isEmpty() -> LoadingState(contentModifier)
                error != null && state.items.isEmpty() -> ErrorState(error.asString(), { onAction(ItemListAction.RetryClicked) }, contentModifier)
                state.items.isEmpty() && state.isFiltered -> EmptyState(stringResource(R.string.item_list_no_match), contentModifier, icon = Icons.Filled.SearchOff)
                state.items.isEmpty() -> EmptyState(stringResource(R.string.item_list_empty), contentModifier, icon = Icons.Filled.Inventory2) {
                    FilledTonalButton(
                        onClick = { onAction(ItemListAction.AddClicked) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag(ItemListTestTags.EMPTY_ADD),
                    ) { Text(stringResource(R.string.item_list_add)) }
                }
                else -> ItemRows(state, onAction, contentModifier)
            }
        }
    }
}

@Composable
private fun Filters(state: ItemListUiState, onAction: (ItemListAction) -> Unit) {
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { onAction(ItemListAction.QueryChanged(it)) },
            placeholder = { Text(stringResource(R.string.item_list_search_placeholder)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(ItemListTestTags.SEARCH),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            FilterMenu(
                label = state.zones.firstOrNull { it.id == state.zoneId }?.let { "${it.code} · ${it.name}" }
                    ?: stringResource(R.string.item_list_filter_all_zones),
                selected = state.zoneId != null,
                allLabel = stringResource(R.string.item_list_filter_all_zones),
                options = state.zones.map { it.id to "${it.code} · ${it.name}" },
                onSelect = { onAction(ItemListAction.ZoneSelected(it)) },
                tag = ItemListTestTags.ZONE_FILTER,
            )
            FilterMenu(
                label = state.racks.firstOrNull { it.id == state.rackId }?.let { "${it.zone.code}-${it.code}" }
                    ?: stringResource(R.string.item_list_filter_all_racks),
                selected = state.rackId != null,
                allLabel = stringResource(R.string.item_list_filter_all_racks),
                options = state.racksInZone.map { it.id to "${it.zone.code}-${it.code}" },
                onSelect = { onAction(ItemListAction.RackSelected(it)) },
                tag = ItemListTestTags.RACK_FILTER,
            )
        }
    }
}

@Composable
private fun FilterMenu(
    label: String,
    selected: Boolean,
    allLabel: String,
    options: List<Pair<Long, String>>,
    onSelect: (Long?) -> Unit,
    tag: String,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { expanded = true },
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(allLabel) }, onClick = { expanded = false; onSelect(null) })
            options.forEach { (id, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { expanded = false; onSelect(id) })
            }
        }
    }
}

@Composable
private fun ItemRows(state: ItemListUiState, onAction: (ItemListAction) -> Unit, modifier: Modifier) {
    val listState = rememberLazyListState()
    val endReached by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 5
        }
    }
    LaunchedEffect(endReached, state.hasMore) {
        if (endReached && state.hasMore) onAction(ItemListAction.EndReached)
    }
    LazyColumn(modifier.testTag(ItemListTestTags.LIST), state = listState) {
        items(state.items, key = { it.id }) { item ->
            ListItem(
                headlineContent = { Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                supportingContent = { Text(item.sku) },
                trailingContent = { LocationBadge(item.location) },
                modifier = Modifier.clickable { onAction(ItemListAction.ItemClicked(item.id)) },
            )
            HorizontalDivider()
        }
        if (state.isLoadingMore || (state.error != null && state.hasMore)) {
            item(key = "footer") {
                Box(Modifier.fillMaxWidth().padding(Spacing.lg), contentAlignment = Alignment.Center) {
                    val error = state.error
                    if (error != null) {
                        TextButton(onClick = { onAction(ItemListAction.RetryClicked) }) {
                            Text("${error.asString()} · ${stringResource(R.string.common_retry)}")
                        }
                    } else {
                        CircularProgressIndicator()
                    }
                }
            }
        }
        // Ruang agar baris terakhir tidak tertutup FAB.
        item(key = "fab_space") { Box(Modifier.heightIn(min = 88.dp)) }
    }
}

private val previewState = ItemListUiState(isLoading = false, items = PreviewData.items, zones = PreviewData.zones, racks = PreviewData.racks)

@PreviewLightDark
@Composable
private fun ItemListContentPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemListScreen(state = previewState, onAction = {})
}

@PreviewLightDark
@Composable
private fun ItemListLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemListScreen(state = ItemListUiState(isLoading = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun ItemListEmptyPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemListScreen(state = ItemListUiState(isLoading = false), onAction = {})
}

@PreviewLightDark
@Composable
private fun ItemListErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemListScreen(state = ItemListUiState(isLoading = false, error = UiText.Dynamic("Terjadi kesalahan pada server")), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun ItemListLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    ItemListScreen(state = previewState, onAction = {})
}
