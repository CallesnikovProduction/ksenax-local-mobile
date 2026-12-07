package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.ModelSelectionItem
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.ModelSelectionScreenTemplate
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals

/**
 * Response-model projection. Selection and installation commands stay with the caller.
 *
 * @since 0.4
 */
@Composable
fun SupportedModelsScreen(
    theme: KsenaxThemeVisuals, onBackClick: () -> Unit, selectedModel: KsenaxSupportedTextModel?,
    isGemmaInstalled: Boolean, isFunctionGemmaInstalled: Boolean,
    onModelClick: (KsenaxSupportedTextModel) -> Unit, modifier: Modifier = Modifier,
) {
    ModelSelectionScreenTemplate(stringResource(R.string.model_selection_response_title),
        supportedModelItems(selectedModel, isGemmaInstalled, isFunctionGemmaInstalled),
        theme, onBackClick, onModelClick, onModelClick, modifier)
}

/**
 * Projects response metadata and independent availability into display items.
 *
 * @since 0.4
 */
internal fun supportedModelItems(selected: KsenaxSupportedTextModel?, gemmaInstalled: Boolean, functionInstalled: Boolean) =
    KsenaxSupportedTextModel.entries.map { model ->
        val installed = when (model) {
            KsenaxSupportedTextModel.Gemma -> gemmaInstalled
            KsenaxSupportedTextModel.FunctionGemma -> functionInstalled
        }
        ModelSelectionItem(model, model.title, model.description, selected == model && installed, installed)
    }
