package com.example.uchetdohodapro

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class PreloadedScreensTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun preparedHelpCanOpenCloseAndReopen() {
        compose.waitUntil(20_000) {
            compose.onAllNodesWithContentDescription("Открыть подсказки").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Открыть подсказки").assertIsDisplayed().performClick()
        compose.onNodeWithText("Подсказки").assertIsDisplayed()
        compose.onNodeWithContentDescription("Закрыть подсказки").performClick()
        compose.onNodeWithText("Подсказки").assertDoesNotExist()
        compose.onNodeWithContentDescription("Открыть подсказки").performClick()
        compose.onNodeWithText("Подсказки").assertIsDisplayed()
    }
}
