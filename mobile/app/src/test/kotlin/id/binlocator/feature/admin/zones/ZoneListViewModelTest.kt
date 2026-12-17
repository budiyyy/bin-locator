package id.binlocator.feature.admin.zones

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.repository.FakeMapRepository
import id.binlocator.domain.repository.FakeZoneRepository
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.GetMapUseCase
import id.binlocator.domain.usecase.ListZonesUseCase
import id.binlocator.testing.MainDispatcherRule
import id.binlocator.ui.text.UiText
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ZoneListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zones = FakeZoneRepository()
    private val map = FakeMapRepository()
    private fun viewModel() = ZoneListViewModel(SavedStateHandle(), ListZonesUseCase(zones), GetMapUseCase(map))

    @Test
    fun `zona dan pratinjau denah dimuat`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(listOf(TestData.zoneA, TestData.zoneB), vm.uiState.value.zones)
        assertEquals(TestData.map, vm.uiState.value.map)
    }

    @Test
    fun `error dan Coba lagi`() = runTest {
        zones.listResult = DomainResult.Failure(DomainError.Server("Terjadi kesalahan pada server"))
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(UiText.Dynamic("Terjadi kesalahan pada server"), vm.uiState.value.error)

        zones.listResult = DomainResult.Success(listOf(TestData.zoneA))
        vm.onAction(ZoneListAction.RetryClicked)
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertEquals(listOf(TestData.zoneA), vm.uiState.value.zones)
    }

    @Test
    fun `klik zona dan tambah membuka form`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ZoneListAction.ZoneClicked(1))
            assertEquals(ZoneListEffect.NavigateToForm(1), awaitItem())
            vm.onAction(ZoneListAction.AddClicked)
            assertEquals(ZoneListEffect.NavigateToForm(null), awaitItem())
        }
    }
}
