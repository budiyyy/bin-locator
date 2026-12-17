package id.binlocator.feature.admin.rackform

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** @param rackId [NEW] untuk tambah rak. @param zoneId zona awal yang dipilih ([NEW] = belum ada). */
@Serializable
data class RackFormDestination(val rackId: Long = NEW, val zoneId: Long = NEW) {
    companion object {
        const val NEW = 0L
    }
}

fun NavGraphBuilder.rackFormScreen(
    onNavigateBack: () -> Unit,
    onNavigateBackWithMessage: (Int) -> Unit,
) {
    composable<RackFormDestination> {
        RackFormRoute(onNavigateBack = onNavigateBack, onNavigateBackWithMessage = onNavigateBackWithMessage)
    }
}

fun NavController.navigateToRackForm(rackId: Long?, zoneId: Long?) {
    navigate(RackFormDestination(rackId ?: RackFormDestination.NEW, zoneId ?: RackFormDestination.NEW))
}
