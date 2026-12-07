package com.kolesnikovprod.ksetaorch.ui.main.settings.templates.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.theme.modelSelectionTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/**
 * Text action sharing the selector's glass surface and minimum touch height.
 * @since 0.4
 */
@Composable
internal fun GlassActionPill(
    theme: KsenaxThemeVisuals,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = modelSelectionTokens(theme).text,
) {
    GlassSurface(theme, modifier.widthIn(min = 120.dp).heightIn(min = 48.dp),
        onClick = onClick, enabled = enabled, control = true) {
        Text(text, color = contentColor.copy(alpha = if (enabled) 1f else 0.4f),
            fontFamily = KsenaxFontFamily.MANROPE, fontSize = 14.sp, lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 18.dp, vertical = 12.dp))
    }
}

/**
 * Fixed-size vector control with an accessible name and disabled semantics.
 * @since 0.4
 */
@Composable
internal fun GlassIconButton(
    theme: KsenaxThemeVisuals,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = modelSelectionTokens(theme)
    GlassSurface(theme, modifier.size(48.dp), onClick = onClick, enabled = enabled, control = true) {
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = tokens.text.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.size(24.dp))
        }
    }
}
