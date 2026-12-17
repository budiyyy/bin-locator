package id.binlocator.feature.admin.users

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.domain.model.Role
import id.binlocator.ui.component.EmptyState
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.InitialAvatar
import id.binlocator.ui.component.StatusLabel
import id.binlocator.ui.component.initialsOf
import id.binlocator.ui.component.LoadingState
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object UserListTestTags {
    const val LIST = "user_list:list"
    const val ADD = "user_list:add"
    fun filter(f: StatusFilter) = "user_list:filter_${f.name.lowercase()}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserListScreen(
    state: UserListUiState,
    onAction: (UserListAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.user_list_title)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAction(UserListAction.AddClicked) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.user_list_add)) },
                modifier = Modifier.testTag(UserListTestTags.ADD),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.padding(horizontal = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatusFilter.entries.forEach { f ->
                    FilterChip(
                        selected = state.filter == f,
                        onClick = { onAction(UserListAction.FilterSelected(f)) },
                        label = {
                            Text(
                                stringResource(
                                    when (f) {
                                        StatusFilter.ALL -> R.string.user_list_filter_all
                                        StatusFilter.ACTIVE -> R.string.user_list_filter_active
                                        StatusFilter.INACTIVE -> R.string.user_list_filter_inactive
                                    },
                                ),
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag(UserListTestTags.filter(f)),
                    )
                }
            }
            val contentModifier = Modifier.fillMaxSize()
            val error = state.error
            when {
                state.isLoading && state.users.isEmpty() -> LoadingState(contentModifier)
                error != null && state.users.isEmpty() -> ErrorState(error.asString(), { onAction(UserListAction.RetryClicked) }, contentModifier)
                state.users.isEmpty() -> EmptyState(stringResource(R.string.user_list_empty), contentModifier, icon = Icons.Filled.People)
                else -> LazyColumn(contentModifier.testTag(UserListTestTags.LIST)) {
                    items(state.users, key = { it.id }) { user ->
                        // Nonaktif: teks redup + label "Nonaktif" (tidak hanya warna).
                        val dim = if (user.isActive) 1f else 0.6f
                        val status = stringResource(if (user.isActive) R.string.user_list_status_active else R.string.user_list_status_inactive)
                        ListItem(
                            leadingContent = {
                                InitialAvatar(
                                    initialsOf(user.name),
                                    modifier = Modifier.alpha(dim),
                                    containerColor = if (user.isActive) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    contentColor = if (user.isActive) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            },
                            headlineContent = { Text(user.name, modifier = Modifier.alpha(dim)) },
                            supportingContent = {
                                Text(
                                    "${user.username} · $status",
                                    modifier = Modifier.alpha(dim),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingContent = {
                                StatusLabel(
                                    text = stringResource(if (user.role == Role.ADMIN) R.string.role_admin else R.string.role_picker),
                                    emphasized = user.role == Role.ADMIN,
                                )
                            },
                            modifier = Modifier.clickable { onAction(UserListAction.UserClicked(user.id)) },
                        )
                        HorizontalDivider()
                    }
                    item(key = "fab_space") { Box(Modifier.heightIn(min = 88.dp)) }
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun UserListContentPreview() = BinLocatorTheme(dynamicColor = false) {
    UserListScreen(state = UserListUiState(isLoading = false, users = PreviewData.users), onAction = {})
}

@PreviewLightDark
@Composable
private fun UserListLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    UserListScreen(state = UserListUiState(isLoading = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun UserListEmptyPreview() = BinLocatorTheme(dynamicColor = false) {
    UserListScreen(state = UserListUiState(isLoading = false, filter = StatusFilter.INACTIVE), onAction = {})
}

@PreviewLightDark
@Composable
private fun UserListErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    UserListScreen(state = UserListUiState(isLoading = false, error = UiText.Dynamic("Terjadi kesalahan pada server")), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun UserListLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    UserListScreen(state = UserListUiState(isLoading = false, users = PreviewData.users), onAction = {})
}
