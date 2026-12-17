package id.binlocator.feature.admin.items

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.R
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.ItemFilter
import id.binlocator.domain.model.Page
import id.binlocator.domain.repository.FakeItemRepository
import id.binlocator.domain.repository.FakeRackRepository
import id.binlocator.domain.repository.FakeZoneRepository
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.ListItemsUseCase
import id.binlocator.domain.usecase.ListRacksUseCase
import id.binlocator.domain.usecase.ListZonesUseCase
import id.binlocator.testing.MainDispatcherRule
import id.binlocator.ui.navigation.NavResultKeys
import id.binlocator.ui.text.UiText
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ItemListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val items = FakeItemRepository()
    private val zones = FakeZoneRepository()
    private val racks = FakeRackRepository()
    private val handle = SavedStateHandle()

    private fun viewModel() =
        ItemListViewModel(handle, ListItemsUseCase(items), ListZonesUseCase(zones), ListRacksUseCase(racks))

    @Test
    fun `halaman pertama dan pilihan filter dimuat`() = runTest {
        items.listResult = { _, page, perPage -> DomainResult.Success(Page(listOf(TestData.mieGoreng), page, perPage, 1)) }
        val vm = viewModel()
        advanceUntilIdle()

        with(vm.uiState.value) {
            assertFalse(isLoading)
            assertEquals(listOf(TestData.mieGoreng), this.items)
            assertFalse(hasMore)
            assertEquals(2, zones.size)
            assertEquals(3, racks.size)
        }
        assertEquals(Triple(ItemFilter(), 1, 50), items.listCalls.single())
    }

    @Test
    fun `scroll ke bawah memuat halaman berikutnya`() = runTest {
        items.listResult = { _, page, perPage ->
            val data = if (page == 1) listOf(TestData.mieGoreng) else listOf(TestData.mieKuah)
            DomainResult.Success(Page(data, page, perPage, 51))
        }
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.hasMore)

        vm.onAction(ItemListAction.EndReached)
        advanceUntilIdle()

        assertEquals(listOf(TestData.mieGoreng, TestData.mieKuah), vm.uiState.value.items)
        assertEquals(2, vm.uiState.value.page)
        assertFalse(vm.uiState.value.hasMore)
    }

    @Test
    fun `filter zona mengganti rak yang tidak cocok lalu memuat ulang`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(ItemListAction.RackSelected(TestData.rackA03.id))
        advanceUntilIdle()

        vm.onAction(ItemListAction.ZoneSelected(TestData.zoneB.id))
        advanceUntilIdle()

        assertNull(vm.uiState.value.rackId)
        assertEquals(ItemFilter(zoneId = 2), items.listCalls.last().first)
        assertEquals(listOf(TestData.rackB01), vm.uiState.value.racksInZone)
    }

    @Test
    fun `pencarian di-debounce dan dikirim sebagai q`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onAction(ItemListAction.QueryChanged("m"))
        vm.onAction(ItemListAction.QueryChanged("mkn"))
        advanceUntilIdle()

        assertEquals(2, items.listCalls.size)
        assertEquals("mkn", items.listCalls.last().first.query)
    }

    @Test
    fun `pesan dari form tampil sebagai snackbar dan daftar dimuat ulang`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            handle[NavResultKeys.MESSAGE] = R.string.item_form_saved
            assertEquals(ItemListEffect.ShowSnackbar(UiText.Res(R.string.item_form_saved)), awaitItem())
        }
        advanceUntilIdle()
        assertEquals(2, items.listCalls.size)
    }

    @Test
    fun `tambah dan klik baris membuka form`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ItemListAction.AddClicked)
            assertEquals(ItemListEffect.NavigateToForm(null), awaitItem())
            vm.onAction(ItemListAction.ItemClicked(12))
            assertEquals(ItemListEffect.NavigateToForm(12), awaitItem())
        }
    }
}
