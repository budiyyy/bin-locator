package id.binlocator.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.domain.model.Role
import id.binlocator.domain.model.User
import id.binlocator.ui.component.ConfirmDialog
import id.binlocator.ui.component.EmptyState
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.LocationBadge
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object SearchTestTags {
    const val INPUT = "search:input"
    const val CLEAR = "search:clear"
    const val SCAN = "search:scan"
    const val LIST = "search:list"
    const val HINT = "search:hint"
    const val NOT_FOUND = "search:not_found"
    const val PROGRESS = "search:progress"
    const val ACCOUNT = "search:account"
    const val LOGOUT = "search:logout"
}

/**
 * Layar awal. Kolom cari dan tombol Scan di bawah (zona ibu jari, F9). Hasil memakai
 * `reverseLayout` sehingga hasil teratas berada paling dekat dengan kolom cari.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    onAction: (SearchAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.search_title)) },
                actions = { AccountMenu(user = state.user, onLogoutClick = { showLogoutDialog = true }) },
            )
        },
        bottomBar = { SearchBottomBar(state = state, onAction = onAction) },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding)
        val error = state.error
        when {
            state.showHint -> EmptyState(
                text = stringResource(R.string.search_hint),
                icon = Icons.Filled.ManageSearch,
                modifier = contentModifier.testTag(SearchTestTags.HINT),
            )
            error != null && state.results.isEmpty() -> ErrorState(
                message = error.asString(),
                onRetry = { onAction(SearchAction.RetryClicked) },
                modifier = contentModifier,
            )
            state.showNotFound -> EmptyState(
                text = stringResource(R.string.search_not_found),
                icon = Icons.Filled.SearchOff,
                modifier = contentModifier.testTag(SearchTestTags.NOT_FOUND),
            )
            else -> LazyColumn(
                modifier = contentModifier.testTag(SearchTestTags.LIST),
                reverseLayout = true,
            ) {
                items(state.results, key = { it.id }) { item ->
                    ListItem(
                        headlineContent = { Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(item.sku) },
                        trailingContent = { LocationBadge(item.location) },
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .clickable { onAction(SearchAction.ItemClicked(item.id)) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showLogoutDialog) {
        ConfirmDialog(
            title = stringResource(R.string.search_logout_title),
            text = stringResource(R.string.search_logout_text),
            confirmLabel = stringResource(R.string.search_logout),
            onConfirm = {
                showLogoutDialog = false
                onAction(SearchAction.LogoutConfirmed)
            },
            onDismiss = { showLogoutDialog = false },
        )
    }
}

@Composable
private fun SearchBottomBar(state: SearchUiState, onAction: (SearchAction) -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            Box(Modifier.fillMaxWidth().heightIn(min = 4.dp)) {
                if (state.isLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().testTag(SearchTestTags.PROGRESS))
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { onAction(SearchAction.QueryChanged(it)) },
                    placeholder = { Text(stringResource(R.string.search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(
                                onClick = { onAction(SearchAction.ClearClicked) },
                                modifier = Modifier.testTag(SearchTestTags.CLEAR),
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.search_clear))
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().testTag(SearchTestTags.INPUT),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    ExtendedFloatingActionButton(
                        onClick = { onAction(SearchAction.ScanClicked) },
                        icon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                        text = { Text(stringResource(R.string.search_scan)) },
                        modifier = Modifier.heightIn(min = Spacing.primaryButtonHeight).testTag(SearchTestTags.SCAN),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountMenu(user: User?, onLogoutClick: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.testTag(SearchTestTags.ACCOUNT)) {
            Icon(Icons.Filled.AccountCircle, contentDescription = stringResource(R.string.search_account_menu))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (user != null) {
                Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                    Text(user.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (user.role == Role.ADMIN) R.string.role_admin else R.string.role_picker),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.search_logout)) },
                onClick = {
                    expanded = false
                    onLogoutClick()
                },
                modifier = Modifier.testTag(SearchTestTags.LOGOUT),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SearchResultsPreview() = BinLocatorTheme(dynamicColor = false) {
    SearchScreen(
        state = SearchUiState(query = "mi", results = PreviewData.items, searchedQuery = "mi", user = PreviewData.admin),
        onAction = {},
    )
}

@PreviewLightDark
@Composable
private fun SearchLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    SearchScreen(state = SearchUiState(query = "mi", isLoading = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun SearchEmptyPreview() = BinLocatorTheme(dynamicColor = false) {
    SearchScreen(state = SearchUiState(query = "xyz", searchedQuery = "xyz"), onAction = {})
}

@PreviewLightDark
@Composable
private fun SearchErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    SearchScreen(
        state = SearchUiState(query = "mi", error = UiText.Dynamic("Tidak dapat terhubung ke server. Periksa koneksi Anda.")),
        onAction = {},
    )
}

@Preview(fontScale = 2f)
@Composable
private fun SearchLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    SearchScreen(state = SearchUiState(query = "mi", results = PreviewData.items, searchedQuery = "mi"), onAction = {})
}
