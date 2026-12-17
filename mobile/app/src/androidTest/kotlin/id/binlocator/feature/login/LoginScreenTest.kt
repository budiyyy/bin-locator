package id.binlocator.feature.login

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import id.binlocator.ui.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LoginScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<LoginAction>()

    private fun show(state: LoginUiState) {
        rule.setContent { LoginScreen(state = state, onAction = { actions += it }) }
    }

    @Test
    fun fieldKosong_tombolMasukNonaktif() {
        show(LoginUiState(username = "picker01", password = ""))
        rule.onNodeWithTag(LoginTestTags.SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun fieldTerisi_tombolMasukAktif_danMengirimAction() {
        show(LoginUiState(username = "picker01", password = "rahasia123"))
        rule.onNodeWithTag(LoginTestTags.SUBMIT).assertIsEnabled().performClick()
        assertEquals(listOf<LoginAction>(LoginAction.SubmitClicked), actions)
    }

    @Test
    fun sedangMengirim_tombolNonaktif() {
        show(LoginUiState(username = "picker01", password = "rahasia123", isSubmitting = true))
        rule.onNodeWithTag(LoginTestTags.SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun invalidCredentials_pesanTampil() {
        show(LoginUiState(username = "picker01", error = UiText.Dynamic("Username atau password salah")))
        rule.onNodeWithText("Username atau password salah").assertIsDisplayed()
    }

    @Test
    fun mengetikUsername_mengirimAction() {
        show(LoginUiState())
        rule.onNodeWithTag(LoginTestTags.USERNAME).performTextInput("a")
        assertEquals(listOf<LoginAction>(LoginAction.UsernameChanged("a")), actions)
    }
}
