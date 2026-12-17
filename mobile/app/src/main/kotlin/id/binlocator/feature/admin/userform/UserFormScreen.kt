package id.binlocator.feature.admin.userform

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.domain.model.Role
import id.binlocator.ui.component.AppTextField
import id.binlocator.ui.component.ConfirmDialog
import id.binlocator.ui.component.ErrorState
import id.binlocator.ui.component.LoadingState
import id.binlocator.ui.component.PrimaryBottomButton
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing
import androidx.compose.ui.semantics.Role as SemanticsRole

object UserFormTestTags {
    const val USERNAME = "user_form:username"
    const val NAME = "user_form:name"
    const val PASSWORD = "user_form:password"
    const val ROLE_PICKER = "user_form:role_picker"
    const val ROLE_ADMIN = "user_form:role_admin"
    const val ACTIVE = "user_form:active"
    const val SELF_HINT = "user_form:self_hint"
    const val SAVE = "user_form:save"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserFormScreen(
    state: UserFormUiState,
    onAction: (UserFormAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    BackHandler(enabled = state.isDirty) { onAction(UserFormAction.BackClicked) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.isEdit) R.string.user_form_title_edit else R.string.user_form_title_new)) },
                navigationIcon = {
                    IconButton(onClick = { onAction(UserFormAction.BackClicked) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
        bottomBar = {
            if (!state.isLoading && state.loadError == null) {
                Surface(tonalElevation = Spacing.xs) {
                    PrimaryBottomButton(
                        text = stringResource(R.string.common_save),
                        onClick = { onAction(UserFormAction.SaveClicked) },
                        isLoading = state.isSubmitting,
                        modifier = Modifier.navigationBarsPadding().imePadding().padding(Spacing.lg).testTag(UserFormTestTags.SAVE),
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
            loadError != null -> ErrorState(loadError.asString(), { onAction(UserFormAction.RetryClicked) }, contentModifier)
            else -> FormContent(state, onAction, contentModifier)
        }
    }

    if (state.showDeactivateDialog) {
        ConfirmDialog(
            title = stringResource(R.string.user_form_deactivate_title),
            text = stringResource(R.string.user_form_deactivate_text, state.savedName.ifBlank { state.name }),
            confirmLabel = stringResource(R.string.user_form_deactivate_confirm),
            onConfirm = { onAction(UserFormAction.DeactivateConfirmed) },
            onDismiss = { onAction(UserFormAction.DeactivateDismissed) },
            isDestructive = true,
        )
    }
    if (state.showDiscardDialog) {
        ConfirmDialog(
            title = stringResource(R.string.common_discard_title),
            text = stringResource(R.string.common_discard_text),
            confirmLabel = stringResource(R.string.common_discard_confirm),
            onConfirm = { onAction(UserFormAction.DiscardConfirmed) },
            onDismiss = { onAction(UserFormAction.DiscardDismissed) },
            isDestructive = true,
        )
    }
}

@Composable
private fun FormContent(state: UserFormUiState, onAction: (UserFormAction) -> Unit, modifier: Modifier) {
    val errors = state.fieldErrors.mapValues { it.value.asString() }
    Column(
        modifier.imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        AppTextField(
            value = state.username,
            onValueChange = { onAction(UserFormAction.UsernameChanged(it)) },
            label = stringResource(R.string.user_form_username),
            required = !state.isEdit,
            // Username tampil tetapi tidak bisa diubah saat edit.
            readOnly = state.isEdit,
            enabled = !state.isEdit,
            error = errors[UserField.USERNAME],
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, autoCorrectEnabled = false),
            modifier = Modifier.testTag(UserFormTestTags.USERNAME),
        )
        AppTextField(
            value = state.name,
            onValueChange = { onAction(UserFormAction.NameChanged(it)) },
            label = stringResource(R.string.user_form_name),
            required = true,
            error = errors[UserField.NAME],
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.testTag(UserFormTestTags.NAME),
        )

        if (state.isEdit) {
            Text(stringResource(R.string.user_form_change_password), style = MaterialTheme.typography.titleSmall)
        }
        AppTextField(
            value = state.password,
            onValueChange = { onAction(UserFormAction.PasswordChanged(it)) },
            label = stringResource(R.string.user_form_password),
            required = !state.isEdit,
            error = errors[UserField.PASSWORD],
            supportingText = if (state.isEdit) stringResource(R.string.user_form_password_hint) else null,
            visualTransformation = if (state.isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            trailingIcon = {
                IconButton(onClick = { onAction(UserFormAction.PasswordVisibilityToggled) }) {
                    Icon(
                        if (state.isPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringResource(
                            if (state.isPasswordVisible) R.string.login_hide_password else R.string.login_show_password,
                        ),
                    )
                }
            },
            modifier = Modifier.testTag(UserFormTestTags.PASSWORD),
        )

        Text(stringResource(R.string.user_form_role), style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val roles = listOf(Role.PICKER to UserFormTestTags.ROLE_PICKER, Role.ADMIN to UserFormTestTags.ROLE_ADMIN)
            roles.forEachIndexed { index, (role, tag) ->
                SegmentedButton(
                    selected = state.role == role,
                    onClick = { onAction(UserFormAction.RoleSelected(role)) },
                    enabled = !state.isSelf,
                    shape = SegmentedButtonDefaults.itemShape(index, roles.size),
                    modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
                    label = { Text(stringResource(if (role == Role.ADMIN) R.string.role_admin else R.string.role_picker)) },
                )
            }
        }

        if (state.isEdit) {
            HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .toggleable(
                        value = state.isActive,
                        enabled = !state.isSelf,
                        role = SemanticsRole.Switch,
                        onValueChange = { onAction(UserFormAction.ActiveToggled(it)) },
                    )
                    .testTag(UserFormTestTags.ACTIVE),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.user_form_active), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = state.isActive, onCheckedChange = null, enabled = !state.isSelf)
            }
        }
        if (state.isSelf) {
            Text(
                stringResource(R.string.user_form_self_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(UserFormTestTags.SELF_HINT),
            )
        }
    }
}

private val previewEdit = UserFormUiState(
    userId = 2,
    isLoading = false,
    username = "picker01",
    name = "Siti",
    role = Role.PICKER,
    savedName = "Siti",
)

@PreviewLightDark
@Composable
private fun UserFormEditPreview() = BinLocatorTheme(dynamicColor = false) {
    UserFormScreen(state = previewEdit, onAction = {})
}

@PreviewLightDark
@Composable
private fun UserFormSelfPreview() = BinLocatorTheme(dynamicColor = false) {
    UserFormScreen(state = previewEdit.copy(username = "admin", name = "Admin", role = Role.ADMIN, isSelf = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun UserFormNewPreview() = BinLocatorTheme(dynamicColor = false) {
    UserFormScreen(
        state = UserFormUiState(
            isLoading = false,
            username = "picker01",
            fieldErrors = mapOf(UserField.USERNAME to UiText.Dynamic("Username sudah dipakai")),
        ),
        onAction = {},
    )
}

@PreviewLightDark
@Composable
private fun UserFormLoadingPreview() = BinLocatorTheme(dynamicColor = false) {
    UserFormScreen(state = UserFormUiState(userId = 2, isLoading = true), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun UserFormLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    UserFormScreen(state = previewEdit, onAction = {})
}
