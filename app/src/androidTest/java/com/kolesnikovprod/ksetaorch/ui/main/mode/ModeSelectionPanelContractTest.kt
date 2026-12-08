package com.kolesnikovprod.ksetaorch.ui.main.mode

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Native tap/drag paths have one commit; informational previews do not become mode changes. @since 0.4 */
class ModeSelectionPanelContractTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tapKeepsPanelOpenAndDoesNotRepeatCurrentSelection() {
        var selected by mutableStateOf(ChatMode.Basic)
        var commits = 0
        var folderClicks = 0
        compose.setContent {
            ModeSelectionPanel(KsenaxThemeId.SurrealFantasy.visuals, selected,
                { selected = it; commits++ }, "Документы/Проект", { folderClicks++ }, {})
        }
        compose.onNodeWithContentDescription("basic").assertIsSelected().performClick()
        compose.runOnIdle { assertEquals(0, commits) }
        compose.onNodeWithContentDescription("agentic").performClick()
        compose.onNodeWithContentDescription("agentic").assertIsSelected()
        compose.onNodeWithText(ChatMode.Agentic.description).assertExists()
        compose.onNodeWithText("Документы/Проект").assertExists()
        compose.onNodeWithContentDescription("Изменить рабочую папку").performClick()
        compose.runOnIdle { assertEquals(1, commits); assertEquals(1, folderClicks) }
    }

    @Test fun completedDragCommitsOnceAndCancelledDragRestoresSelection() {
        var selected by mutableStateOf(ChatMode.Basic)
        var commits = 0
        compose.setContent {
            ModeSelectionPanel(KsenaxThemeId.SurrealFantasy.visuals, selected,
                { selected = it; commits++ }, "", {}, {})
        }
        val basic = compose.onNodeWithContentDescription("basic").fetchSemanticsNode().boundsInRoot
        val agentic = compose.onNodeWithContentDescription("agentic").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithContentDescription("basic").performTouchInput {
            down(center)
            moveTo(Offset(center.x, center.y + agentic.center.y - basic.center.y), delayMillis = 400)
            up()
        }
        compose.runOnIdle { assertEquals(ChatMode.Agentic, selected); assertEquals(1, commits) }
        compose.onNodeWithContentDescription("agentic").performTouchInput {
            down(center)
            moveTo(Offset(center.x, center.y + basic.center.y - agentic.center.y), delayMillis = 400)
            cancel()
        }
        compose.runOnIdle { assertEquals(ChatMode.Agentic, selected); assertEquals(1, commits) }
        compose.onNodeWithText(ChatMode.Agentic.description).assertExists()
    }

    @Test fun externalModeChangeCancelsAnUncommittedDrag() {
        var selected by mutableStateOf(ChatMode.Basic)
        var commits = 0
        compose.setContent {
            ModeSelectionPanel(KsenaxThemeId.SurrealFantasy.visuals, selected,
                { selected = it; commits++ }, "", {}, {})
        }
        compose.onNodeWithContentDescription("basic").performTouchInput {
            down(center)
            moveTo(Offset(center.x, center.y + height * 0.65f), delayMillis = 200)
        }
        compose.runOnIdle { selected = ChatMode.Temporaric }
        compose.onNodeWithContentDescription("basic").performTouchInput {
            moveTo(Offset(center.x, center.y + height), delayMillis = 200)
            up()
        }
        compose.onNodeWithContentDescription("temporaric").assertIsSelected()
        compose.runOnIdle { assertEquals(ChatMode.Temporaric, selected); assertEquals(0, commits) }
    }
}
