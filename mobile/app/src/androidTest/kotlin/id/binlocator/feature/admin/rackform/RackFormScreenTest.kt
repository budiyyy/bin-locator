package id.binlocator.feature.admin.rackform

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.testing.hasError
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RackFormScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<RackFormAction>()
    private val state = RackFormUiState(
        rackId = 5, isLoading = false, zoneId = 1, code = "03", x = "2", y = "1",
        zones = PreviewData.zones, map = PreviewData.map, savedCode = "A-03",
    )

    private fun show(s: RackFormUiState) {
        rule.setContent { RackFormScreen(state = s, onAction = { actions += it }) }
    }

    @Test
    fun duplicate_errorTampilDiFieldKode() {
        show(state.copy(fieldErrors = mapOf(RackField.CODE to UiText.Dynamic("Kode rak 03 sudah ada di zona A"))))
        rule.onNodeWithTag(RackFormTestTags.CODE).assert(hasError)
        rule.onNodeWithText("Kode rak 03 sudah ada di zona A").assertIsDisplayed()
    }

    @Test
    fun simpan_mengirimAction() {
        show(state)
        rule.onNodeWithTag(RackFormTestTags.SAVE).performClick()
        assertEquals(listOf<RackFormAction>(RackFormAction.SaveClicked), actions)
    }
}
