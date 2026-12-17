package id.binlocator.feature.admin.items

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Admin › Barang (F6). Hanya didaftarkan untuk admin (AppNavHost). */
@Serializable
data object ItemListDestination

fun NavGraphBuilder.itemListScreen(onNavigateToForm: (Long?) -> Unit) {
    composable<ItemListDestination> {
        ItemListRoute(onNavigateToForm = onNavigateToForm)
    }
}
