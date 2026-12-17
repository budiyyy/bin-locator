package id.binlocator.feature.detail

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data class ItemDetailDestination(val itemId: Long)

fun NavGraphBuilder.itemDetailScreen(onNavigateBack: () -> Unit) {
    composable<ItemDetailDestination> {
        ItemDetailRoute(onNavigateBack = onNavigateBack)
    }
}

fun NavController.navigateToItemDetail(itemId: Long, navOptions: NavOptions? = null) {
    navigate(ItemDetailDestination(itemId), navOptions)
}
