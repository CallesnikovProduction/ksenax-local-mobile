package com.kolesnikovprod.ksetaorch.ui.main.settings.templates

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassVisualTokens
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassLight
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassProfile
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassLighting
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals

/**
 * Controlled selection row with an independent download hit target.
 *
 * @since 0.4
 */
@Composable
internal fun <T : Any> GlassModelCard(
    item: ModelSelectionItem<T>, tokens: GlassVisualTokens, wide: Boolean,
    onSelect: () -> Unit, onDownload: () -> Unit, modifier: Modifier = Modifier,
    theme: KsenaxThemeVisuals? = null,
) {
    val selected = item.selected && item.installed
    val surreal = theme?.id == KsenaxThemeId.SurrealFantasy
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val shape = RoundedCornerShape(20.dp)
    val profile = if (selected) GlassProfile.Selected else GlassProfile.Standard
    val material = if (surreal) Modifier.clip(shape).background(tokens.surface)
        .glassLighting(tokens, 20.dp, emphasized = pressed, profile = profile)
    else Modifier.drawWithCache {
        val radius = CornerRadius(20.dp.toPx())
        val border = Brush.linearGradient(listOf(tokens.light, tokens.accent, tokens.light), end = Offset(size.width, size.height))
        onDrawBehind {
            if (selected) {
                drawRoundRect(border, cornerRadius = radius, style = Stroke(12.dp.toPx()), alpha = 0.012f)
                drawRoundRect(border, cornerRadius = radius, style = Stroke(5.dp.toPx()), alpha = 0.035f)
            }
        }
    }.clip(shape).background(tokens.surface)
        .drawWithCache {
            val edge = Brush.verticalGradient(listOf(tokens.light.copy(alpha = if (selected) 0.18f else 0.07f),
                Color.Transparent, tokens.accent.copy(alpha = if (selected) 0.15f else 0.06f)))
            val corner = Brush.radialGradient(listOf(tokens.light.copy(alpha = if (selected) 0.16f else 0.03f), Color.Transparent),
                center = Offset.Zero, radius = size.width * 0.55f)
            val outline = Brush.linearGradient(listOf(if (selected) tokens.light else tokens.edge,
                if (selected) tokens.accent else tokens.edge.copy(alpha = 0.35f),
                if (selected) tokens.light else tokens.edge), end = Offset(size.width, size.height))
            onDrawBehind { drawRect(edge); drawRect(corner)
                drawRoundRect(outline, cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(if (selected) 3.dp.toPx() else 1.5.dp.toPx())) }
        }
    Box(modifier) {
        if (surreal) GlassLight(tokens, 20.dp, profile, Modifier.matchParentSize())
        Row(material.fillMaxWidth().selectable(selected, enabled = item.enabled, role = Role.RadioButton,
            interactionSource = interactions, indication = null, onClick = onSelect)
        .background(tokens.light.copy(alpha = if (pressed) 0.06f else 0f))
        .heightIn(min = if (wide) 86.dp else 108.dp)
        .padding(horizontal = 20.dp, vertical = if (wide) 14.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (wide) Box(Modifier.size(26.dp).border(1.5.dp, if (selected) tokens.light else tokens.edge, CircleShape),
            contentAlignment = Alignment.Center) {
            if (selected) Icon(Icons.Outlined.Check, null, tint = tokens.light, modifier = Modifier.size(21.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(item.title, color = tokens.text.copy(alpha = if (item.enabled) 1f else 0.5f),
                fontSize = if (wide) 20.sp else 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
            item.badge?.let { Text(it, color = tokens.accent, fontSize = 12.sp, lineHeight = 17.sp) }
            Spacer(Modifier.height(6.dp))
            Text(item.description, color = tokens.secondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
        if (!item.installed) GlassSelectionIconButton(Icons.Outlined.FileDownload,
            stringResource(R.string.model_selection_download, item.title), tokens, onDownload, enabled = item.enabled, theme = theme)
        }
    }
}

/**
 * Vector action with a fixed 48dp touch target and an accessible name.
 *
 * @since 0.4
 */
@Composable
internal fun GlassSelectionIconButton(
    icon: ImageVector, label: String, tokens: GlassVisualTokens,
    onClick: () -> Unit, modifier: Modifier = Modifier, round: Boolean = false, enabled: Boolean = true,
    theme: KsenaxThemeVisuals? = null,
) {
    if (theme?.id == KsenaxThemeId.SurrealFantasy) {
        GlassSurface(theme, modifier.size(48.dp), onClick, enabled, control = round) {
            Icon(icon, label, tint = tokens.text.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.align(Alignment.Center).size(24.dp))
        }
        return
    }
    val shape = if (round) CircleShape else RoundedCornerShape(13.dp)
    Box(modifier.size(48.dp).clip(shape)
        .background(Brush.linearGradient(listOf(tokens.edge.copy(alpha = 0.6f), tokens.surface, tokens.edge.copy(alpha = 0.3f))))
        .border(1.dp, tokens.edge.copy(alpha = 0.7f), shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = tokens.text.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(24.dp))
    }
}
