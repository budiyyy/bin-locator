package id.binlocator.feature.admin.rackform

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.RackDraft
import id.binlocator.domain.repository.FakeMapRepository
import id.binlocator.domain.repository.FakeRackRepository
import id.binlocator.domain.repository.FakeZoneRepository
import id.binlocator.domain.usecase.DeleteRackUseCase
import id.binlocator.domain.usecase.GetMapUseCase
import id.binlocator.domain.usecase.GetRackUseCase
import id.binlocator.domain.usecase.ListZonesUseCase
import id.binlocator.domain.usecase.SaveRackUseCase
import id.binlocator.testing.MainDispatcherRule
import id.binlocator.ui.text.UiText
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric: `SavedStateHandle.toRoute()` butuh `android.os.Bundle` asli. */
@RunWith(RobolectricTestRunner::class)
class RackFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zones = FakeZoneRepository()
    private val racks = FakeRackRepository()
    private val map = FakeMapRepository()

    private fun viewModel(rackId: Long = RackFormDestination.NEW, zoneId: Long = RackFormDestination.NEW) = RackFormViewModel(
        SavedStateHandle(mapOf("rackId" to rackId, "zoneId" to zoneId)),
        GetRackUseCase(racks),
        ListZonesUseCase(zones),
        GetMapUseCase(map),
        SaveRackUseCase(racks, map),
        DeleteRackUseCase(racks, map),
    )

    private fun outside(zone: String) = RackFormEffect.ShowSnackbar(UiText.Res(R.string.rack_form_cell_outside, listOf(zone)))
    private fun occupied(x: Int, y: Int, rack: String) =
        RackFormEffect.ShowSnackbar(UiText.Res(R.string.rack_form_cell_occupied, listOf(x, y, rack)))

    @Test
    fun `rak baru memilih zona dari argumen, rak lama mengisi field`() = runTest {
        val newVm = viewModel(zoneId = 2)
        val editVm = viewModel(rackId = 5)
        advanceUntilIdle()

        assertEquals(2L, newVm.uiState.value.zoneId)
        with(editVm.uiState.value) {
            assertEquals(1L, zoneId)
            assertEquals("03", code)
            assertEquals(2 to 1, selectedCell)
            assertEquals("A-03", savedCode)
        }
    }

    @Test
    fun `ketuk sel di dalam zona mengisi posisi`() = runTest {
        val vm = viewModel(zoneId = 1)
        advanceUntilIdle()

        vm.onAction(RackFormAction.CellTapped(4, 3))

        assertEquals("4", vm.uiState.value.x)
        assertEquals("3", vm.uiState.value.y)
    }

    @Test
    fun `ketuk sel di luar zona atau sel terisi ditolak`() = runTest {
        val vm = viewModel(zoneId = 1)
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(RackFormAction.CellTapped(8, 0))
            assertEquals(outside("A"), awaitItem())
            vm.onAction(RackFormAction.CellTapped(2, 1))
            assertEquals(occupied(2, 1, "A-03"), awaitItem())
        }
        assertEquals("", vm.uiState.value.x)
    }

    @Test
    fun `simpan mengirim draft dan kembali dengan pesan`() = runTest {
        val vm = viewModel(zoneId = 1)
        advanceUntilIdle()
        vm.onAction(RackFormAction.CodeChanged("5a"))
        vm.onAction(RackFormAction.CellTapped(4, 3))

        vm.effects.test {
            vm.onAction(RackFormAction.SaveClicked)
            assertEquals(RackFormEffect.NavigateBackWithMessage(R.string.rack_form_saved), awaitItem())
        }
        assertEquals(RackDraft(1, "5A", 4, 3), racks.createCalls.single())
        assertEquals(1, map.invalidateCalls)
    }

    @Test
    fun `DUPLICATE ditampilkan di field Kode`() = runTest {
        racks.saveResult = DomainResult.Failure(DomainError.Conflict("DUPLICATE", "Kode rak 03 sudah ada di zona A"))
        val vm = viewModel(zoneId = 1)
        advanceUntilIdle()
        vm.onAction(RackFormAction.CodeChanged("03"))
        vm.onAction(RackFormAction.CellTapped(4, 3))

        vm.onAction(RackFormAction.SaveClicked)
        advanceUntilIdle()

        assertEquals(UiText.Dynamic("Kode rak 03 sudah ada di zona A"), vm.uiState.value.fieldErrors[RackField.CODE])
    }

    @Test
    fun `hapus rak yang masih dipakai menampilkan dialog IN_USE`() = runTest {
        racks.deleteResult = DomainResult.Failure(
            DomainError.Conflict("IN_USE", "Rak masih dipakai oleh 7 barang. Pindahkan barangnya dulu."),
        )
        val vm = viewModel(rackId = 5)
        advanceUntilIdle()

        vm.onAction(RackFormAction.DeleteConfirmed)
        advanceUntilIdle()

        assertEquals(UiText.Dynamic("Rak masih dipakai oleh 7 barang. Pindahkan barangnya dulu."), vm.uiState.value.blockingMessage)
        assertEquals(0, map.invalidateCalls)
    }
}
