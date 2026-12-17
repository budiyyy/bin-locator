package id.binlocator.feature.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Satu-satunya composable yang menyentuh ViewModel (conventions.md §2.1). */
@Composable
fun LoginRoute(
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LoginScreen(state = state, onAction = viewModel::onAction)
}
