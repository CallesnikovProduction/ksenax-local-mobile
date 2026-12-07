package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.main.settings.components.SettingsAtmosphericBackground
import com.kolesnikovprod.ksetaorch.ui.main.settings.components.SettingsAppearanceCard
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.components.GlassActionPill
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.theme.modelSelectionTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/**
 * Adaptive settings presentation. Draft, persistence, permissions and navigation
 * remain caller-owned; resizing never issues a command or changes a setting.
 *
 * @since 0.4
 */
@Composable
fun AppSettingsScreen(
    theme: KsenaxThemeVisuals,
    state: KsenaxSettingsUiState,
    onBackRequested: () -> Unit,
    onSaveClick: () -> Unit,
    onThemeSwitcherClick: () -> Unit,
    onVoiceModelPickerClick: () -> Unit,
    onResponseModelPickerClick: () -> Unit,
    onContextWindowSelected: (KsenaxContextWindow) -> Unit,
    onPermissionsClick: () -> Unit,
    onDismissExitConfirmation: () -> Unit,
    onDiscardAndExit: () -> Unit,
    onSaveAndExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = modelSelectionTokens(theme)
    CompositionLocalProvider(LocalTextStyle provides TextStyle(
        fontFamily = KsenaxFontFamily.MANROPE, fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.sp,
    )) {
        BoxWithConstraints(modifier.fillMaxSize().background(tokens.background).safeDrawingPadding()) {
            val wide = settingsUseTwoColumns(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
            SettingsAtmosphericBackground(theme, wide, Modifier.matchParentSize())
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 10.dp, bottom = if (wide) 64.dp else 140.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.widthIn(max = 1100.dp).fillMaxWidth()) {
                    AppSettingsTopBar(theme, state.hasUnsavedChanges, onBackRequested, onSaveClick,
                        Modifier.fillMaxWidth())
                    Column(Modifier.fillMaxWidth().padding(top = if (wide) 4.dp else 54.dp,
                        start = if (wide) 56.dp else 0.dp, end = if (wide) 56.dp else 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.settings_title), color = tokens.text, fontSize = 30.sp,
                            lineHeight = 38.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text(stringResource(R.string.settings_subtitle), color = tokens.secondary,
                            textAlign = TextAlign.Center)
                    }
                }
                SettingsSaveStatus(theme, state.hasUnsavedChanges)
                SettingsAppearanceCard(theme, onThemeSwitcherClick, Modifier.widthIn(max = 1100.dp).fillMaxWidth())
                if (wide) {
                    Row(Modifier.widthIn(max = 1100.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        ModelSettingsSection(theme, state, onVoiceModelPickerClick, onResponseModelPickerClick, Modifier.weight(1f))
                        BehaviorSettingsSection(theme, state, onContextWindowSelected, onPermissionsClick, Modifier.weight(1f))
                    }
                } else {
                    ModelSettingsSection(theme, state, onVoiceModelPickerClick, onResponseModelPickerClick,
                        Modifier.widthIn(max = 1100.dp).fillMaxWidth())
                    BehaviorSettingsSection(theme, state, onContextWindowSelected, onPermissionsClick,
                        Modifier.widthIn(max = 1100.dp).fillMaxWidth())
                }
            }
        }
        if (state.isExitConfirmationVisible) {
            SettingsExitConfirmationDialog(theme, onDismissExitConfirmation, onDiscardAndExit, onSaveAndExit)
        }
    }
}

/**
 * Uses actual content constraints, retaining room for large text in both sections.
 *
 * @since 0.4
 */
internal fun settingsUseTwoColumns(widthDp: Float, heightDp: Float, fontScale: Float): Boolean =
    widthDp >= 700f && widthDp > heightDp * 1.2f && widthDp / fontScale.coerceAtLeast(1f) >= 600f

/**
 * Announces the caller's actual draft comparison, without a synthetic saved flag.
 *
 * @since 0.4
 */
@Composable
private fun SettingsSaveStatus(theme: KsenaxThemeVisuals, changed: Boolean) {
    val tokens = modelSelectionTokens(theme)
    val shape = RoundedCornerShape(50)
    Row(Modifier.border(0.8.dp, tokens.light.copy(alpha = 0.55f), shape)
        .background(Brush.verticalGradient(listOf(tokens.edge.copy(alpha = 0.28f), tokens.surface, tokens.edge.copy(alpha = 0.18f))), shape)
        .padding(horizontal = 14.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(if (changed) Icons.Outlined.Edit else Icons.Outlined.Check, null, tint = tokens.light, modifier = Modifier.size(18.dp))
        Text(stringResource(if (changed) R.string.settings_changed else R.string.settings_saved), color = tokens.text, fontSize = 14.sp)
    }
}

/**
 * Two existing model navigation commands; values come only from the draft.
 *
 * @since 0.4
 */
@Composable
private fun ModelSettingsSection(theme: KsenaxThemeVisuals, state: KsenaxSettingsUiState,
    voice: () -> Unit, response: () -> Unit, modifier: Modifier) {
    SettingsSectionFrame(theme, stringResource(R.string.settings_models), Icons.Outlined.ViewInAr, modifier) {
        SettingsValueRow(theme, Icons.Outlined.Mic, stringResource(R.string.settings_voice)) {
            SettingsPickerButton(theme, state.draftSnapshot.transcribingModel?.settingsLabel ?: stringResource(R.string.settings_unselected), voice)
        }
        SettingsSectionDivider(modelSelectionTokens(theme).edge)
        SettingsValueRow(theme, Icons.Outlined.ChatBubbleOutline, stringResource(R.string.settings_response)) {
            SettingsPickerButton(theme, state.draftSnapshot.responseModel?.title ?: stringResource(R.string.settings_unselected), response)
        }
    }
}

/**
 * Context options and permission routing retain their existing owners.
 *
 * @since 0.4
 */
@Composable
private fun BehaviorSettingsSection(theme: KsenaxThemeVisuals, state: KsenaxSettingsUiState,
    context: (KsenaxContextWindow) -> Unit, permissions: () -> Unit, modifier: Modifier) {
    SettingsSectionFrame(theme, stringResource(R.string.settings_behavior), Icons.Outlined.Tune, modifier) {
        SettingsValueRow(theme, Icons.Outlined.Description, stringResource(R.string.settings_context)) {
            ContextWindowPicker(theme, state.draftSnapshot.contextWindow, context)
        }
        SettingsSectionDivider(modelSelectionTokens(theme).edge)
        SettingsValueRow(theme, Icons.Outlined.Android, stringResource(R.string.settings_permissions)) {
            GlassActionPill(theme, stringResource(R.string.settings_expand), permissions)
        }
    }
}
