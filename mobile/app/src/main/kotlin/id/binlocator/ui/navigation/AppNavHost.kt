package id.binlocator.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import id.binlocator.feature.admin.itemform.itemFormScreen
import id.binlocator.feature.admin.itemform.navigateToItemForm
import id.binlocator.feature.admin.items.itemListScreen
import id.binlocator.feature.admin.rackform.navigateToRackForm
import id.binlocator.feature.admin.rackform.rackFormScreen
import id.binlocator.feature.admin.userform.navigateToUserForm
import id.binlocator.feature.admin.userform.userFormScreen
import id.binlocator.feature.admin.users.userListScreen
import id.binlocator.feature.admin.zoneform.navigateToZoneForm
import id.binlocator.feature.admin.zoneform.zoneFormScreen
import id.binlocator.feature.admin.zones.zoneListScreen
import id.binlocator.feature.detail.ItemDetailDestination
import id.binlocator.feature.detail.itemDetailScreen
import id.binlocator.feature.detail.navigateToItemDetail
import id.binlocator.feature.login.loginScreen
import id.binlocator.feature.scan.ScanDestination
import id.binlocator.feature.scan.navigateToScan
import id.binlocator.feature.scan.scanScreen
import id.binlocator.feature.search.searchScreen

/**
 * Graf navigasi. Destinasi admin HANYA didaftarkan bila [isAdmin] — picker tidak bisa membukanya,
 * termasuk lewat route langsung (ui-checklist §0, AC-F1-10). Backend tetap memeriksa peran.
 */
@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: Any,
    isAdmin: Boolean,
    modifier: Modifier = Modifier,
) {
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        loginScreen()
        searchScreen(
            onNavigateToDetail = navController::navigateToItemDetail,
            onNavigateToScan = { navController.navigateToScan() },
        )
        scanScreen(
            // Scan diganti Detail, sehingga Back dari Detail kembali ke Cari (AC-F3-03).
            onNavigateToDetail = { id ->
                navController.navigate(ItemDetailDestination(id)) { popUpTo<ScanDestination> { inclusive = true } }
            },
            onReturnBarcode = navController::popBackStackWithBarcode,
            onNavigateBack = { navController.popBackStack() },
        )
        itemDetailScreen(onNavigateBack = { navController.popBackStack() })

        if (isAdmin) {
            itemListScreen(onNavigateToForm = navController::navigateToItemForm)
            itemFormScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateBackWithMessage = navController::popBackStackWithMessage,
                onNavigateToScan = { navController.navigateToScan(pickOnly = true) },
            )
            zoneListScreen(onNavigateToForm = navController::navigateToZoneForm)
            zoneFormScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateBackWithMessage = navController::popBackStackWithMessage,
                onNavigateToRackForm = navController::navigateToRackForm,
            )
            rackFormScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateBackWithMessage = navController::popBackStackWithMessage,
            )
            userListScreen(onNavigateToForm = navController::navigateToUserForm)
            userFormScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateBackWithMessage = navController::popBackStackWithMessage,
            )
        }
    }
}
