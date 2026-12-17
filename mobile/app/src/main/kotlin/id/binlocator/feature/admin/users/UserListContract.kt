package id.binlocator.feature.admin.users

import id.binlocator.domain.model.User
import id.binlocator.ui.text.UiText

enum class StatusFilter(val isActive: Boolean?) { ALL(null), ACTIVE(true), INACTIVE(false) }

data class UserListUiState(
    val isLoading: Boolean = true,
    val users: List<User> = emptyList(),
    val filter: StatusFilter = StatusFilter.ALL,
    val error: UiText? = null,
)

sealed interface UserListAction {
    data class FilterSelected(val filter: StatusFilter) : UserListAction
    data object RetryClicked : UserListAction
    data class UserClicked(val id: Long) : UserListAction
    data object AddClicked : UserListAction
}

sealed interface UserListEffect {
    /** [id] null = tambah pengguna. */
    data class NavigateToForm(val id: Long?) : UserListEffect
    data class ShowSnackbar(val message: UiText) : UserListEffect
}
