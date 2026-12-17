package id.binlocator.feature.admin.users

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Admin › Pengguna (F8). */
@Serializable
data object UserListDestination

fun NavGraphBuilder.userListScreen(onNavigateToForm: (Long?) -> Unit) {
    composable<UserListDestination> {
        UserListRoute(onNavigateToForm = onNavigateToForm)
    }
}
