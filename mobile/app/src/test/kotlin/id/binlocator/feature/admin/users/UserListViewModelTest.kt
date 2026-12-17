package id.binlocator.feature.admin.users

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.domain.repository.FakeUserRepository
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.ListUsersUseCase
import id.binlocator.testing.MainDispatcherRule
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UserListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val users = FakeUserRepository()
    private fun viewModel() = UserListViewModel(SavedStateHandle(), ListUsersUseCase(users))

    @Test
    fun `semua pengguna dimuat`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.users.size)
        assertEquals(listOf<Boolean?>(null), users.listCalls)
    }

    @Test
    fun `filter Nonaktif mengirim is_active false`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onAction(UserListAction.FilterSelected(StatusFilter.INACTIVE))
        advanceUntilIdle()

        assertEquals(listOf(TestData.inactivePicker), vm.uiState.value.users)
        assertEquals(false, users.listCalls.last())
    }

    @Test
    fun `klik pengguna dan tambah membuka form`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(UserListAction.UserClicked(2))
            assertEquals(UserListEffect.NavigateToForm(2), awaitItem())
            vm.onAction(UserListAction.AddClicked)
            assertEquals(UserListEffect.NavigateToForm(null), awaitItem())
        }
    }
}
