package id.binlocator.feature.admin.users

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
fun UserListRoute(
    onNavigateToForm: (Long?) -> Unit,
    viewModel: UserListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is UserListEffect.NavigateToForm -> onNavigateToForm(effect.id)
                    is UserListEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message.resolve(context))
                }
            }
        }
    }

    UserListScreen(state = state, onAction = viewModel::onAction, snackbarHostState = snackbarHostState)
}
