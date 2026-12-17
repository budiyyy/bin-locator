package id.binlocator.ui.navigation

import id.binlocator.domain.model.SessionState
import id.binlocator.domain.repository.FakeAuthRepository
import id.binlocator.domain.repository.FakeSessionRepository
import id.binlocator.domain.testing.FixedClock
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.ObserveSessionUseCase
import id.binlocator.domain.usecase.RefreshSessionUseCase
import id.binlocator.testing.MainDispatcherRule
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AppViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val auth = FakeAuthRepository()

    private fun viewModel(sessions: FakeSessionRepository) =
        AppViewModel(ObserveSessionUseCase(sessions, FixedClock()), RefreshSessionUseCase(auth, sessions))

    @Test
    fun `token tersimpan yang valid langsung login dan user diperbarui`() = runTest {
        val vm = viewModel(FakeSessionRepository(TestData.session()))
        advanceUntilIdle()

        assertEquals(SessionState.LoggedIn(TestData.picker), vm.session.value)
        assertEquals(1, auth.meCalls)
    }

    @Test
    fun `tanpa token tampil Login tanpa refresh`() = runTest {
        val vm = viewModel(FakeSessionRepository())
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(expired = false), vm.session.value)
        assertEquals(0, auth.meCalls)
    }

    @Test
    fun `sesi dihapus karena 401 menjadi berakhir`() = runTest {
        val sessions = FakeSessionRepository(TestData.session())
        val vm = viewModel(sessions)
        advanceUntilIdle()

        sessions.clear(expired = true)
        advanceUntilIdle()

        assertEquals(SessionState.LoggedOut(expired = true), vm.session.value)
    }
}
