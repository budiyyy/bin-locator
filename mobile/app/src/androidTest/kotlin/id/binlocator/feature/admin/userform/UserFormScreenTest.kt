package id.binlocator.feature.admin.userform

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import id.binlocator.domain.model.Role
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UserFormScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<UserFormAction>()
    private val edit = UserFormUiState(userId = 2, isLoading = false, username = "picker01", name = "Siti", role = Role.PICKER, savedName = "Siti")

    private fun show(state: UserFormUiState) {
        rule.setContent { UserFormScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun akunSendiri_switchAktifDanPeranNonaktif() {
        show(edit.copy(username = "admin", role = Role.ADMIN, isSelf = true))

        rule.onNodeWithTag(UserFormTestTags.ACTIVE).assertIsNotEnabled()
        rule.onNodeWithTag(UserFormTestTags.ROLE_PICKER).assertIsNotEnabled()
        rule.onNodeWithTag(UserFormTestTags.SELF_HINT).assertIsDisplayed()
    }

    @Test
    fun akunLain_switchAktifMengirimAction() {
        show(edit)
        rule.onNodeWithTag(UserFormTestTags.ACTIVE).assertIsEnabled().performClick()
        assertEquals(listOf<UserFormAction>(UserFormAction.ActiveToggled(false)), actions)
    }

    @Test
    fun usernameTidakBisaDiubahSaatEdit() {
        show(edit)
        rule.onNodeWithTag(UserFormTestTags.USERNAME).assertIsNotEnabled()
    }
}
