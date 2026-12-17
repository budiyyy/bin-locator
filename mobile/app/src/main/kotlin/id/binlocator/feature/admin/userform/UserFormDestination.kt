package id.binlocator.feature.admin.userform

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** @param userId [NEW] untuk tambah pengguna. */
@Serializable
data class UserFormDestination(val userId: Long = NEW) {
    companion object {
        const val NEW = 0L
    }
}

fun NavGraphBuilder.userFormScreen(
    onNavigateBack: () -> Unit,
    onNavigateBackWithMessage: (Int) -> Unit,
) {
    composable<UserFormDestination> {
        UserFormRoute(onNavigateBack = onNavigateBack, onNavigateBackWithMessage = onNavigateBackWithMessage)
    }
}

fun NavController.navigateToUserForm(userId: Long?) {
    navigate(UserFormDestination(userId ?: UserFormDestination.NEW))
}
