package com.kolesnikovprod.ksetaorch.ui.main.center

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        val path = compose.onNodeWithTag("workspace_path").fetchSemanticsNode().boundsInRoot
        val brand = compose.onNodeWithContentDescription("Информация об OpenKsenax").fetchSemanticsNode().boundsInRoot
        val action = compose.onNodeWithTag("workspace_action").fetchSemanticsNode().boundsInRoot
        assertTrue(path.bottom <= brand.top)
        assertTrue(action.top >= brand.bottom)
        compose.onNodeWithContentDescription("Информация об OpenKsenax")
            .assertHasClickAction().performClick()
        compose.onNodeWithText("Рабочая папка").assertHasClickAction().performClick()
        compose.runOnIdle {
            assertEquals(1, aboutClicks)
            assertEquals(1, folderClicks)
        }
    }

    @Test fun cancellingBrandPressDoesNotOpenAbout() {
        var aboutClicks = 0
        compose.setContent {
            SurrealCenterContent(KsenaxThemeId.SurrealFantasy.visuals, false, false, "", null,
                {}, { aboutClicks++ })
        }
        compose.onNodeWithContentDescription("Информация об OpenKsenax").performTouchInput {
            down(center)
            moveTo(Offset(-100f, -100f))
            up()
        }
        compose.runOnIdle { assertEquals(0, aboutClicks) }
        compose.onNodeWithContentDescription("Информация об OpenKsenax").performClick()
        compose.runOnIdle { assertEquals(1, aboutClicks) }
    }
}
