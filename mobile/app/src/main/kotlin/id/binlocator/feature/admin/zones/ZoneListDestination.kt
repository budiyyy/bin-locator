package id.binlocator.feature.admin.zones

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Admin › Lokasi (zona & rak, F7). */
@Serializable
data object ZoneListDestination

fun NavGraphBuilder.zoneListScreen(onNavigateToForm: (Long?) -> Unit) {
    composable<ZoneListDestination> {
        ZoneListRoute(onNavigateToForm = onNavigateToForm)
    }
}
