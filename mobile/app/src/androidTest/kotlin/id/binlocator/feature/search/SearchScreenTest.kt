package id.binlocator.feature.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.R
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.Location
import id.binlocator.domain.model.RackRef
import id.binlocator.domain.model.ZoneRef
import id.binlocator.testing.str
import id.binlocator.ui.navigation.AppTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SearchScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<SearchAction>()
    private val item = Item(12, "MKN-0012", "Mi Instan Goreng 85g", "899", Location(ZoneRef(1, "A", "Kering"), RackRef(5, "03"), 2))

    private fun show(state: SearchUiState) {
        rule.setContent { SearchScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun hasilTampil_denganNamaSkuDanLokasi_danKlikMembukaDetail() {
        show(SearchUiState(query = "mi", results = listOf(item), searchedQuery = "mi"))

        rule.onNodeWithText("Mi Instan Goreng 85g").assertIsDisplayed()
        rule.onNodeWithText("MKN-0012").assertIsDisplayed()
        rule.onNodeWithText("A-03-2").assertIsDisplayed()
        rule.onNodeWithText("Mi Instan Goreng 85g").performClick()
        assertEquals(listOf<SearchAction>(SearchAction.ItemClicked(12)), actions)
    }

    @Test
    fun tidakAdaHasil_menampilkanBarangTidakDitemukan() {
        show(SearchUiState(query = "xyz", searchedQuery = "xyz"))
        rule.onNodeWithText(str(R.string.search_not_found)).assertIsDisplayed()
    }

    @Test
    fun kolomKosong_menampilkanPetunjuk() {
        show(SearchUiState())
        rule.onNodeWithText(str(R.string.search_hint)).assertIsDisplayed()
    }

    @Test
    fun tombolHapusDanScan_mengirimAction() {
        show(SearchUiState(query = "mi"))
        rule.onNodeWithTag(SearchTestTags.CLEAR).performClick()
        rule.onNodeWithTag(SearchTestTags.SCAN).performClick()
        assertEquals(listOf(SearchAction.ClearClicked, SearchAction.ScanClicked), actions)
    }

    @Test
    fun picker_tidakMelihatNavigationBar() {
        show(SearchUiState())
        rule.onNodeWithTag(AppTestTags.NAV_BAR).assertDoesNotExist()
    }
}
