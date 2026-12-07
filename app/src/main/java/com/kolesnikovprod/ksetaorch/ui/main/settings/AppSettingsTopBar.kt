package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.components.GlassIconButton
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals

/**
 * Back and save controls only; the screen owns its heading and status.
 * @since 0.4
 */
@Composable
internal fun AppSettingsTopBar(
    theme: KsenaxThemeVisuals,
    hasUnsavedChanges: Boolean,
    onBackClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        GlassIconButton(theme, Icons.AutoMirrored.Outlined.ArrowBack,
            stringResource(R.string.settings_back), onBackClick)
        GlassIconButton(theme, Icons.Outlined.Check, stringResource(R.string.settings_save),
            onSaveClick, enabled = hasUnsavedChanges)
    }
}
