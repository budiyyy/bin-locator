package id.binlocator.feature.admin.itemform

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.repository.FakeItemRepository
import id.binlocator.domain.repository.FakeRackRepository
import id.binlocator.domain.repository.FakeZoneRepository
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.DeleteItemUseCase
import id.binlocator.domain.usecase.GetItemUseCase
import id.binlocator.domain.usecase.ListRacksUseCase
import id.binlocator.domain.usecase.ListZonesUseCase
import id.binlocator.domain.usecase.SaveItemUseCase
import id.binlocator.testing.MainDispatcherRule
import id.binlocator.ui.navigation.NavResultKeys
import id.binlocator.ui.text.UiText
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric: `SavedStateHandle.toRoute()` butuh `android.os.Bundle` asli. */
@RunWith(RobolectricTestRunner::class)
class ItemFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val items = FakeItemRepository()
    private val zones = FakeZoneRepository()
    private val racks = FakeRackRepository()
    private lateinit var handle: SavedStateHandle

    private fun viewModel(itemId: Long = ItemFormDestination.NEW): ItemFormViewModel {
        handle = SavedStateHandle(mapOf("itemId" to itemId))
        return ItemFormViewModel(
            handle,
            GetItemUseCase(items),
            ListZonesUseCase(zones),
            ListRacksUseCase(racks),
            SaveItemUseCase(items),
            DeleteItemUseCase(items),
        )
    }

    private fun ItemFormViewModel.fillValid() {
        onAction(ItemFormAction.SkuChanged("MKN-0099"))
        onAction(ItemFormAction.NameChanged("Mi Baru"))
        onAction(ItemFormAction.BarcodeChanged("899000"))
        onAction(ItemFormAction.ZoneSelected(1))
        onAction(ItemFormAction.RackSelected(5))
        onAction(ItemFormAction.LevelChanged("2"))
    }

    @Test
    fun `mode ubah mengisi field dari barang`() = runTest {
        val vm = viewModel(12)
        advanceUntilIdle()

        with(vm.uiState.value) {
            assertTrue(isEdit)
            assertEquals("MKN-0012", sku)
            assertEquals(1L, zoneId)
            assertEquals(5L, rackId)
            assertEquals("2", level)
            assertEquals("A-03-2", locationPreview)
        }
    }

    @Test
    fun `simpan dengan field kosong menampilkan error tanpa request`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onAction(ItemFormAction.LevelChanged("0"))
        vm.onAction(ItemFormAction.SaveClicked)
        advanceUntilIdle()

        val errors = vm.uiState.value.fieldErrors
        assertEquals(ItemField.entries.toSet(), errors.keys)
        assertEquals(UiText.Res(R.string.error_level_range), errors[ItemField.LEVEL])
        assertTrue(items.createCalls.isEmpty())
    }

    @Test
    fun `SKU berspasi ditolak`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValid()
        vm.onAction(ItemFormAction.SkuChanged("MKN 1"))
        vm.onAction(ItemFormAction.SaveClicked)

        assertEquals(UiText.Res(R.string.error_no_spaces), vm.uiState.value.fieldErrors[ItemField.SKU])
    }

    @Test
    fun `ganti zona mengosongkan rak dari zona lain`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValid()

        vm.onAction(ItemFormAction.ZoneSelected(2))

        assertNull(vm.uiState.value.rackId)
        assertEquals(listOf(TestData.rackB01), vm.uiState.value.racksInZone)
    }

    @Test
    fun `simpan berhasil kembali dengan pesan Barang disimpan`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValid()

        vm.effects.test {
            vm.onAction(ItemFormAction.SaveClicked)
            assertEquals(ItemFormEffect.NavigateBackWithMessage(R.string.item_form_saved), awaitItem())
        }
        assertEquals(listOf(ItemDraft("MKN-0099", "Mi Baru", "899000", 5, 2)), items.createCalls)
    }

    @Test
    fun `409 DUPLICATE ditampilkan di field SKU dan snackbar`() = runTest {
        items.saveResult = DomainResult.Failure(
            DomainError.Conflict("DUPLICATE", "SKU sudah dipakai", mapOf("sku" to "SKU sudah dipakai")),
        )
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValid()

        vm.effects.test {
            vm.onAction(ItemFormAction.SaveClicked)
            assertEquals(ItemFormEffect.ShowSnackbar(UiText.Dynamic("SKU sudah dipakai")), awaitItem())
        }
        assertEquals(UiText.Dynamic("SKU sudah dipakai"), vm.uiState.value.fieldErrors[ItemField.SKU])
    }

    @Test
    fun `hapus dengan konfirmasi kembali dengan pesan Barang dihapus`() = runTest {
        val vm = viewModel(12)
        advanceUntilIdle()

        vm.onAction(ItemFormAction.DeleteClicked)
        assertTrue(vm.uiState.value.showDeleteDialog)
        vm.effects.test {
            vm.onAction(ItemFormAction.DeleteConfirmed)
            assertEquals(ItemFormEffect.NavigateBackWithMessage(R.string.item_form_deleted), awaitItem())
        }
        assertEquals(listOf(12L), items.deleteCalls)
    }

    @Test
    fun `kembali dengan perubahan memunculkan dialog buang perubahan`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(ItemFormAction.NameChanged("x"))

        vm.onAction(ItemFormAction.BackClicked)
        assertTrue(vm.uiState.value.showDiscardDialog)

        vm.effects.test {
            vm.onAction(ItemFormAction.DiscardConfirmed)
            assertEquals(ItemFormEffect.NavigateBack, awaitItem())
        }
    }

    @Test
    fun `hasil scan mengisi barcode`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        handle[NavResultKeys.BARCODE] = "8990001"
        advanceUntilIdle()

        assertEquals("8990001", vm.uiState.value.barcode)
    }
}
