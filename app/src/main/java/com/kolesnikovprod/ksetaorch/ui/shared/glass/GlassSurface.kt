package com.kolesnikovprod.ksetaorch.ui.shared.glass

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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId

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
    profile: GlassProfile = GlassProfile.Standard,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = glassTokens(theme)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val radius = if (control) 24.dp else 20.dp
    val shape = RoundedCornerShape(radius)
    val illumination = animateFloatAsState(if (pressed && enabled || focused) 1.3f else 1f,
        tween(180), label = "glass press")
    if (theme.id == KsenaxThemeId.SurrealFantasy) {
        val target = if (onClick == null) modifier else modifier.clickable(enabled = enabled, role = Role.Button,
            interactionSource = interactions, indication = null, onClick = onClick)
        Box(target, propagateMinConstraints = true) {
            GlassLight(tokens, radius, profile, Modifier.matchParentSize(), strength = { illumination.value })
            Box(Modifier.clip(shape).background(tokens.surface)
                .glassLighting(tokens, radius, emphasized = pressed && enabled || focused, profile = profile)
                .then(if (focused) Modifier.border(2.dp, tokens.light, shape) else Modifier), content = content)
        }
        return
    }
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
