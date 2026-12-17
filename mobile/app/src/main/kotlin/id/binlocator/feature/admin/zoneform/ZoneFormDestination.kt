package id.binlocator.feature.admin.zoneform

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Detail zona: form zona + daftar raknya. [zoneId] [NEW] untuk tambah zona. */
@Serializable
data class ZoneFormDestination(val zoneId: Long = NEW) {
    companion object {
        const val NEW = 0L
    }
}

fun NavGraphBuilder.zoneFormScreen(
    onNavigateBack: () -> Unit,
    onNavigateBackWithMessage: (Int) -> Unit,
    onNavigateToRackForm: (rackId: Long?, zoneId: Long) -> Unit,
) {
    composable<ZoneFormDestination> {
        ZoneFormRoute(
            onNavigateBack = onNavigateBack,
            onNavigateBackWithMessage = onNavigateBackWithMessage,
            onNavigateToRackForm = onNavigateToRackForm,
        )
    }
}

fun NavController.navigateToZoneForm(zoneId: Long?) {
    navigate(ZoneFormDestination(zoneId ?: ZoneFormDestination.NEW))
}
