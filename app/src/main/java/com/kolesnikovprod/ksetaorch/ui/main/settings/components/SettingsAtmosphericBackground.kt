package com.kolesnikovprod.ksetaorch.ui.main.settings.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import kotlin.math.PI
import kotlin.math.sin

/**
 * Theme-local graphite and two intersecting, translucent atmospheric hills.
 * The caller supplies the available window bounds. This background has no input
 * or content semantics and cannot determine whether a picker covers Settings.
 *
 * A shared 14-second phase is read only during drawing. Compose's animation
 * duration scale applies, and the transition leaves composition while the
 * owning lifecycle is not resumed. Paths, material brushes and strokes are
 * cached; there are no bitmaps, blur passes or offscreen compositing layers.
 * Settings remains composed behind its pickers, so the transition continues
 * there while the lifecycle is resumed; this gate is not route visibility.
 *
 * @since 0.4
 */
@Composable
internal fun SettingsAtmosphericBackground(
    theme: KsenaxThemeVisuals,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = remember(theme) { glassTokens(theme) }
    val surreal = theme.id == KsenaxThemeId.SurrealFantasy
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val phase = if (lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
        rememberInfiniteTransition(label = "settings hills").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
            label = "atmospheric phase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Spacer(modifier.drawWithCache {
        // The crest occupies about 18% / 22%; haze may extend above that band.
        val compact = size.height < 360.dp.toPx()
        val band = size.height * (if (landscape) 0.27f else 0.22f) *
            (if (compact) 0.85f else 1f)
        val top = size.height - band
        val intensity = if (compact) 0.72f else 1f
        val silver = lerp(tokens.text, tokens.light, 0.18f)
        val clear = silver.copy(alpha = 0f)
        val background = Brush.verticalGradient(
            0f to tokens.background,
            0.5f to lerp(tokens.background, tokens.surface, 0.045f),
            1f to tokens.background,
        )
        val body = Brush.verticalGradient(
            0f to silver.copy(alpha = if (surreal) 0.23f else 0.19f),
            0.38f to silver.copy(alpha = if (surreal) 0.15f else 0.12f),
            0.64f to tokens.secondary.copy(alpha = 0.065f),
            1f to clear,
            startY = top,
            endY = size.height,
        )
        val depth = Brush.verticalGradient(
            0f to tokens.background.copy(alpha = 0f),
            0.6f to tokens.background.copy(alpha = 0.13f),
            1f to tokens.background.copy(alpha = 0f),
            startY = top,
            endY = size.height,
        )
        val haze = atmosphericLight(silver, if (surreal) 0.17f else 0.10f)
        val reflection = atmosphericLight(silver, if (surreal) 0.28f else 0.18f)
        val shadow = atmosphericLight(tokens.background, 0.34f)
        val rimStroke = Stroke(0.85.dp.toPx(), cap = StrokeCap.Round)
        val softStroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
        val broadStroke = Stroke((if (surreal) 14.dp else 10.dp).toPx(), cap = StrokeCap.Round)
        val reflectedStroke = Stroke(0.65.dp.toPx(), cap = StrokeCap.Round)
        val rear = AtmosphericHill(floatArrayOf(
            -0.08f, 0.59f,
            0.07f, 0.28f, 0.17f, 0.14f, 0.30f, 0.38f,
            0.45f, 0.59f, 0.55f, 0.72f, 0.69f, 0.73f,
            0.83f, 0.75f, 0.98f, 0.58f, 1.08f, 0.48f,
        ))
        val front = AtmosphericHill(floatArrayOf(
            -0.08f, 0.88f,
            0.12f, 0.73f, 0.20f, 0.52f, 0.36f, 0.57f,
            0.47f, 0.61f, 0.57f, 0.52f, 0.70f, 0.30f,
            0.81f, 0.12f, 0.93f, 0.17f, 1.08f, 0.43f,
        ))

        onDrawBehind {
            if (size.width <= 0f || band <= 0f) return@onDrawBehind
            val angle = phase.value
            val breath = 0.93f + 0.07f * sin(angle + 0.4f)
            rear.update(size.width, top, band, angle, 0f)
            front.update(size.width, top, band, angle, 0.65f)
            val left = rear.pointAt(0.23f + 0.006f * sin(angle))
            val crossing = rear.pointAt(0.45f + 0.006f * sin(angle + 0.6f))
            val right = front.pointAt(0.74f + 0.008f * sin(angle - 0.5f))
            val edge = Brush.horizontalGradient(
                0f to clear,
                (left.x / size.width) to silver.copy(alpha = if (surreal) 0.42f else 0.24f),
                0.30f to silver.copy(alpha = 0.065f),
                (crossing.x / size.width) to silver.copy(alpha = if (surreal) 0.94f else 0.67f),
                0.55f to silver.copy(alpha = 0.09f),
                (right.x / size.width) to silver.copy(alpha = if (surreal) 0.84f else 0.58f),
                0.91f to silver.copy(alpha = 0.08f),
                1f to clear,
            )
            clipRect {
                drawRect(background)
                drawAtmosphericEllipse(haze, Offset(size.width * 0.55f, 0f),
                    size.width * 0.8f, size.height * 0.25f, 0.12f)
                // Transformed radial disks, never transformed full-screen rectangles.
                drawAtmosphericEllipse(haze, left, size.width * 0.26f,
                    band * 0.46f, 0.65f * breath * intensity)
                drawAtmosphericEllipse(haze, crossing, size.width * 0.23f,
                    band * 0.50f, breath * intensity)
                drawAtmosphericEllipse(haze, right, size.width * 0.34f,
                    band * 0.56f, 0.95f * breath * intensity)

                drawPath(rear.body, body, alpha = 0.83f * intensity)
                clipPath(rear.body) {
                    drawAtmosphericEllipse(reflection, left, size.width * 0.25f,
                        band * 0.28f, 0.50f * breath * intensity)
                    drawAtmosphericEllipse(reflection, crossing, size.width * 0.16f,
                        band * 0.21f, 0.83f * breath * intensity)
                    drawPath(rear.body, depth)
                }
                drawPath(rear.rim, edge, alpha = 0.06f * breath * intensity, style = broadStroke)
                drawPath(rear.rim, edge, alpha = 0.15f * breath * intensity, style = softStroke)
                drawPath(rear.rim, edge, alpha = 0.72f * breath * intensity, style = rimStroke)

                drawPath(front.body, body, alpha = intensity)
                clipPath(front.body) {
                    drawAtmosphericEllipse(shadow, crossing + Offset(0f, band * 0.09f),
                        size.width * 0.14f, band * 0.13f, intensity)
                    drawAtmosphericEllipse(reflection, crossing, size.width * 0.18f,
                        band * 0.23f, breath * intensity)
                    drawAtmosphericEllipse(reflection, right, size.width * 0.32f,
                        band * 0.32f, 0.90f * breath * intensity)
                    translate(top = band * 0.09f) {
                        drawPath(rear.rim, edge, alpha = 0.10f * breath * intensity,
                            style = reflectedStroke)
                    }
                    drawPath(front.body, depth)
                }
                drawPath(front.rim, edge, alpha = 0.07f * breath * intensity, style = broadStroke)
                drawPath(front.rim, edge, alpha = 0.18f * breath * intensity, style = softStroke)
                drawPath(front.rim, edge, alpha = breath * intensity, style = rimStroke)
            }
        }
    })
}

