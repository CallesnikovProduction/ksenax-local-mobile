package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.components.GlassActionPill
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.components.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.theme.modelSelectionTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/**
 * Scrollable exit decision. Back and outside dismiss preserve the draft.
 * Saving and discarding remain caller-owned actions.
 * @since 0.4
 */
@Composable
internal fun SettingsExitConfirmationDialog(
    theme: KsenaxThemeVisuals,
    onDismiss: () -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
) {
    val tokens = modelSelectionTokens(theme)
    val title = stringResource(R.string.settings_exit_title)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassSurface(theme, Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
            .widthIn(max = 420.dp).fillMaxWidth().heightIn(max = 560.dp)
            .semantics { paneTitle = title }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(title, color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
                    fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.settings_exit_question), color = tokens.secondary,
                    fontFamily = KsenaxFontFamily.MANROPE, fontSize = 14.sp, lineHeight = 22.sp)
                GlassActionPill(theme, stringResource(R.string.settings_save), onSave,
                    Modifier.fillMaxWidth(), contentColor = tokens.accent)
                GlassActionPill(theme, stringResource(R.string.settings_discard), onDiscard, Modifier.fillMaxWidth())
                GlassActionPill(theme, stringResource(R.string.settings_stay), onDismiss, Modifier.fillMaxWidth())
            }
        }
    }
}
