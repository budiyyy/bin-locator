package id.binlocator.feature.admin.zoneform

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import id.binlocator.ui.text.resolve

@Composable
fun ZoneFormRoute(
    onNavigateBack: () -> Unit,
    onNavigateBackWithMessage: (Int) -> Unit,
    onNavigateToRackForm: (rackId: Long?, zoneId: Long) -> Unit,
    viewModel: ZoneFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    ZoneFormEffect.NavigateBack -> onNavigateBack()
                    is ZoneFormEffect.NavigateBackWithMessage -> onNavigateBackWithMessage(effect.messageRes)
                    is ZoneFormEffect.NavigateToRackForm -> onNavigateToRackForm(effect.rackId, effect.zoneId)
                    is ZoneFormEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message.resolve(context))
                }
            }
        }
    }

    ZoneFormScreen(state = state, onAction = viewModel::onAction, snackbarHostState = snackbarHostState)
}