/**
 * Unit-radius light falloff, reusable under an elliptical canvas transform.
 *
 * @since 0.4
 */
private fun atmosphericLight(color: Color, alpha: Float): Brush = Brush.radialGradient(
    0f to color.copy(alpha = alpha),
    0.32f to color.copy(alpha = alpha * 0.45f),
    0.68f to color.copy(alpha = alpha * 0.10f),
    1f to color.copy(alpha = 0f),
    center = Offset.Zero,
    radius = 1f,
)

/**
 * Scales a unit radial disk without introducing rectangular halo boundaries.
 *
 * @since 0.4
 */
private fun DrawScope.drawAtmosphericEllipse(
    brush: Brush,
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    alpha: Float,
) {
    withTransform({
        translate(center.x, center.y)
        scale(radiusX, radiusY, pivot = Offset.Zero)
    }) {
        drawCircle(brush, radius = 1f, center = Offset.Zero, alpha = alpha)
    }
}

/**
 * Reusable crest and closed fill for three connected cubic Bezier segments.
 *
 * @property normalized Twenty alternating x/y coordinates: one starting point
 * and three control/control/end triples. Owned by this hill; never mutated.
 * @since 0.4
 */
private class AtmosphericHill(private val normalized: FloatArray) {
    /**
     * Open upper boundary; the offscreen fill closure must never be stroked.
     *
     * @since 0.4
     */
    val rim = Path()

    /**
     * Independent closed surface used for translucent fill and reflection clipping.
     *
     * @since 0.4
     */
    val body = Path()

    /**
     * Current pixel coordinates shared by path construction and light sampling.
     *
     * @since 0.4
     */
    private val points = FloatArray(normalized.size)

    /**
     * Rebuilds both paths in place from one periodic deformation; called in draw.
     *
     * @since 0.4
     */
    fun update(width: Float, top: Float, height: Float, angle: Float, offset: Float) {
        for (i in normalized.indices step 2) {
            val x = normalized[i]
            points[i] = width * (x + 0.014f * sin(angle + x * 2f + offset))
            points[i + 1] = top + height *
                (normalized[i + 1] + 0.045f * sin(angle + x * 2f + offset))
        }
        rim.reset()
        rim.moveTo(points[0], points[1])
        for (i in 2 until points.size step 6) {
            rim.cubicTo(points[i], points[i + 1], points[i + 2], points[i + 3],
                points[i + 4], points[i + 5])
        }
        body.reset()
        body.addPath(rim)
        // Only the open crest is stroked; closure stays beyond the viewport.
        body.lineTo(width * 1.12f, top + height * 1.2f)
        body.lineTo(-width * 0.12f, top + height * 1.2f)
        body.close()
    }

    /**
     * Samples the current crest by segment parameter, not arc length, so light
     * remains attached to the deformed surface. Clamps [progress] to 0..1.
     *
     * @since 0.4
     */
    fun pointAt(progress: Float): Offset {
        val position = progress.coerceIn(0f, 1f) * 3f
        val segment = position.toInt().coerceAtMost(2)
        val t = position - segment
        val u = 1f - t
        val start = segment * 6
        return Offset(
            u * u * u * points[start] + 3f * u * u * t * points[start + 2] +
                3f * u * t * t * points[start + 4] + t * t * t * points[start + 6],
            u * u * u * points[start + 1] + 3f * u * u * t * points[start + 3] +
                3f * u * t * t * points[start + 5] + t * t * t * points[start + 7],
        )
    }
}
