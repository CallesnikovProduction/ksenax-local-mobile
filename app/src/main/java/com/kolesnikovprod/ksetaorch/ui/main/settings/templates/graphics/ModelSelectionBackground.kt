package com.kolesnikovprod.ksetaorch.ui.main.settings.templates.graphics

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.theme.ModelSelectionVisualTokens
import kotlin.math.PI
import kotlin.math.sin

/**
 * One continuous translucent surface. Periodic geometry and lighting share a
 * 14-second phase, consumed only while drawing, never by the model list.
 * Paths are reused; no bitmap, blur or offscreen layer is allocated per frame.
 *
 * @since 0.4
 */
@Composable
internal fun ModelSelectionBackground(tokens: ModelSelectionVisualTokens, landscape: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "selection ribbon")
    val phase = transition.animateFloat(0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "silk phase")
    Spacer(modifier.drawWithCache {
        val band = (if (landscape) 72.dp else 140.dp).toPx().coerceAtMost(size.height * 0.35f)
        val top = size.height - band
        val surface = Path()
        val rim = Path()
        val reflection = Path()
        val stroke = Stroke(0.65.dp.toPx(), cap = StrokeCap.Round)
        val reflectionStroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
        val upperLight = Brush.radialGradient(listOf(tokens.accent.copy(alpha = 0.04f), Color.Transparent),
            center = Offset(size.width * 0.94f, 0f), radius = size.width * 0.8f)
        val body = Brush.verticalGradient(
            0f to tokens.light.copy(alpha = 0.04f), 0.23f to tokens.light.copy(alpha = 0.23f),
            0.45f to tokens.accent.copy(alpha = 0.16f), 0.75f to tokens.accent.copy(alpha = 0.065f),
            1f to Color.Transparent, startY = top, endY = size.height,
        )
        val depth = Brush.verticalGradient(
            listOf(Color.Transparent, tokens.background.copy(alpha = 0.16f), tokens.background.copy(alpha = 0.65f)),
            startY = top + band * 0.3f, endY = size.height,
        )
        onDrawBehind {
            val angle = phase.value
            val drift = sin(angle) * 0.018f
            val lift = sin(angle + 0.7f) * 0.025f
            val tail = sin(angle - 0.9f) * 0.035f
            val foldX = 0.37f + drift
            val foldY = 0.44f + lift
            val center = Offset(size.width * (foldX - 0.035f), top + band * (foldY - 0.025f))
            val breath = 0.96f + 0.04f * sin(angle + 0.4f)

            // Both edges meet outside the viewport; there is no internal surface seam.
            surface.reset()
            surface.moveTo(-size.width * 0.05f, top + band * (0.46f + lift))
            surface.cubicTo(size.width * 0.1f, top + band * (0.1f + lift),
                size.width * (0.21f + drift), top + band * (0.13f - lift), size.width * foldX, top + band * foldY)
            surface.cubicTo(size.width * 0.52f, top + band * (0.77f + tail),
                size.width * 0.67f, top + band * (0.81f + tail), size.width * 0.81f, top + band * (0.48f + tail))
            surface.cubicTo(size.width * 0.92f, top + band * (0.22f - tail),
                size.width * 0.98f, top + band * 0.25f, size.width * 1.05f, top + band * 0.35f)
            rim.reset()
            rim.addPath(surface)
            surface.lineTo(size.width * 1.05f, top + band * 0.53f)
            surface.cubicTo(size.width * 0.95f, top + band * 0.48f,
                size.width * 0.88f, top + band * (0.79f + tail), size.width * 0.77f, top + band * (0.88f + tail))
            surface.cubicTo(size.width * 0.61f, top + band * (1.02f + tail),
                size.width * 0.48f, top + band * 0.66f, size.width * foldX, top + band * (foldY + 0.055f))
            surface.cubicTo(size.width * (0.23f + drift), top + band * (0.31f - lift),
                size.width * 0.10f, top + band * (0.66f + lift), -size.width * 0.05f, top + band * 0.94f)
            surface.close()

            reflection.reset()
            reflection.moveTo(-size.width * 0.05f, top + band * (0.56f + lift))
            reflection.cubicTo(size.width * 0.1f, top + band * (0.25f + lift),
                size.width * (0.23f + drift), top + band * (0.22f - lift), size.width * foldX, top + band * (foldY + 0.02f))

            val fold = Brush.radialGradient(
                0f to tokens.light.copy(alpha = 0.94f), 0.18f to tokens.light.copy(alpha = 0.75f),
                0.5f to tokens.light.copy(alpha = 0.27f), 0.78f to tokens.accent.copy(alpha = 0.07f),
                1f to Color.Transparent, center = center, radius = size.width * 0.26f,
            )
            val haze = Brush.radialGradient(
                listOf(tokens.light.copy(alpha = 0.09f), tokens.accent.copy(alpha = 0.025f), Color.Transparent),
                center = center, radius = size.width * 0.32f,
            )
            val edge = Brush.horizontalGradient(
                0f to Color.Transparent, 0.16f to tokens.light.copy(alpha = 0.13f),
                foldX to tokens.light.copy(alpha = 0.8f), 0.58f to tokens.accent.copy(alpha = 0.2f),
                0.86f to tokens.accent.copy(alpha = 0.07f), 1f to Color.Transparent,
            )
            drawRect(tokens.background)
            drawRect(upperLight)
            // A circle, not a transformed full-screen rectangle: no rectangular halo boundary.
            scale(1f, 0.38f, pivot = center) {
                drawCircle(haze, radius = size.width * 0.32f, center = center, alpha = breath)
            }
            drawPath(surface, body)
            clipPath(surface) {
                scale(1f, 0.46f, pivot = center) {
                    drawCircle(fold, radius = size.width * 0.26f, center = center, alpha = breath)
                }
                drawPath(reflection, edge, alpha = 0.14f, style = reflectionStroke)
                drawPath(surface, depth)
            }
            drawPath(rim, edge, alpha = breath, style = stroke)
        }
    })
}
