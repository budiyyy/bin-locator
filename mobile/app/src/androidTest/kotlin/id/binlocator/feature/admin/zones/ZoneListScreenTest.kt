package id.binlocator.feature.admin.zones

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.R
import id.binlocator.testing.str
import id.binlocator.ui.component.StateTestTags
import id.binlocator.ui.preview.PreviewData
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ZoneListScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<ZoneListAction>()

    private fun show(state: ZoneListUiState) {
        rule.setContent { ZoneListScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun memuat_danKosong() {
        show(ZoneListUiState(isLoading = false))
        rule.onNodeWithText(str(R.string.zone_list_empty)).assertIsDisplayed()
    }

    @Test
    fun konten_denahDanJumlahRak_danKlikZona() {
        show(ZoneListUiState(isLoading = false, zones = PreviewData.zones, map = PreviewData.map))

        rule.onNodeWithTag(ZoneListTestTags.MAP).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.zone_list_rack_count, 3)).assertIsDisplayed()
        rule.onNodeWithText("Makanan Kering").performClick()
        assertEquals(listOf<ZoneListAction>(ZoneListAction.ZoneClicked(1)), actions)
    }

    @Test
    fun tombolTambah_mengirimAction() {
        show(ZoneListUiState(isLoading = true))
        rule.onNodeWithTag(StateTestTags.LOADING).assertIsDisplayed()
        rule.onNodeWithTag(ZoneListTestTags.ADD).performClick()
        assertEquals(listOf<ZoneListAction>(ZoneListAction.AddClicked), actions)
    }
}
