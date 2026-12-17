package id.binlocator.feature.login

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data object LoginDestination

fun NavGraphBuilder.loginScreen() {
    composable<LoginDestination> {
        LoginRoute()
    }
}
