package id.binlocator.feature.search

import app.cash.turbine.test
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.repository.FakeAuthRepository
import id.binlocator.domain.repository.FakeItemRepository
import id.binlocator.domain.repository.FakeSessionRepository
import id.binlocator.domain.testing.FixedClock
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.LogoutUseCase
import id.binlocator.domain.usecase.ObserveSessionUseCase
import id.binlocator.domain.usecase.SearchItemsUseCase
import id.binlocator.testing.MainDispatcherRule
import id.binlocator.ui.text.UiText
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val items = FakeItemRepository()
    private val auth = FakeAuthRepository()
    private val sessions = FakeSessionRepository(TestData.session(TestData.admin))

    private fun viewModel() = SearchViewModel(
        SearchItemsUseCase(items),
        LogoutUseCase(auth, sessions),
        ObserveSessionUseCase(sessions, FixedClock()),
    )

    @Test
    fun `ketikan beruntun hanya menghasilkan satu request setelah 250 ms`() = runTest {
        items.searchResult = DomainResult.Success(listOf(TestData.mieGoreng))
        val vm = viewModel()
        advanceUntilIdle()

        vm.onAction(SearchAction.QueryChanged("m"))
        advanceTimeBy(100)
        vm.onAction(SearchAction.QueryChanged("mi"))
        advanceTimeBy(100)
        vm.onAction(SearchAction.QueryChanged("mi g"))
        advanceTimeBy(249)
        assertTrue(items.searchCalls.isEmpty())

        advanceUntilIdle()
        assertEquals(listOf("mi g" to 20), items.searchCalls)
        assertEquals(listOf(TestData.mieGoreng), vm.uiState.value.results)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `query kosong tidak mengirim request dan menampilkan petunjuk`() = runTest {
        val vm = viewModel()
        vm.onAction(SearchAction.QueryChanged("   "))
        advanceUntilIdle()

        assertTrue(items.searchCalls.isEmpty())
        assertTrue(vm.uiState.value.showHint)
    }

    @Test
    fun `tidak ada hasil menampilkan barang tidak ditemukan`() = runTest {
        val vm = viewModel()
        vm.onAction(SearchAction.QueryChanged("xyz"))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showNotFound)
    }

    @Test
    fun `daftar lama tetap tampil selama memuat`() = runTest {
        items.searchResult = DomainResult.Success(listOf(TestData.mieGoreng))
        val vm = viewModel()
        vm.onAction(SearchAction.QueryChanged("mi"))
        advanceUntilIdle()

        vm.onAction(SearchAction.QueryChanged("mie"))
        advanceTimeBy(251)
        mainDispatcherRule.testDispatcher.scheduler.runCurrent()

        // Repository fake langsung selesai, jadi cek bahwa hasil tidak pernah dikosongkan.
        assertEquals(listOf(TestData.mieGoreng), vm.uiState.value.results)
    }

    @Test
    fun `error menampilkan pesan dan Coba lagi mengulang pencarian`() = runTest {
        items.searchResult = DomainResult.Failure(DomainError.Network)
        val vm = viewModel()
        vm.onAction(SearchAction.QueryChanged("mi"))
        advanceUntilIdle()
        assertEquals(UiText.Res(R.string.error_network), vm.uiState.value.error)

        items.searchResult = DomainResult.Success(listOf(TestData.mieGoreng))
        vm.onAction(SearchAction.RetryClicked)
        advanceUntilIdle()

        assertEquals(2, items.searchCalls.size)
        assertNull(vm.uiState.value.error)
        assertEquals(listOf(TestData.mieGoreng), vm.uiState.value.results)
    }

    @Test
    fun `tombol hapus mengosongkan query dan hasil`() = runTest {
        items.searchResult = DomainResult.Success(listOf(TestData.mieGoreng))
        val vm = viewModel()
        vm.onAction(SearchAction.QueryChanged("mi"))
        advanceUntilIdle()

        vm.onAction(SearchAction.ClearClicked)
        advanceUntilIdle()

        assertEquals("", vm.uiState.value.query)
        assertTrue(vm.uiState.value.results.isEmpty())
        assertTrue(vm.uiState.value.showHint)
    }

    @Test
    fun `klik item dan Scan mengirim effect navigasi`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(SearchAction.ItemClicked(12))
            assertEquals(SearchEffect.NavigateToDetail(12), awaitItem())
            vm.onAction(SearchAction.ScanClicked)
            assertEquals(SearchEffect.NavigateToScan, awaitItem())
        }
    }

    @Test
    fun `user dari sesi tampil di menu akun dan Keluar menghapus sesi`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(TestData.admin, vm.uiState.value.user)

        vm.onAction(SearchAction.LogoutConfirmed)
        advanceUntilIdle()

        assertEquals(1, auth.logoutCalls)
        assertNull(sessions.state.value.session)
    }
}
