package id.binlocator.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import id.binlocator.R
import id.binlocator.domain.model.Role
import id.binlocator.domain.model.SessionState
import id.binlocator.feature.admin.items.ItemListDestination
import id.binlocator.feature.admin.users.UserListDestination
import id.binlocator.feature.admin.zones.ZoneListDestination
import id.binlocator.feature.login.LoginDestination
import id.binlocator.feature.search.SearchDestination
import id.binlocator.ui.component.LoadingState
import kotlin.reflect.KClass

/** Tab NavigationBar admin (tech.md §4.4): Cari, Barang, Lokasi, Pengguna. */
enum class TopLevelDestination(val route: Any, val routeClass: KClass<*>, val icon: ImageVector, val label: Int) {
    SEARCH(SearchDestination, SearchDestination::class, Icons.Filled.Search, R.string.nav_search),
    ITEMS(ItemListDestination, ItemListDestination::class, Icons.Filled.Inventory2, R.string.nav_items),
    LOCATIONS(ZoneListDestination, ZoneListDestination::class, Icons.Filled.Place, R.string.nav_locations),
    USERS(UserListDestination, UserListDestination::class, Icons.Filled.People, R.string.nav_users),
}

object AppTestTags {
    const val NAV_BAR = "app:nav_bar"
    fun tab(dest: TopLevelDestination) = "app:tab_${dest.name.lowercase()}"
}

@Composable
fun AppRoot(viewModel: AppViewModel = hiltViewModel()) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    if (session == SessionState.Loading) {
        LoadingState()
        return
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val startDestination: Any = remember { if (session is SessionState.LoggedIn) SearchDestination else LoginDestination }
    val user = (session as? SessionState.LoggedIn)?.user
    val isAdmin = user?.role == Role.ADMIN
    val expiredMessage = stringResource(R.string.error_session_expired)

    // Navigasi global berdasarkan sesi: login → Cari; logout/401 → Login + back stack dibersihkan.
    LaunchedEffect(session) {
        val atLogin = navController.currentDestination?.hasRoute(LoginDestination::class)
            ?: (startDestination == LoginDestination)
        when (val s = session) {
            is SessionState.LoggedIn -> if (atLogin) {
                navController.navigate(SearchDestination) { popUpTo(navController.graph.id) { inclusive = true } }
            }
            is SessionState.LoggedOut -> {
                if (!atLogin) navController.navigate(LoginDestination) { popUpTo(navController.graph.id) { inclusive = true } }
                if (s.expired) snackbarHostState.showSnackbar(expiredMessage)
            }
            SessionState.Loading -> Unit
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showNavBar = isAdmin && TopLevelDestination.entries.any { currentDestination.isAt(it) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showNavBar) AdminNavigationBar(currentDestination, navController)
        },
    ) { padding ->
        AppNavHost(
            navController = navController,
            startDestination = startDestination,
            isAdmin = isAdmin,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        )
    }
}

@Composable
private fun AdminNavigationBar(current: NavDestination?, navController: NavController) {
    NavigationBar(Modifier.testTag(AppTestTags.NAV_BAR)) {
        TopLevelDestination.entries.forEach { dest ->
            NavigationBarItem(
                selected = current.isAt(dest),
                onClick = { navController.navigateToTopLevel(dest) },
                icon = { Icon(dest.icon, contentDescription = null) },
                label = { Text(stringResource(dest.label)) },
                modifier = Modifier.testTag(AppTestTags.tab(dest)),
            )
        }
    }
}

private fun NavDestination?.isAt(dest: TopLevelDestination): Boolean =
    this?.hierarchy()?.any { it.hasRoute(dest.routeClass) } == true

private fun NavDestination.hierarchy(): Sequence<NavDestination> = generateSequence(this) { it.parent }

fun NavController.navigateToTopLevel(dest: TopLevelDestination) {
    navigate(dest.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
