package id.binlocator.feature.detail

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.Location
import id.binlocator.domain.model.RackRef
import id.binlocator.domain.model.ZoneRef
import id.binlocator.ui.component.LocationBadgeTestTags
import id.binlocator.ui.component.StateTestTags
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ItemDetailScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<ItemDetailAction>()
    private val item = Item(12, "MKN-0012", "Mi Instan Goreng 85g", "899", Location(ZoneRef(1, "A", "Makanan Kering"), RackRef(5, "03"), 2))

    private fun show(state: ItemDetailUiState) {
        rule.setContent { ItemDetailScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun kodeLokasiBesarTampil_denganDeskripsiPerBagian() {
        show(ItemDetailUiState(isLoading = false, item = item, map = PreviewData.map))

        rule.onNodeWithTag(LocationBadgeTestTags.CODE).assertIsDisplayed()
        rule.onNodeWithText("A-03-2").assertIsDisplayed()
        rule.onNodeWithContentDescription("Zona A, Rak 03, Level 2").assertIsDisplayed()
        rule.onNodeWithTag(ItemDetailTestTags.ROUTE_SUMMARY).assertExists()
    }

    @Test
    fun denahGagal_kodeLokasiTetapTampil_danCobaLagiMengirimAction() {
        show(ItemDetailUiState(isLoading = false, item = item, mapError = UiText.Dynamic("Gagal memuat denah")))

        rule.onNodeWithText("A-03-2").assertIsDisplayed()
        rule.onNodeWithText("Gagal memuat denah").assertExists()
        rule.onNodeWithTag(ItemDetailTestTags.MAP_RETRY).performClick()
        assertEquals(listOf<ItemDetailAction>(ItemDetailAction.RetryMapClicked), actions)
    }

    @Test
    fun memuat_menampilkanIndikator() {
        show(ItemDetailUiState(isLoading = true))
        rule.onNodeWithTag(StateTestTags.LOADING).assertIsDisplayed()
    }

    @Test
    fun barangTidakAda_pesanDanTombolKembali() {
        show(ItemDetailUiState(isLoading = false, isNotFound = true, error = UiText.Dynamic("Barang tidak ditemukan")))

        rule.onNodeWithText("Barang tidak ditemukan").assertIsDisplayed()
        rule.onNodeWithTag(ItemDetailTestTags.NOT_FOUND_BACK).performClick()
        assertEquals(listOf<ItemDetailAction>(ItemDetailAction.BackClicked), actions)
    }
}
