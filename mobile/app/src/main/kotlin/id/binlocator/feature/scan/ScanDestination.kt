package id.binlocator.feature.scan

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** @param pickOnly true bila dibuka dari form barang untuk mengisi field barcode. */
@Serializable
data class ScanDestination(val pickOnly: Boolean = false)

fun NavGraphBuilder.scanScreen(
    onNavigateToDetail: (Long) -> Unit,
    onReturnBarcode: (String) -> Unit,
    onNavigateBack: () -> Unit,
) {
    composable<ScanDestination> {
        ScanRoute(
            onNavigateToDetail = onNavigateToDetail,
            onReturnBarcode = onReturnBarcode,
            onNavigateBack = onNavigateBack,
        )
    }
}

fun NavController.navigateToScan(pickOnly: Boolean = false, navOptions: NavOptions? = null) {
    navigate(ScanDestination(pickOnly), navOptions)
}
