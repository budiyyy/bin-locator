package id.binlocator.feature.detail

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.repository.FakeItemRepository
import id.binlocator.domain.repository.FakeMapRepository
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.GetItemUseCase
import id.binlocator.domain.usecase.GetMapUseCase
import id.binlocator.testing.MainDispatcherRule
import id.binlocator.ui.text.UiText
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric: `SavedStateHandle.toRoute()` butuh `android.os.Bundle` asli. */
@RunWith(RobolectricTestRunner::class)
class ItemDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val items = FakeItemRepository()
    private val map = FakeMapRepository()

    private fun viewModel() =
        ItemDetailViewModel(SavedStateHandle(mapOf("itemId" to 12L)), GetItemUseCase(items), GetMapUseCase(map))

    @Test
    fun `barang dan denah dimuat`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        with(vm.uiState.value) {
            assertFalse(isLoading)
            assertEquals(TestData.mieGoreng, item)
            assertEquals(TestData.map, this.map)
            assertNull(error)
        }
        assertEquals(listOf(12L), items.getByIdCalls)
    }

    @Test
    fun `denah gagal tetapi kode lokasi tetap tampil, Coba lagi memuat denah`() = runTest {
        map.mapResult = DomainResult.Failure(DomainError.Network)
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(TestData.mieGoreng, vm.uiState.value.item)
        assertEquals(UiText.Res(R.string.error_network), vm.uiState.value.mapError)

        map.mapResult = DomainResult.Success(TestData.map)
        vm.onAction(ItemDetailAction.RetryMapClicked)
        advanceUntilIdle()

        assertEquals(TestData.map, vm.uiState.value.map)
        assertNull(vm.uiState.value.mapError)
    }

    @Test
    fun `barang tidak ada menampilkan pesan server dan tombol kembali`() = runTest {
        items.getByIdResult = DomainResult.Failure(DomainError.NotFound("Barang tidak ditemukan"))
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isNotFound)
        assertEquals(UiText.Dynamic("Barang tidak ditemukan"), vm.uiState.value.error)
    }

    @Test
    fun `Coba lagi memuat ulang barang`() = runTest {
        items.getByIdResult = DomainResult.Failure(DomainError.Network)
        val vm = viewModel()
        advanceUntilIdle()

        items.getByIdResult = DomainResult.Success(TestData.mieGoreng)
        vm.onAction(ItemDetailAction.RetryClicked)
        advanceUntilIdle()

        assertEquals(TestData.mieGoreng, vm.uiState.value.item)
        assertEquals(2, items.getByIdCalls.size)
    }

    @Test
    fun `kembali mengirim effect`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ItemDetailAction.BackClicked)
            assertEquals(ItemDetailEffect.NavigateBack, awaitItem())
        }
    }
}
