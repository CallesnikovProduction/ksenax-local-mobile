package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.ModelSelectionItem
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.ModelSelectionScreenTemplate
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals

/**
 * Voice-model projection preserving experimental metadata and the existing install flow.
 *
 * @since 0.4
 */
@Composable
fun TranscribingSettingsScreen(
    theme: KsenaxThemeVisuals, onBackClick: () -> Unit, selectedModel: KsenaxTranscribingModel?,
    isGemmaInstalled: Boolean, isVoskInstalled: Boolean,
    onModelClick: (KsenaxTranscribingModel) -> Unit, modifier: Modifier = Modifier,
) {
    ModelSelectionScreenTemplate(stringResource(R.string.model_selection_voice_title),
        transcribingModelItems(selectedModel, isGemmaInstalled, isVoskInstalled),
        theme, onBackClick, onModelClick, onModelClick, modifier)
}

/**
 * Projects voice metadata without changing confirmed selection or experimental status.
 *
 * @since 0.4
 */
internal fun transcribingModelItems(selected: KsenaxTranscribingModel?, gemmaInstalled: Boolean, voskInstalled: Boolean) =
    KsenaxTranscribingModel.entries.map { model ->
        val installed = when (model) {
            KsenaxTranscribingModel.Gemma -> gemmaInstalled
            KsenaxTranscribingModel.Vosk -> voskInstalled
        }
        ModelSelectionItem(model, model.title, model.description, selected == model && installed, installed,
            badge = model.experimentalLabel)
    }
