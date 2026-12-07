package com.kolesnikovprod.ksetaorch.ui.main.settings.templates

import androidx.compose.ui.test.assertIsSelected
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
 * Contract fixtures without downloads or runtime; device execution requires permission.
 *
 * @since 0.4
 */
class ModelSelectionContractTest {
    /**
     * Isolated Compose activity.
     *
     * @since 0.4
     */
    @get:Rule val compose = createComposeRule()

    /**
     * A nested download action must not trigger the parent selection action.
     *
     * @since 0.4
     */
    @Test fun downloadAndSelectionAreIndependent() {
        var selections = 0
        var downloads = 0
        compose.setContent {
            ModelSelectionScreenTemplate("Choose response model",
                listOf(ModelSelectionItem("pending", "Pending model", "Description", false, false)),
                KsenaxThemeId.SurrealFantasy.visuals, {}, { selections++ }, { downloads++ })
        }
        compose.onNodeWithContentDescription("Скачать Pending model").performClick()
        compose.runOnIdle { assertEquals(0, selections); assertEquals(1, downloads) }
    }

    /**
     * Selection is rendered from the caller's state without an implicit command.
     *
     * @since 0.4
     */
    @Test fun installedSelectionHasSemanticsAndNoDownload() {
        var selections = 0
        compose.setContent {
            ModelSelectionScreenTemplate("Choose voice model",
                listOf(ModelSelectionItem("ready", "Installed model", "Description", true, true)),
                KsenaxThemeId.SurrealFantasy.visuals, {}, { selections++ }, {})
        }
        compose.onNodeWithText("Installed model").assertIsSelected().performClick()
        compose.onNodeWithContentDescription("Скачать Installed model").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, selections) }
    }
}
