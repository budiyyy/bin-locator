package id.binlocator.feature.scan

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.repository.FakeItemRepository
import id.binlocator.domain.usecase.GetItemByBarcodeUseCase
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
class ScanViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val items = FakeItemRepository()

    private fun viewModel(pickOnly: Boolean = false) =
        ScanViewModel(SavedStateHandle(mapOf("pickOnly" to pickOnly)), GetItemByBarcodeUseCase(items))

    @Test
    fun `hasil izin dipetakan ke keadaan izin`() {
        val vm = viewModel()
        vm.onAction(ScanAction.PermissionResult(granted = false, permanentlyDenied = true))
        assertEquals(CameraPermission.PermanentlyDenied, vm.uiState.value.permission)
        vm.onAction(ScanAction.PermissionResult(granted = false))
        assertEquals(CameraPermission.Denied, vm.uiState.value.permission)
        vm.onAction(ScanAction.PermissionResult(granted = true))
        assertTrue(vm.uiState.value.isAnalyzing)
    }

    @Test
    fun `barcode terbaca menghentikan analisis, bergetar, lalu membuka detail`() = runTest {
        val vm = viewModel()
        vm.onAction(ScanAction.PermissionResult(granted = true))
        vm.effects.test {
            vm.onAction(ScanAction.BarcodeDetected(" 8991234567890 "))
            assertFalse(vm.uiState.value.isAnalyzing)
            assertEquals(ScanEffect.Vibrate, awaitItem())
            assertEquals(ScanEffect.NavigateToDetail(12), awaitItem())
        }
        assertEquals(listOf("8991234567890"), items.getByBarcodeCalls)
    }

    @Test
    fun `barcode yang sama tidak diproses dua kali`() = runTest {
        val vm = viewModel()
        vm.onAction(ScanAction.PermissionResult(granted = true))
        vm.onAction(ScanAction.BarcodeDetected("899"))
        vm.onAction(ScanAction.BarcodeDetected("899"))
        vm.onAction(ScanAction.BarcodeDetected("123"))
        advanceUntilIdle()

        assertEquals(listOf("899"), items.getByBarcodeCalls)
    }

    @Test
    fun `barcode tidak terdaftar menampilkan pesan, Scan lagi melanjutkan analisis`() = runTest {
        items.getByBarcodeResult = DomainResult.Failure(DomainError.NotFound("Barang dengan barcode 000 tidak ditemukan"))
        val vm = viewModel()
        vm.onAction(ScanAction.PermissionResult(granted = true))
        vm.onAction(ScanAction.BarcodeDetected("000"))
        advanceUntilIdle()

        assertEquals(UiText.Dynamic("Barang dengan barcode 000 tidak ditemukan"), vm.uiState.value.notFound)

        vm.onAction(ScanAction.ScanAgainClicked)
        assertNull(vm.uiState.value.notFound)
        assertTrue(vm.uiState.value.isAnalyzing)
    }

    @Test
    fun `error jaringan bisa dicoba lagi dengan barcode yang sama`() = runTest {
        items.getByBarcodeResult = DomainResult.Failure(DomainError.Network)
        val vm = viewModel()
        vm.onAction(ScanAction.PermissionResult(granted = true))
        vm.onAction(ScanAction.BarcodeDetected("899"))
        advanceUntilIdle()
        assertEquals(UiText.Res(R.string.error_network), vm.uiState.value.error)

        vm.onAction(ScanAction.RetryClicked)
        advanceUntilIdle()
        assertEquals(listOf("899", "899"), items.getByBarcodeCalls)
    }

    @Test
    fun `mode isi barcode mengembalikan hasil tanpa mencari barang`() = runTest {
        val vm = viewModel(pickOnly = true)
        vm.onAction(ScanAction.PermissionResult(granted = true))
        vm.effects.test {
            vm.onAction(ScanAction.BarcodeDetected("899"))
            assertEquals(ScanEffect.Vibrate, awaitItem())
            assertEquals(ScanEffect.ReturnBarcode("899"), awaitItem())
        }
        assertTrue(items.getByBarcodeCalls.isEmpty())
    }

    @Test
    fun `Tutup dan Cari manual kembali, senter bisa di-toggle`() = runTest {
        val vm = viewModel()
        vm.onAction(ScanAction.TorchToggled)
        assertTrue(vm.uiState.value.isTorchOn)
        vm.effects.test {
            vm.onAction(ScanAction.CloseClicked)
            assertEquals(ScanEffect.NavigateBack, awaitItem())
            vm.onAction(ScanAction.SearchManuallyClicked)
            assertEquals(ScanEffect.NavigateBack, awaitItem())
            vm.onAction(ScanAction.OpenSettingsClicked)
            assertEquals(ScanEffect.OpenAppSettings, awaitItem())
        }
    }
}
