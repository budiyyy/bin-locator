package id.binlocator.feature.admin.zoneform

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.R
import id.binlocator.testing.str
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ZoneFormScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<ZoneFormAction>()
    private val state = ZoneFormUiState(
        zoneId = 1, isLoading = false, code = "A", name = "Makanan Kering",
        x = "0", y = "0", width = "7", height = "5", map = PreviewData.map, racks = PreviewData.racks,
        savedCode = "A", savedName = "Makanan Kering",
    )

    private fun show(s: ZoneFormUiState) {
        rule.setContent { ZoneFormScreen(state = s, onAction = { actions += it }) }
    }

    @Test
    fun areaBertumpuk_ditandai() {
        show(state)
        rule.onNodeWithTag(ZoneFormTestTags.OVERLAP).assertIsDisplayed()
    }

    @Test
    fun inUse_menampilkanDialogPesanServer() {
        show(state.copy(blockingMessage = UiText.Dynamic("Zona masih memiliki 2 rak. Hapus atau pindahkan raknya dulu.")))
        rule.onNodeWithText("Zona masih memiliki 2 rak. Hapus atau pindahkan raknya dulu.").assertIsDisplayed()
    }

    @Test
    fun daftarRak_danTambahRak() {
        show(state)
        rule.onNodeWithText(str(R.string.zone_form_rack_item_count, 7)).assertExists()
        rule.onNodeWithTag(ZoneFormTestTags.ADD_RACK).performClick()
        assertEquals(listOf<ZoneFormAction>(ZoneFormAction.AddRackClicked), actions)
    }
}
