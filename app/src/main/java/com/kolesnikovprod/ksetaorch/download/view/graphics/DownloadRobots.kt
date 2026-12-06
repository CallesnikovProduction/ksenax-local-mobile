package com.kolesnikovprod.ksetaorch.download.view.graphics

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.download.view.theme.DownloadVisualTokens

/**
 * Decorative robots in a centered, aspect-preserving 100 x 100 viewport.
 * The compact face occupies half that viewport; the parent owns its progress ring.
 *
 * @since 0.4
 */
@Composable
internal fun GreetingRobot(tokens: DownloadVisualTokens, modifier: Modifier = Modifier) {
    Spacer(modifier.size(128.dp).drawWithCache {
        val cool = lerp(tokens.accentStart, Color.White, 0.52f)
        val warm = lerp(tokens.accentEnd, Color.White, 0.28f)
        val dark = lerp(tokens.surface, Color.Black, 0.78f)
        val halo = Brush.radialGradient(
            listOf(tokens.accentMiddle.copy(alpha = 0.03f), tokens.accentStart.copy(alpha = 0.18f),
                tokens.accentMiddle.copy(alpha = 0.06f)),
            center = Offset(43f, 40f), radius = 62f,
        )
        val haloReflection = Brush.radialGradient(
            listOf(tokens.accentEnd.copy(alpha = 0.13f), tokens.accentEnd.copy(alpha = 0f)),
            center = Offset(74f, 52f), radius = 43f,
        )
        val shellGlow = Brush.radialGradient(
            listOf(tokens.accentMiddle.copy(alpha = 0.26f), tokens.accentEnd.copy(alpha = 0f)),
            center = Offset(51f, 61f), radius = 37f,
        )
        val leftEar = Brush.linearGradient(
            listOf(cool, tokens.accentStart, tokens.accentMiddle), Offset(14f, 41f), Offset(27f, 62f),
        )
        val rightEar = Brush.linearGradient(
            listOf(warm, tokens.accentEnd, tokens.accentMiddle), Offset(85f, 41f), Offset(73f, 63f),
        )
        val shell = Brush.linearGradient(
            0f to cool, 0.28f to lerp(tokens.accentStart, Color.White, 0.3f),
            0.55f to tokens.accentMiddle, 1f to warm,
            start = Offset(25f, 27f), end = Offset(76f, 71f),
        )
        val shellGloss = Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.62f), 0.35f to Color.White.copy(alpha = 0.08f),
            1f to tokens.accentMiddle.copy(alpha = 0.2f), startY = 27f, endY = 72f,
        )
        val shellShade = Brush.verticalGradient(
            listOf(Color.Transparent, dark.copy(alpha = 0.25f)), startY = 59f, endY = 72f,
        )
        val screen = Brush.linearGradient(
            listOf(lerp(dark, tokens.accentStart, 0.16f), dark,
                lerp(dark, tokens.accentEnd, 0.13f)),
            Offset(28f, 32f), Offset(72f, 67f),
        )
        val screenRim = Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.35f), cool.copy(alpha = 0.16f)),
            startY = 32f, endY = 67f,
        )
        val gloss = Path().apply {
            moveTo(27f, 39f)
            cubicTo(28f, 29f, 35f, 28f, 44f, 28.5f)
            lineTo(62f, 28.5f)
        }
        val leftEye = Path().apply {
            moveTo(34f, 49f)
            quadraticTo(39f, 41f, 44f, 49f)
        }
        val rightEye = Path().apply {
            moveTo(56f, 49f)
            quadraticTo(61f, 41f, 66f, 49f)
        }
        val eyeStroke = Stroke(width = 2.15f, cap = StrokeCap.Round)
        val fineStroke = Stroke(width = 0.65f, cap = StrokeCap.Round)
        onDrawBehind {
            inRobotViewport {
                drawCircle(halo, radius = 46f, center = Offset(50f, 50f))
                drawCircle(haloReflection, radius = 46f, center = Offset(50f, 50f))
                drawCircle(shellGlow, radius = 37f, center = Offset(51f, 61f))
                drawRoundRect(leftEar, Offset(14f, 41f), Size(13f, 21f), CornerRadius(6.5f))
                drawRoundRect(rightEar, Offset(73f, 41f), Size(13f, 21f), CornerRadius(6.5f))
                drawLine(cool.copy(alpha = 0.8f), Offset(16f, 47f), Offset(16f, 56f),
                    strokeWidth = 0.8f, cap = StrokeCap.Round)
                drawLine(warm.copy(alpha = 0.8f), Offset(84f, 47f), Offset(84f, 56f),
                    strokeWidth = 0.8f, cap = StrokeCap.Round)
                drawRoundRect(shell, Offset(22f, 27f), Size(56f, 45f), CornerRadius(16f))
                drawRoundRect(shellShade, Offset(22f, 27f), Size(56f, 45f), CornerRadius(16f))
                drawRoundRect(shellGloss, Offset(22.6f, 27.6f), Size(54.8f, 43.8f),
                    CornerRadius(15.4f), style = Stroke(1.2f))
                drawPath(gloss, cool.copy(alpha = 0.7f), style = fineStroke)
                drawRoundRect(screen, Offset(27f, 32f), Size(46f, 35f), CornerRadius(12f))
                drawRoundRect(screenRim, Offset(27.5f, 32.5f), Size(45f, 34f),
                    CornerRadius(11.5f), style = Stroke(1f))
                drawPath(leftEye, cool, style = eyeStroke)
                drawPath(rightEye, warm, style = eyeStroke)
                drawLine(tokens.accentMiddle.copy(alpha = 0.75f), Offset(31f, 56f),
                    Offset(35f, 56f), strokeWidth = 1.8f, cap = StrokeCap.Round)
                drawLine(tokens.accentEnd.copy(alpha = 0.75f), Offset(65f, 56f),
                    Offset(69f, 56f), strokeWidth = 1.8f, cap = StrokeCap.Round)
                drawLine(warm, Offset(87f, 16f), Offset(88.5f, 10.5f),
                    strokeWidth = 1.5f, cap = StrokeCap.Round)
                drawLine(warm, Offset(91f, 20f), Offset(96f, 15.5f),
                    strokeWidth = 1.5f, cap = StrokeCap.Round)
                drawLine(warm, Offset(94f, 25f), Offset(99f, 24f),
                    strokeWidth = 1.5f, cap = StrokeCap.Round)
            }
        }
    })
}

