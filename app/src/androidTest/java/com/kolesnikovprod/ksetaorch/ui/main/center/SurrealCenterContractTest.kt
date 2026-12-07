package com.kolesnikovprod.ksetaorch.ui.main.center

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Presentation callbacks and complete-text semantics; no model, About dialog or SAF. @since 0.4 */
class SurrealCenterContractTest {
    @get:Rule val compose = createComposeRule()

    @Test fun brandAndFolderKeepDistinctCallbacksAndPhraseKeepsWholeText() {
        val theme = KsenaxThemeId.SurrealFantasy.visuals
        var aboutClicks = 0
        var folderClicks = 0
        compose.setContent {
            SurrealCenterContent(theme, false, true, "Документы / Проект", null,
                { folderClicks++ }, { aboutClicks++ })
        }
        compose.onNodeWithText(theme.typingPhrases.first()).assertExists()
        compose.onNodeWithContentDescription("Информация об OpenKsenax")
            .assertHasClickAction().performClick()
        compose.onNodeWithText("Рабочая папка").assertHasClickAction().performClick()
        compose.runOnIdle {
            assertEquals(1, aboutClicks)
            assertEquals(1, folderClicks)
        }
    }
}
