package id.binlocator.feature.admin.itemform

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.R
import id.binlocator.testing.hasError
import id.binlocator.testing.str
import id.binlocator.ui.component.DialogTestTags
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ItemFormScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<ItemFormAction>()
    private val filled = ItemFormUiState(
        isEdit = true,
        isLoading = false,
        sku = "MKN-0012",
        name = "Mi Instan Goreng 85g",
        barcode = "899",
        zoneId = 1,
        rackId = 5,
        level = "2",
        zones = PreviewData.zones,
        racks = PreviewData.racks,
        savedName = "Mi Instan Goreng 85g",
    )

    private fun show(state: ItemFormUiState) {
        rule.setContent { ItemFormScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun duplicate_errorTampilDiFieldSku() {
        show(filled.copy(fieldErrors = mapOf(ItemField.SKU to UiText.Dynamic("SKU sudah dipakai"))))

        rule.onNodeWithTag(ItemFormTestTags.SKU).assert(hasError)
        rule.onNodeWithText("SKU sudah dipakai").assertIsDisplayed()
    }

    @Test
    fun pratinjauLokasi_tampil() {
        show(filled)
        rule.onNodeWithText(str(R.string.item_form_location_preview, "A-03-2")).assertIsDisplayed()
    }

    @Test
    fun simpan_mengirimAction() {
        show(filled)
        rule.onNodeWithTag(ItemFormTestTags.SAVE).performClick()
        assertEquals(listOf<ItemFormAction>(ItemFormAction.SaveClicked), actions)
    }

    @Test
    fun dialogHapus_menyebutNamaBarang() {
        show(filled.copy(showDeleteDialog = true))
        rule.onNodeWithText(str(R.string.item_form_delete_text, "Mi Instan Goreng 85g")).assertIsDisplayed()
        rule.onNodeWithTag(DialogTestTags.CONFIRM).performClick()
        assertEquals(listOf<ItemFormAction>(ItemFormAction.DeleteConfirmed), actions)
    }
}
