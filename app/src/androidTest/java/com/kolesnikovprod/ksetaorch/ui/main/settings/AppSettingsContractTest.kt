package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Presentation callbacks without permissions, transfers or runtime side effects.
 * Device execution is deliberately not part of this task.
 *
 * @since 0.4
 */
class AppSettingsContractTest {
    /**
     * Isolated Compose host.
     *
     * @since 0.4
     */
    @get:Rule val compose = createComposeRule()

    /**
     * A model picker still opens its one-action menu before navigation.
     *
     * @since 0.4
     */
    @Test fun modelNavigationRetainsTwoStepContract() {
        var navigations = 0
        compose.setContent { SettingsPickerButton(KsenaxThemeId.SurrealFantasy.visuals, "Vosk", { navigations++ }) }
        compose.onNodeWithText("Vosk").performClick()
        compose.runOnIdle { assertEquals(0, navigations) }
        compose.onNodeWithText("Выбрать").performClick()
        compose.onNodeWithText("Выбрать").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, navigations) }
    }

    /**
     * Context selection emits a typed value exactly once and dismisses the menu.
     *
     * @since 0.4
     */
    @Test fun contextSelectionRemainsTyped() {
        var selection: KsenaxContextWindow? = null
        compose.setContent { ContextWindowPicker(KsenaxThemeId.SurrealFantasy.visuals, KsenaxContextWindow.Tokens4K, { selection = it }) }
        compose.onNodeWithText("4K").performClick()
        compose.onNodeWithText("16K").performClick()
        compose.runOnIdle { assertEquals(KsenaxContextWindow.Tokens16K, selection) }
        compose.onNodeWithText("16K").assertDoesNotExist()
    }

    /**
     * Saving remains disabled when the existing draft is unchanged.
     *
     * @since 0.4
     */
    @Test fun unchangedSettingsDoNotOfferSave() {
        compose.setContent { AppSettingsTopBar(KsenaxThemeId.SurrealFantasy.visuals, false, {}, {}) }
        compose.onNodeWithContentDescription("Сохранить").assertIsNotEnabled()
    }
}
