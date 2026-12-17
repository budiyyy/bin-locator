package id.binlocator.ui.component

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StateComponentsTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun errorState_menampilkanPesan_danRetryMemanggilCallback() {
        var retried = 0
        rule.setContent { ErrorState(message = "Gagal memuat", onRetry = { retried++ }) }

        rule.onNodeWithText("Gagal memuat").assertIsDisplayed()
        rule.onNodeWithTag(StateTestTags.RETRY).performClick()
        assertEquals(1, retried)
    }

    @Test
    fun emptyState_menampilkanTeks() {
        rule.setContent { EmptyState(text = "Belum ada data") }
        rule.onNodeWithTag(StateTestTags.EMPTY).assertIsDisplayed()
        rule.onNodeWithText("Belum ada data").assertIsDisplayed()
    }
}
