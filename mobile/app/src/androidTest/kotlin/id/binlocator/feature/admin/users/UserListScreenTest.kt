package id.binlocator.feature.admin.users

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.ui.preview.PreviewData
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UserListScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<UserListAction>()

    private fun show(state: UserListUiState) {
        rule.setContent { UserListScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun barisMenampilkanStatusNonaktif_danFilterMengirimAction() {
        show(UserListUiState(isLoading = false, users = PreviewData.users))

        rule.onNodeWithText("picker02 · Nonaktif").assertIsDisplayed()
        rule.onNodeWithTag(UserListTestTags.filter(StatusFilter.INACTIVE)).performClick()
        assertEquals(listOf<UserListAction>(UserListAction.FilterSelected(StatusFilter.INACTIVE)), actions)
    }
}
