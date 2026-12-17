package id.binlocator.feature.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.ui.component.AppTextField
import id.binlocator.ui.component.PrimaryBottomButton
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object LoginTestTags {
    const val USERNAME = "login:username"
    const val PASSWORD = "login:password"
    const val SUBMIT = "login:submit"
    const val ERROR = "login:error"
    const val TOGGLE_PASSWORD = "login:toggle_password"
}

/** Stateless: hanya (state, onAction). Tombol Masuk di bawah area form (zona ibu jari). */
@Composable
fun LoginScreen(
    state: LoginUiState,
    onAction: (LoginAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Spacer(Modifier.weight(1f))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Place, contentDescription = null, modifier = Modifier.size(40.dp))
                }
            }
            Text(
                stringResource(R.string.login_title),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.padding(Spacing.sm))
            AppTextField(
                value = state.username,
                onValueChange = { onAction(LoginAction.UsernameChanged(it)) },
                label = stringResource(R.string.login_username),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, autoCorrectEnabled = false),
                modifier = Modifier.testTag(LoginTestTags.USERNAME),
            )
            AppTextField(
                value = state.password,
                onValueChange = { onAction(LoginAction.PasswordChanged(it)) },
                label = stringResource(R.string.login_password),
                visualTransformation = if (state.isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAction(LoginAction.SubmitClicked) }),
                trailingIcon = {
                    IconButton(
                        onClick = { onAction(LoginAction.PasswordVisibilityToggled) },
                        modifier = Modifier.testTag(LoginTestTags.TOGGLE_PASSWORD),
                    ) {
                        Icon(
                            imageVector = if (state.isPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(
                                if (state.isPasswordVisible) R.string.login_hide_password else R.string.login_show_password,
                            ),
                        )
                    }
                },
                modifier = Modifier.testTag(LoginTestTags.PASSWORD),
            )
            state.error?.let { error ->
                Text(
                    text = error.asString(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(LoginTestTags.ERROR)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            PrimaryBottomButton(
                text = stringResource(R.string.login_submit),
                onClick = { onAction(LoginAction.SubmitClicked) },
                enabled = state.canSubmit,
                isLoading = state.isSubmitting,
                modifier = Modifier.testTag(LoginTestTags.SUBMIT),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun LoginEmptyPreview() = BinLocatorTheme(dynamicColor = false) {
    LoginScreen(state = LoginUiState(), onAction = {})
}

@PreviewLightDark
@Composable
private fun LoginErrorPreview() = BinLocatorTheme(dynamicColor = false) {
    LoginScreen(
        state = LoginUiState(username = "picker01", error = UiText.Dynamic("Username atau password salah")),
        onAction = {},
    )
}

@PreviewLightDark
@Composable
private fun LoginSubmittingPreview() = BinLocatorTheme(dynamicColor = false) {
    LoginScreen(state = LoginUiState(username = "picker01", password = "rahasia123", isSubmitting = true), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun LoginLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    LoginScreen(state = LoginUiState(username = "picker01", password = "x"), onAction = {})
}
