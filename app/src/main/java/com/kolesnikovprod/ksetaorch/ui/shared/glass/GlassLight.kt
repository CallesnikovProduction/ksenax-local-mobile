package com.kolesnikovprod.ksetaorch.ui.shared.glass

import android.os.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Optical hierarchy, shared by actual controls, selections, panels and appearance cards. @since 0.4 */
internal enum class GlassProfile(val lightStrength: Float) {
    Standard(0.36f), Selected(0.75f), Floating(0.9f), Emphasized(1.2f),
}

/**
 * Expanded, light-only layer: its blur has a 28dp transparent gutter on every side.
 * API 31+ blurs only the rim/reflection light. Older hardware uses analytic radial
 * scattering. No text, icons, body or underlying content is captured or blurred.
 * @since 0.4
 */
@Composable
internal fun GlassLight(tokens: GlassVisualTokens, radius: Dp, profile: GlassProfile,
    modifier: Modifier = Modifier, strength: () -> Float = { 1f }) {
    Layout(modifier = modifier, content = {
        Spacer(Modifier.graphicsLayer {
            if (Build.VERSION.SDK_INT >= 31) {
                renderEffect = BlurEffect(4.dp.toPx(), 4.dp.toPx(), TileMode.Decal)
            }
        }.drawWithCache {
            val margin = 28.dp.toPx()
            val origin = Offset(margin, margin)
            val body = Size((size.width - margin * 2f).coerceAtLeast(0f), (size.height - margin * 2f).coerceAtLeast(0f))
            val upper = origin + Offset(radius.toPx(), 0f)
            val lower = origin + Offset(body.width - radius.toPx(), body.height)
            val scatterWidth = minOf(body.width * 0.52f, 130.dp.toPx()).coerceAtLeast(1f)
            val scatterHeight = 18.dp.toPx()
            val field = Brush.radialGradient(0f to tokens.light.copy(alpha = 0.3f),
                0.22f to tokens.light.copy(alpha = 0.15f), 0.55f to tokens.light.copy(alpha = 0.035f),
                1f to Color.Transparent, center = Offset.Zero, radius = 1f)
            val edge = Brush.linearGradient(0f to tokens.light, 0.25f to tokens.light.copy(alpha = 0.12f),
                0.6f to Color.Transparent, 0.9f to tokens.light.copy(alpha = 0.8f), 1f to tokens.light.copy(alpha = 0.2f),
                start = origin, end = origin + Offset(body.width, body.height))
            onDrawBehind {
                val intensity = (profile.lightStrength * strength()).coerceIn(0f, 1f)
                // The two fields follow opposite optical corners, with no separate disk edge.
                for (point in listOf(upper, lower)) withTransform({
                    translate(point.x, point.y)
                    scale(scatterWidth, scatterHeight, Offset.Zero)
                }) { drawCircle(field, 1f, Offset.Zero, alpha = intensity) }
                if (Build.VERSION.SDK_INT >= 31) drawRoundRect(edge, origin, body,
                    CornerRadius(radius.toPx()), style = Stroke(2.4.dp.toPx()), alpha = intensity * 0.65f)
            }
        })
    }) { children, constraints ->
        val gutter = 28.dp.roundToPx()
        val width = constraints.maxWidth.takeIf { it != Constraints.Infinity } ?: constraints.minWidth
        val height = constraints.maxHeight.takeIf { it != Constraints.Infinity } ?: constraints.minHeight
        val child = children.single().measure(Constraints.fixed(width + gutter * 2, height + gutter * 2))
        layout(width, height) { child.place(-gutter, -gutter) }
    }
}
