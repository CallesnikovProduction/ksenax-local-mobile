package com.kolesnikovprod.ksetaorch.ui.main.settings.templates.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.theme.modelSelectionTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals

/**
 * Shared glass material; all colors come from the existing theme tokens.
 * @since 0.4
 */
@Composable
internal fun GlassSurface(
    theme: KsenaxThemeVisuals,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    control: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = modelSelectionTokens(theme)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val shape = RoundedCornerShape(if (control) 24.dp else 20.dp)
    val surface = modifier.clip(shape).background(tokens.surface)
        .background(Brush.verticalGradient(listOf(
            tokens.light.copy(alpha = if (pressed && enabled) 0.14f else 0.065f),
            Color.Transparent, tokens.accent.copy(alpha = 0.035f))))
        .border(if (focused) 2.dp else 1.dp, Brush.linearGradient(listOf(tokens.light.copy(alpha = if (focused) 1f else 0.32f),
            tokens.edge.copy(alpha = 0.25f), tokens.accent.copy(alpha = 0.28f))), shape)
    Box(if (onClick == null) surface else surface.clickable(
        enabled = enabled, role = Role.Button, interactionSource = interactions,
        indication = null, onClick = onClick), content = content)
}
