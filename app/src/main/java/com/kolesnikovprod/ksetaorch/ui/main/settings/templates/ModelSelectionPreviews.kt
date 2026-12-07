package com.kolesnikovprod.ksetaorch.ui.main.settings.templates

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.kolesnikovprod.ksetaorch.ui.main.settings.*
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals

/**
 * Both response layouts with an unavailable and an installed model.
 *
 * @since 0.4
 */
@Preview(name = "Response portrait", widthDp = 393, heightDp = 852)
@Preview(name = "Response landscape", widthDp = 852, heightDp = 393)
@Composable
private fun ResponseSelectionPreview() {
    SupportedModelsScreen(KsenaxThemeId.SurrealFantasy.visuals, {}, KsenaxSupportedTextModel.FunctionGemma,
        false, true, {})
}

/**
 * Both voice layouts retaining the experimental badge.
 *
 * @since 0.4
 */
@Preview(name = "Voice portrait", widthDp = 393, heightDp = 852)
@Preview(name = "Voice landscape", widthDp = 852, heightDp = 393)
@Composable
private fun VoiceSelectionPreview() {
    TranscribingSettingsScreen(KsenaxThemeId.SurrealFantasy.visuals, {}, KsenaxTranscribingModel.Vosk,
        false, true, {})
}

/**
 * Narrow container, large text and an alternate theme.
 *
 * @since 0.4
 */
@Preview(name = "Small phone", widthDp = 320, heightDp = 568, fontScale = 1.5f)
@Composable
private fun SmallSelectionPreview() {
    TranscribingSettingsScreen(KsenaxThemeId.CozyCode.visuals, {}, null, false, false, {})
}

/**
 * Scrollable catalogue stress case, never a production data source.
 *
 * @since 0.4
 */
@Preview(name = "Long catalogue", widthDp = 800, heightDp = 360, fontScale = 1.3f)
@Composable
private fun LongSelectionPreview() {
    ModelSelectionScreenTemplate("Choose response model", List(12) {
        ModelSelectionItem(it, "Long model title with extended context $it",
            "Long description that must remain readable and scroll without crossing the decorative ribbon.",
            it == 2, it % 2 == 0)
    }, KsenaxThemeId.SurrealFantasy.visuals, {}, {}, {})
}
