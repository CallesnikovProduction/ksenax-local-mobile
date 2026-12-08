package com.kolesnikovprod.ksetaorch.ui.shared.glass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shape-local reflections and a directional silver rim, without backdrop sampling. @since 0.4 */
internal fun Modifier.glassLighting(
    tokens: GlassVisualTokens,
    radius: Dp,
    emphasized: Boolean = false,
    profile: GlassProfile = GlassProfile.Standard,
): Modifier = drawWithCache {
    val intensity = profile.lightStrength + if (emphasized) 0.3f else 0f
    val reflection = Brush.radialGradient(listOf(tokens.light.copy(alpha = 0.10f + intensity * 0.12f),
        Color.Transparent), center = Offset(size.width * 0.08f, -size.height * 0.8f),
        radius = size.width.coerceAtLeast(size.height) * 0.85f)
    val lower = Brush.radialGradient(listOf(tokens.accent.copy(alpha = 0.08f + intensity * 0.09f), Color.Transparent),
        center = Offset(size.width * 0.88f, size.height * 1.5f), radius = size.width * 0.7f)
    val edge = Brush.linearGradient(0f to tokens.light.copy(alpha = 0.68f),
        0.25f to tokens.edge.copy(alpha = 0.22f), 0.55f to tokens.light.copy(alpha = 0.08f),
        0.8f to tokens.light.copy(alpha = 0.46f), 1f to tokens.edge.copy(alpha = 0.24f),
        start = Offset.Zero, end = Offset(size.width, size.height))
    val inset = 0.65.dp.toPx()
    onDrawWithContent {
        drawRect(reflection)
        drawRect(lower)
        drawContent()
        drawRoundRect(edge, Offset(inset, inset),
            Size((size.width - 2 * inset).coerceAtLeast(0f), (size.height - 2 * inset).coerceAtLeast(0f)),
            cornerRadius = CornerRadius((radius.toPx() - inset).coerceAtLeast(0f)),
            style = Stroke(1.dp.toPx()))
    }
}

/** A thin directional edge over a solid body, without adding an interior gradient. @since 0.4 */
internal fun Modifier.glassRim(tokens: GlassVisualTokens, radius: Dp): Modifier = drawWithCache {
    val edge = Brush.linearGradient(listOf(tokens.light.copy(alpha = 0.55f),
        tokens.edge.copy(alpha = 0.18f), tokens.light.copy(alpha = 0.10f), tokens.edge.copy(alpha = 0.4f)),
        end = Offset(size.width, size.height))
    val inset = 0.7.dp.toPx()
    onDrawWithContent {
        drawContent()
        drawRoundRect(edge, Offset(inset, inset),
            Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f)),
            CornerRadius((radius.toPx() - inset).coerceAtLeast(0f)), style = Stroke(1.dp.toPx()))
    }
}
