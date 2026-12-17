package id.binlocator.feature.search

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Layar awal setelah login (F2, F9). */
@Serializable
data object SearchDestination

fun NavGraphBuilder.searchScreen(
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToScan: () -> Unit,
) {
    composable<SearchDestination> {
        SearchRoute(onNavigateToDetail = onNavigateToDetail, onNavigateToScan = onNavigateToScan)
    }
}
