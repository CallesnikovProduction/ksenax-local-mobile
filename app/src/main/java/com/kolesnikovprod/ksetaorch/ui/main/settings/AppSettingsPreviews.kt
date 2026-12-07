package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals

/**
 * Container and font-scale fixtures, without ViewModel, network or runtime.
 *
 * @since 0.4
 */
@Preview(name = "App Settings - Portrait", widthDp = 393, heightDp = 852)
@Preview(name = "App Settings - Small Portrait", widthDp = 320, heightDp = 568)
@Preview(name = "App Settings - Landscape", widthDp = 852, heightDp = 393)
@Preview(name = "App Settings - Compact Landscape", widthDp = 800, heightDp = 360)
@Preview(name = "App Settings - Large Font", widthDp = 360, heightDp = 800, fontScale = 1.5f)
@Composable
private fun AppSettingsPreview() = SettingsPreviewContent(false)

/**
 * Unsaved caller state must remain visibly distinct from saved settings.
 *
 * @since 0.4
 */
@Preview(name = "App Settings - Unsaved Changes", widthDp = 393, heightDp = 852)
@Composable
private fun UnsavedAppSettingsPreview() = SettingsPreviewContent(true)

/**
 * Alternate existing theme uses its own derived glass colors.
 *
 * @since 0.4
 */
@Preview(name = "App Settings - Alternate Theme", widthDp = 360, heightDp = 800)
@Composable
private fun AlternateAppSettingsPreview() = SettingsPreviewContent(false, KsenaxThemeId.CozyCode)

/**
 * Preview-only selection values; no production defaults are changed.
 *
 * @since 0.4
 */
@Composable
private fun SettingsPreviewContent(changed: Boolean, theme: KsenaxThemeId = KsenaxThemeId.SurrealFantasy) {
    val saved = KsenaxAppSettingsSnapshot(transcribingModel = KsenaxTranscribingModel.Vosk,
        responseModel = KsenaxSupportedTextModel.FunctionGemma, themeId = theme)
    AppSettingsScreen(theme.visuals, KsenaxSettingsUiState(saved,
        if (changed) saved.copy(contextWindow = KsenaxContextWindow.Tokens16K) else saved),
        {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}
