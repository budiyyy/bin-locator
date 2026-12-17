package id.binlocator.feature.scan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.R
import id.binlocator.testing.str
import id.binlocator.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ScanScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<ScanAction>()

    private fun show(state: ScanUiState) {
        rule.setContent { ScanScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun izinDitolakPermanen_menampilkanPenjelasanDanBukaPengaturan() {
        show(ScanUiState(permission = CameraPermission.PermanentlyDenied))

        rule.onNodeWithText(str(R.string.scan_permission_denied)).assertIsDisplayed()
        rule.onNodeWithTag(ScanTestTags.OPEN_SETTINGS).performClick()
        assertEquals(listOf<ScanAction>(ScanAction.OpenSettingsClicked), actions)
    }

    @Test
    fun izinBelumDiberikan_menampilkanAlasan() {
        show(ScanUiState(permission = CameraPermission.Denied))
        rule.onNodeWithText(str(R.string.scan_permission_rationale)).assertIsDisplayed()
        rule.onNodeWithTag(ScanTestTags.GRANT).performClick()
        assertEquals(listOf<ScanAction>(ScanAction.RequestPermissionClicked), actions)
    }

    @Test
    fun izinDiberikan_menampilkanPanduan() {
        show(ScanUiState(permission = CameraPermission.Granted))
        rule.onNodeWithText(str(R.string.scan_guide)).assertIsDisplayed()
    }

    @Test
    fun barcodeTidakDitemukan_tombolScanLagiDanCariManual() {
        show(
            ScanUiState(
                permission = CameraPermission.Granted,
                scannedBarcode = "000",
                notFound = UiText.Dynamic("Barang dengan barcode 000 tidak ditemukan"),
            ),
        )

        rule.onNodeWithText("Barang dengan barcode 000 tidak ditemukan").assertIsDisplayed()
        rule.onNodeWithTag(ScanTestTags.SCAN_AGAIN).performClick()
        rule.onNodeWithTag(ScanTestTags.SEARCH_MANUAL).performClick()
        assertEquals(listOf(ScanAction.ScanAgainClicked, ScanAction.SearchManuallyClicked), actions)
    }

    @Test
    fun tombolTutup_mengirimAction() {
        show(ScanUiState(permission = CameraPermission.Granted))
        rule.onNodeWithTag(ScanTestTags.CLOSE).performClick()
        assertEquals(listOf<ScanAction>(ScanAction.CloseClicked), actions)
    }
}
