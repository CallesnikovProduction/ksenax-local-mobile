package com.kolesnikovprod.ksetaorch.ui.main.mode

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassProfile
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals

/** The existing glass material receives a bounded silver reflection at the thumb ends. @since 0.4 */
@Composable
internal fun ModeThumb(theme: KsenaxThemeVisuals, modifier: Modifier) {
    val tokens = glassTokens(theme)
    GlassSurface(theme, modifier, control = true, profile = GlassProfile.Selected) {
        Box(Modifier.matchParentSize().drawWithCache {
            val reflection = Brush.verticalGradient(listOf(tokens.light.copy(alpha = 0.28f),
                tokens.light.copy(alpha = 0.04f), tokens.light.copy(alpha = 0.05f), tokens.light.copy(alpha = 0.25f)))
            onDrawBehind { drawRoundRect(reflection, cornerRadius = CornerRadius(24.dp.toPx())) }
        })
    }
}

/** Fixed glyphs are separate from the moving thumb; no image or emoji resource is used. @since 0.4 */
@Composable
internal fun ModeGlyph(mode: ChatMode, active: Boolean, theme: KsenaxThemeVisuals, modifier: Modifier = Modifier) {
    val tokens = glassTokens(theme)
    val color by animateColorAsState(if (active) tokens.light else tokens.secondary, label = "mode glyph light")
    Canvas(modifier) {
        val stroke = Stroke(1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            when (mode) {
                ChatMode.Basic -> {
                    val back = Path().apply {
                        moveTo(8f, 5f); quadraticTo(8f, 3f, 10f, 3f); lineTo(19f, 3f)
                        quadraticTo(21f, 3f, 21f, 5f); lineTo(21f, 12f)
                        quadraticTo(21f, 14f, 19f, 14f); lineTo(18f, 17f); lineTo(15f, 14f)
                    }
                    val front = Path().apply {
                        moveTo(3f, 7f); lineTo(15f, 7f); quadraticTo(17f, 7f, 17f, 9f)
                        lineTo(17f, 17f); quadraticTo(17f, 19f, 15f, 19f); lineTo(8f, 19f)
                        lineTo(4f, 22f); lineTo(4f, 19f); quadraticTo(2f, 19f, 2f, 17f)
                        lineTo(2f, 9f); quadraticTo(2f, 7f, 3f, 7f); close()
                    }
                    drawPath(back, color.copy(alpha = 0.8f), style = stroke)
                    drawPath(front, color, style = stroke)
                    val heart = Path().apply { moveTo(9.5f, 11.5f); cubicTo(5f, 8f, 5f, 14f, 9.5f, 16f)
                        cubicTo(14f, 14f, 14f, 8f, 9.5f, 11.5f); close() }
                    drawPath(heart, color.copy(alpha = if (active) 0.9f else 0.55f))
                }
                ChatMode.Agentic -> {
                    drawRoundRect(color, Offset(5f, 5f), Size(14f, 15f), CornerRadius(6f), style = stroke)
                    drawArc(color, 25f, 130f, false, Offset(8f, 10f), Size(8f, 6f), style = stroke)
                    drawCircle(color, 0.85f, Offset(9f, 10f)); drawCircle(color, 0.85f, Offset(15f, 10f))
                    drawLine(color, Offset(12f, 2f), Offset(12f, 5f), 1.55f, StrokeCap.Round)
                    drawCircle(color, 1f, Offset(12f, 2f))
                    drawLine(color, Offset(2f, 7f), Offset(2f, 11f), 1.35f, StrokeCap.Round)
                    drawLine(color, Offset(0f, 9f), Offset(4f, 9f), 1.35f, StrokeCap.Round)
                    drawLine(color, Offset(22f, 3f), Offset(22f, 7f), 1.35f, StrokeCap.Round)
                    drawLine(color, Offset(20f, 5f), Offset(24f, 5f), 1.35f, StrokeCap.Round)
                }
                ChatMode.Temporaric -> {
                    drawCircle(color, 8f, Offset(12f, 10f), style = stroke)
                    drawLine(color, Offset(12f, 5f), Offset(12f, 10f), 1.55f, StrokeCap.Round)
                    drawLine(color, Offset(12f, 10f), Offset(16f, 12f), 1.55f, StrokeCap.Round)
                    val bubble = Path().apply { moveTo(4f, 12f); cubicTo(0f, 15f, 2f, 21f, 7f, 21f)
                        lineTo(9f, 23f); lineTo(10f, 20f) }
                    drawPath(bubble, color.copy(alpha = 0.8f), style = stroke)
                }
            }
        }
    }
}
