package id.binlocator.feature.admin.itemform

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** @param itemId [NEW] untuk tambah barang. */
@Serializable
data class ItemFormDestination(val itemId: Long = NEW) {
    companion object {
        const val NEW = 0L
    }
}

fun NavGraphBuilder.itemFormScreen(
    onNavigateBack: () -> Unit,
    onNavigateBackWithMessage: (Int) -> Unit,
    onNavigateToScan: () -> Unit,
) {
    composable<ItemFormDestination> {
        ItemFormRoute(
            onNavigateBack = onNavigateBack,
            onNavigateBackWithMessage = onNavigateBackWithMessage,
            onNavigateToScan = onNavigateToScan,
        )
    }
}

fun NavController.navigateToItemForm(itemId: Long?) {
    navigate(ItemFormDestination(itemId ?: ItemFormDestination.NEW))
}