@Composable
internal fun DownloadRobotFace(tokens: DownloadVisualTokens, modifier: Modifier = Modifier) {
    Spacer(modifier.size(192.dp).drawWithCache {
        val ink = Brush.linearGradient(
            listOf(tokens.accentStart, tokens.accentMiddle, tokens.accentEnd),
            Offset(25f, 40f), Offset(75f, 60f),
        )
        val innerLight = Brush.linearGradient(
            listOf(tokens.accentStart.copy(alpha = 0.13f), tokens.accentEnd.copy(alpha = 0.13f)),
            Offset(25f, 31f), Offset(75f, 69f),
        )
        val eyes = Path().apply {
            moveTo(35f, 48f)
            quadraticTo(39f, 41f, 43f, 48f)
            moveTo(57f, 48f)
            quadraticTo(61f, 41f, 65f, 48f)
        }
        val smile = Path().apply {
            moveTo(45f, 55f)
            quadraticTo(50f, 61f, 55f, 55f)
        }
        val expressionStroke = Stroke(width = 1.85f, cap = StrokeCap.Round)
        onDrawBehind {
            inRobotViewport {
                drawRoundRect(innerLight, Offset(26f, 32f), Size(48f, 36f),
                    CornerRadius(12.5f), style = Stroke(3.6f))
                drawRoundRect(ink, Offset(25f, 31f), Size(50f, 38f),
                    CornerRadius(13.5f), style = Stroke(2.8f))
                drawPath(eyes, ink, style = expressionStroke)
                drawPath(smile, ink, style = expressionStroke)
            }
        }
    })
}

private inline fun DrawScope.inRobotViewport(crossinline draw: DrawScope.() -> Unit) {
    val side = size.minDimension
    if (side <= 0f || !side.isFinite()) return
    withTransform({
        translate((size.width - side) / 2f, (size.height - side) / 2f)
        scale(side / 100f, side / 100f, pivot = Offset.Zero)
    }) { draw() }
}
