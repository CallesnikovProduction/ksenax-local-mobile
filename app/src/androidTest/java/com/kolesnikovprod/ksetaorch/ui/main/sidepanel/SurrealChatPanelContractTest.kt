package com.kolesnikovprod.ksetaorch.ui.main.sidepanel

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import com.kolesnikovprod.ksetaorch.ui.main.model.KsenaxChat
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Checks controlled selection, menu isolation and retained footer callbacks. @since 0.4 */
class SurrealChatPanelContractTest {
    @get:Rule val compose = createComposeRule()
    @Test fun menuDoesNotSelectChatAndFooterKeepsItsActions() {
        val chat = KsenaxChat(42, ChatMode.Agentic, "Рабочий проект", emptyList())
        var selected = 0
        var renamed = 0
        var created = 0
        var settings = 0
        compose.setContent {
            SurrealChatPanel(KsenaxThemeId.SurrealFantasy.visuals, listOf(chat), 42, ChatMode.Agentic,
                {}, { selected++ }, { renamed++ }, {}, { created++ }, { settings++ })
        }
        compose.onNodeWithText(chat.title).assertIsSelected()
        compose.onNodeWithContentDescription("Действия с чатом «Рабочий проект»").performClick()
        compose.onNodeWithText("Переименовать чат").performClick()
        compose.onNodeWithText("Новый чат").performClick()
        compose.onNodeWithContentDescription("Настройки").performClick()
        compose.runOnIdle {
            assertEquals(0, selected)
            assertEquals(1, renamed)
            assertEquals(1, created)
            assertEquals(1, settings)
        }
    }
}
