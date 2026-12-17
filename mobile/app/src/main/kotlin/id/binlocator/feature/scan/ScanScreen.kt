package id.binlocator.feature.scan

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.ui.text.UiText
import id.binlocator.ui.text.asString
import id.binlocator.ui.theme.BinLocatorTheme
import id.binlocator.ui.theme.Spacing

object ScanTestTags {
    const val PERMISSION = "scan:permission"
    const val GRANT = "scan:grant"
    const val OPEN_SETTINGS = "scan:open_settings"
    const val GUIDE = "scan:guide"
    const val TORCH = "scan:torch"
    const val CLOSE = "scan:close"
    const val LOOKING_UP = "scan:looking_up"
    const val NOT_FOUND = "scan:not_found"
    const val SCAN_AGAIN = "scan:scan_again"
    const val SEARCH_MANUAL = "scan:search_manual"
    const val RETRY = "scan:retry"
}

/**
 * Stateless. Preview kamera disuntikkan lewat [cameraPreview] supaya layar bisa diuji & di-preview
 * tanpa kamera.
 */
@Composable
fun ScanScreen(
    state: ScanUiState,
    onAction: (ScanAction) -> Unit,
    modifier: Modifier = Modifier,
    cameraPreview: @Composable (Modifier) -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.scrim,
        bottomBar = { ScanBottomBar(state = state, onAction = onAction) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (state.permission == CameraPermission.Granted) {
                cameraPreview(Modifier.fillMaxSize())
                GuideOverlay()
            } else {
                PermissionContent(state.permission, onAction, Modifier.align(Alignment.Center))
            }

            when {
                state.isLookingUp -> LookingUp(Modifier.align(Alignment.Center))
                state.notFound != null -> ResultCard(
                    message = state.notFound.asString(),
                    tag = ScanTestTags.NOT_FOUND,
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Button(
                        onClick = { onAction(ScanAction.ScanAgainClicked) },
                        modifier = Modifier.weight(1f).heightIn(min = Spacing.primaryButtonHeight).testTag(ScanTestTags.SCAN_AGAIN),
                    ) { Text(stringResource(R.string.scan_again)) }
                    OutlinedButton(
                        onClick = { onAction(ScanAction.SearchManuallyClicked) },
                        modifier = Modifier.weight(1f).heightIn(min = Spacing.primaryButtonHeight).testTag(ScanTestTags.SEARCH_MANUAL),
                    ) { Text(stringResource(R.string.scan_search_manual)) }
                }
                state.error != null -> ResultCard(
                    message = state.error.asString(),
                    tag = ScanTestTags.RETRY,
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Button(
                        onClick = { onAction(ScanAction.RetryClicked) },
                        modifier = Modifier.weight(1f).heightIn(min = Spacing.primaryButtonHeight),
                    ) { Text(stringResource(R.string.common_retry)) }
                    OutlinedButton(
                        onClick = { onAction(ScanAction.ScanAgainClicked) },
                        modifier = Modifier.weight(1f).heightIn(min = Spacing.primaryButtonHeight),
                    ) { Text(stringResource(R.string.scan_again)) }
                }
            }
        }
    }
}

@Composable
private fun GuideOverlay() {
    Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = 280.dp, height = 180.dp)
                .border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = Spacing.xxl).testTag(ScanTestTags.GUIDE),
        ) {
            Text(
                stringResource(R.string.scan_guide),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
        }
    }
}

@Composable
private fun PermissionContent(permission: CameraPermission, onAction: (ScanAction) -> Unit, modifier: Modifier) {
    Card(modifier.padding(Spacing.lg).testTag(ScanTestTags.PERMISSION)) {
        Column(
            Modifier.padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(48.dp))
            if (permission == CameraPermission.PermanentlyDenied) {
                Text(stringResource(R.string.scan_permission_denied), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                Button(
                    onClick = { onAction(ScanAction.OpenSettingsClicked) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.primaryButtonHeight).testTag(ScanTestTags.OPEN_SETTINGS),
                ) { Text(stringResource(R.string.scan_open_settings)) }
            } else {
                Text(stringResource(R.string.scan_permission_rationale), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                Button(
                    onClick = { onAction(ScanAction.RequestPermissionClicked) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.primaryButtonHeight).testTag(ScanTestTags.GRANT),
                ) { Text(stringResource(R.string.scan_permission_grant)) }
            }
        }
    }
}

@Composable
private fun LookingUp(modifier: Modifier) {
    Surface(modifier.testTag(ScanTestTags.LOOKING_UP), shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp) {
        Row(Modifier.padding(Spacing.xl), horizontalArrangement = Arrangement.spacedBy(Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator()
            Text(stringResource(R.string.scan_looking_up), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ResultCard(
    message: String,
    tag: String,
    modifier: Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    Card(modifier.fillMaxWidth().padding(Spacing.lg).testTag(tag)) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Text(message, style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), content = actions)
        }
    }
}

@Composable
private fun ScanBottomBar(state: ScanUiState, onAction: (ScanAction) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconToggleButton(
                checked = state.isTorchOn,
                onCheckedChange = { onAction(ScanAction.TorchToggled) },
                enabled = state.permission == CameraPermission.Granted,
                modifier = Modifier.size(56.dp).testTag(ScanTestTags.TORCH),
            ) {
                Icon(
                    if (state.isTorchOn) Icons.Filled.FlashlightOff else Icons.Filled.FlashlightOn,
                    contentDescription = stringResource(if (state.isTorchOn) R.string.scan_torch_off else R.string.scan_torch_on),
                )
            }
            FilledTonalButton(
                onClick = { onAction(ScanAction.CloseClicked) },
                modifier = Modifier.weight(1f).heightIn(min = Spacing.primaryButtonHeight).testTag(ScanTestTags.CLOSE),
            ) {
                Icon(Icons.Filled.Close, contentDescription = null)
                Text(stringResource(R.string.scan_close), modifier = Modifier.padding(start = Spacing.sm))
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ScanGrantedPreview() = BinLocatorTheme(dynamicColor = false) {
    ScanScreen(state = ScanUiState(permission = CameraPermission.Granted), onAction = {})
}

@PreviewLightDark
@Composable
private fun ScanLookingUpPreview() = BinLocatorTheme(dynamicColor = false) {
    ScanScreen(state = ScanUiState(permission = CameraPermission.Granted, scannedBarcode = "899", isLookingUp = true), onAction = {})
}

@PreviewLightDark
@Composable
private fun ScanNotFoundPreview() = BinLocatorTheme(dynamicColor = false) {
    ScanScreen(
        state = ScanUiState(
            permission = CameraPermission.Granted,
            scannedBarcode = "899",
            notFound = UiText.Dynamic("Barang dengan barcode 8991234567890 tidak ditemukan"),
        ),
        onAction = {},
    )
}

@PreviewLightDark
@Composable
private fun ScanPermissionDeniedPreview() = BinLocatorTheme(dynamicColor = false) {
    ScanScreen(state = ScanUiState(permission = CameraPermission.PermanentlyDenied), onAction = {})
}

@Preview(fontScale = 2f)
@Composable
private fun ScanLargeFontPreview() = BinLocatorTheme(dynamicColor = false) {
    ScanScreen(state = ScanUiState(permission = CameraPermission.Unknown), onAction = {})
}
