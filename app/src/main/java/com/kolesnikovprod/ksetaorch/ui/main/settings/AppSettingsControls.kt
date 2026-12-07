package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.components.GlassDropdown
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.components.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.theme.modelSelectionTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/**
 * Groups settings beneath an accessible heading without owning state.
 * @since 0.4
 */
@Composable
internal fun SettingsSectionFrame(
    theme: KsenaxThemeVisuals,
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = modelSelectionTokens(theme)
    GlassSurface(theme, modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, null, tint = tokens.accent, modifier = Modifier.size(24.dp))
                Text(title, color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
                    fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { heading() })
            }
            content()
        }
    }
}

/**
 * Reflows controls below labels on narrow screens or with enlarged text.
 * @since 0.4
 */
@Composable
internal fun SettingsValueRow(
    theme: KsenaxThemeVisuals,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    control: @Composable () -> Unit,
) {
    val tokens = modelSelectionTokens(theme)
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val stacked = settingsRowIsStacked(maxWidth.value, fontScale)
        val controlWidth = maxWidth * 0.55f
        val labelContent: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, null, tint = tokens.secondary, modifier = Modifier.size(22.dp))
                VerticalDivider(Modifier.height(24.dp), color = tokens.edge.copy(alpha = 0.3f))
                Text(label, color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
                    fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
            }
        }
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                labelContent()
                control()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) { labelContent() }
                Box(Modifier.widthIn(max = controlWidth)) { control() }
            }
        }
    }
}

/**
 * Normal phone rows retain their inline control; genuinely narrow or enlarged
 * content reflows rather than shrinking text or touch targets.
 *
 * @since 0.4
 */
internal fun settingsRowIsStacked(widthDp: Float, fontScale: Float): Boolean =
    widthDp / fontScale.coerceAtLeast(1f) < 250f

/**
 * Separates related rows with a low-contrast continuous rule.
 * @since 0.4
 */
@Composable
internal fun SettingsSectionDivider(color: Color) {
    HorizontalDivider(color = color.copy(alpha = 0.18f))
}

/**
 * Preserves the two-step model menu: opening it never navigates.
 * @since 0.4
 */
@Composable
internal fun SettingsPickerButton(
    theme: KsenaxThemeVisuals,
    value: String,
    onChooseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val choose = stringResource(R.string.settings_choose)
    GlassDropdown(theme = theme, value = value, options = listOf(Unit), selectedOption = null,
        optionLabel = { choose }, onOptionSelected = { onChooseClick() }, modifier = modifier)
}

/**
 * Selects context values by enum identity rather than translated labels.
 * Uses the compact numeric selector without changing model picker widths.
 * @since 0.4
 */
@Composable
internal fun ContextWindowPicker(
    theme: KsenaxThemeVisuals,
    selected: KsenaxContextWindow,
    onSelected: (KsenaxContextWindow) -> Unit,
    modifier: Modifier = Modifier,
) = GlassDropdown(theme = theme, value = selected.label, options = KsenaxContextWindow.entries,
    selectedOption = selected, optionLabel = { it.label }, onOptionSelected = onSelected, modifier = modifier, compact = true)

/**
 * Stable display names used by settings and their callers.
 * @since 0.4
 */
internal val KsenaxTranscribingModel.settingsLabel: String
    get() = when (this) {
        KsenaxTranscribingModel.Gemma -> "Gemma STT"
        KsenaxTranscribingModel.Vosk -> "Vosk"
    }
