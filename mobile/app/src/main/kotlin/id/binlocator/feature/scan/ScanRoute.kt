package id.binlocator.feature.scan

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import id.binlocator.feature.scan.component.CameraPreview

@Composable
fun ScanRoute(
    onNavigateToDetail: (Long) -> Unit,
    onReturnBarcode: (String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val activity = context.findActivity()
        val permanentlyDenied = !granted && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        viewModel.onAction(ScanAction.PermissionResult(granted, permanentlyDenied))
    }

    // Izin diminta saat Scan pertama kali dibuka; dicek ulang saat kembali dari Pengaturan.
    LaunchedEffect(Unit) {
        if (context.hasCameraPermission()) {
            viewModel.onAction(ScanAction.PermissionResult(granted = true))
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    LifecycleResumeEffect(Unit) {
        if (context.hasCameraPermission()) viewModel.onAction(ScanAction.PermissionResult(granted = true))
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is ScanEffect.NavigateToDetail -> onNavigateToDetail(effect.id)
                    is ScanEffect.ReturnBarcode -> onReturnBarcode(effect.barcode)
                    ScanEffect.NavigateBack -> onNavigateBack()
                    ScanEffect.Vibrate -> haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    ScanEffect.RequestPermission -> permissionLauncher.launch(Manifest.permission.CAMERA)
                    ScanEffect.OpenAppSettings -> context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
    }

    ScanScreen(
        state = state,
        onAction = viewModel::onAction,
        cameraPreview = { modifier ->
            CameraPreview(
                analyzing = state.isAnalyzing,
                torchOn = state.isTorchOn,
                onBarcode = { viewModel.onAction(ScanAction.BarcodeDetected(it)) },
                modifier = modifier,
            )
        },
    )
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
