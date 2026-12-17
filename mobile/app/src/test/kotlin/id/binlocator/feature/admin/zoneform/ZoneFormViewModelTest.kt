package id.binlocator.feature.admin.zoneform

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.ZoneDraft
import id.binlocator.domain.repository.FakeMapRepository
import id.binlocator.domain.repository.FakeRackRepository
import id.binlocator.domain.repository.FakeZoneRepository
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.DeleteZoneUseCase
import id.binlocator.domain.usecase.GetMapUseCase
import id.binlocator.domain.usecase.GetZoneUseCase
import id.binlocator.domain.usecase.ListRacksUseCase
import id.binlocator.domain.usecase.SaveZoneUseCase
import id.binlocator.testing.MainDispatcherRule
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
class ZoneFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zones = FakeZoneRepository()
    private val racks = FakeRackRepository()
    private val map = FakeMapRepository()

    private fun viewModel(zoneId: Long = ZoneFormDestination.NEW) = ZoneFormViewModel(
        SavedStateHandle(mapOf("zoneId" to zoneId)),
        GetZoneUseCase(zones),
        ListRacksUseCase(racks),
        GetMapUseCase(map),
        SaveZoneUseCase(zones, map),
        DeleteZoneUseCase(zones, map),
    )

    @Test
    fun `mode ubah mengisi field dan rak zona itu`() = runTest {
        val vm = viewModel(1)
        advanceUntilIdle()

        with(vm.uiState.value) {
            assertEquals("A", code)
            assertEquals("6", width)
            assertEquals(listOf(TestData.rackA03, TestData.rackA04), racks)
        }
        assertEquals(listOf<Long?>(1L), racks.listCalls)
    }

    @Test
    fun `area yang bertumpuk dengan zona lain ditandai`() = runTest {
        val vm = viewModel(1)
        advanceUntilIdle()

        vm.onAction(ZoneFormAction.WidthChanged("8"))

        assertEquals(listOf("B"), vm.uiState.value.overlappingZoneCodes)
    }

    @Test
    fun `validasi kode dan ukuran area`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(ZoneFormAction.CodeChanged("a-1"))
        vm.onAction(ZoneFormAction.NameChanged("Baru"))
        vm.onAction(ZoneFormAction.XChanged("190"))
        vm.onAction(ZoneFormAction.YChanged("0"))
        vm.onAction(ZoneFormAction.WidthChanged("20"))
        vm.onAction(ZoneFormAction.HeightChanged("2"))

        vm.onAction(ZoneFormAction.SaveClicked)

        val errors = vm.uiState.value.fieldErrors
        assertEquals(UiText.Res(R.string.error_code_format), errors[ZoneField.CODE])
        assertEquals(UiText.Res(R.string.error_size_range), errors[ZoneField.WIDTH])
        assertTrue(zones.createCalls.isEmpty())
    }

    @Test
    fun `simpan zona baru membuang cache denah dan kembali dengan pesan`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(ZoneFormAction.CodeChanged("c"))
        vm.onAction(ZoneFormAction.NameChanged("Kebutuhan Rumah"))
        vm.onAction(ZoneFormAction.XChanged("0"))
        vm.onAction(ZoneFormAction.YChanged("5"))
        vm.onAction(ZoneFormAction.WidthChanged("10"))
        vm.onAction(ZoneFormAction.HeightChanged("3"))

        vm.effects.test {
            vm.onAction(ZoneFormAction.SaveClicked)
            assertEquals(ZoneFormEffect.NavigateBackWithMessage(R.string.zone_form_saved), awaitItem())
        }
        assertEquals(ZoneDraft("C", "Kebutuhan Rumah", GridArea(0, 5, 10, 3)), zones.createCalls.single())
        assertEquals(1, map.invalidateCalls)
    }

    @Test
    fun `GRID_CONFLICT ditampilkan lewat snackbar`() = runTest {
        zones.saveResult = DomainResult.Failure(DomainError.Conflict("GRID_CONFLICT", "Area zona bertumpuk dengan zona B"))
        val vm = viewModel(1)
        advanceUntilIdle()

        vm.effects.test {
            vm.onAction(ZoneFormAction.SaveClicked)
            assertEquals(ZoneFormEffect.ShowSnackbar(UiText.Dynamic("Area zona bertumpuk dengan zona B")), awaitItem())
        }
    }

    @Test
    fun `hapus zona yang masih punya rak menampilkan dialog IN_USE`() = runTest {
        zones.deleteResult = DomainResult.Failure(
            DomainError.Conflict("IN_USE", "Zona masih memiliki 2 rak. Hapus atau pindahkan raknya dulu."),
        )
        val vm = viewModel(1)
        advanceUntilIdle()

        vm.onAction(ZoneFormAction.DeleteClicked)
        vm.onAction(ZoneFormAction.DeleteConfirmed)
        advanceUntilIdle()

        assertEquals(
            UiText.Dynamic("Zona masih memiliki 2 rak. Hapus atau pindahkan raknya dulu."),
            vm.uiState.value.blockingMessage,
        )
        vm.onAction(ZoneFormAction.MessageDismissed)
        assertNull(vm.uiState.value.blockingMessage)
    }

    @Test
    fun `tambah rak dan klik rak membuka form rak dengan zona ini`() = runTest {
        val vm = viewModel(1)
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(ZoneFormAction.AddRackClicked)
            assertEquals(ZoneFormEffect.NavigateToRackForm(null, 1), awaitItem())
            vm.onAction(ZoneFormAction.RackClicked(5))
            assertEquals(ZoneFormEffect.NavigateToRackForm(5, 1), awaitItem())
        }
    }
}
