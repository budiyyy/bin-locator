package id.binlocator.feature.admin.items

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.R
import id.binlocator.testing.str
import id.binlocator.ui.component.StateTestTags
import id.binlocator.ui.preview.PreviewData
import id.binlocator.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ItemListScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<ItemListAction>()

    private fun show(state: ItemListUiState) {
        rule.setContent { ItemListScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun memuat_menampilkanIndikator() {
        show(ItemListUiState(isLoading = true))
        rule.onNodeWithTag(StateTestTags.LOADING).assertIsDisplayed()
    }

    @Test
    fun kosong_menampilkanBelumAdaBarang_danTombolTambah() {
        show(ItemListUiState(isLoading = false))
        rule.onNodeWithText(str(R.string.item_list_empty)).assertIsDisplayed()
        rule.onNodeWithTag(ItemListTestTags.EMPTY_ADD).performClick()
        assertEquals(listOf<ItemListAction>(ItemListAction.AddClicked), actions)
    }

    @Test
    fun error_retryMengirimAction() {
        show(ItemListUiState(isLoading = false, error = UiText.Dynamic("Gagal memuat")))
        rule.onNodeWithTag(StateTestTags.RETRY).performClick()
        assertEquals(listOf<ItemListAction>(ItemListAction.RetryClicked), actions)
    }

    @Test
    fun konten_barisBerisiNamaSkuLokasi_danKlikMembukaForm() {
        show(ItemListUiState(isLoading = false, items = PreviewData.items.take(1)))

        rule.onNodeWithText("MKN-0012").assertIsDisplayed()
        rule.onNodeWithText("A-03-2").assertIsDisplayed()
        rule.onNodeWithText("Mi Instan Goreng 85g").performClick()
        assertEquals(listOf<ItemListAction>(ItemListAction.ItemClicked(12)), actions)
    }
}
