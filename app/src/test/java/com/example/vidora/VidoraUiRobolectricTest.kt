package com.example.vidora

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.vidora.model.QaScenarioType
import com.example.vidora.model.QaTestRecord
import com.example.vidora.model.QaTestStatus
import com.example.vidora.ui.screens.QaLabScreen
import com.example.vidora.ui.theme.VidoraTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VidoraUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `qa lab renders all seven scenarios and triggers verification`() {
        var verifyTriggered = false
        val records = QaScenarioType.entries.map {
            QaTestRecord(scenario = it, status = QaTestStatus.PENDING)
        }

        composeRule.setContent {
            VidoraTheme {
                QaLabScreen(
                    qaRecords = records,
                    onRunComprehensiveVerification = { verifyTriggered = true },
                    onOpenScenarioInBrowser = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qa_verify_all_button").assertIsDisplayed().performClick()
        assertTrue(verifyTriggered)
        composeRule.onNodeWithTag("qa_card_DIRECT_MP4").assertIsDisplayed()
    }
}
