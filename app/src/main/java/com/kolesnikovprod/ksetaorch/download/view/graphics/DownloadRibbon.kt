package com.kolesnikovprod.ksetaorch.download.view.graphics

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.download.view.theme.DownloadVisualTokens

/**
 * Static translucent ribbon, stretched from normalized geometry into the supplied bounds.
 * The parent reserves its decorative area and clips it to the overlay's rounded surface.
 * No input or accessibility semantics are added here.
 *
 * @since 0.4
 */
@Composable
internal fun DownloadRibbon(tokens: DownloadVisualTokens, modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxWidth().height(48.dp).drawWithCache {
        val back = Path().apply {
            moveTo(-5f, 64f)
            cubicTo(13f, 8f, 24f, 20f, 42f, 68f)
            cubicTo(59f, 108f, 69f, 29f, 87f, 44f)
            cubicTo(96f, 52f, 101f, 40f, 105f, 32f)
            lineTo(105f, 65f)
            cubicTo(91f, 51f, 81f, 61f, 66f, 91f)
            cubicTo(43f, 124f, 23f, 22f, -5f, 88f)
            close()
        }
        val ribbon = Path().apply {
            moveTo(-5f, 44f)
            cubicTo(13f, 4f, 22f, 13f, 40f, 54f)
            cubicTo(56f, 88f, 68f, 25f, 85f, 34f)
            cubicTo(95f, 41f, 100f, 28f, 105f, 18f)
            lineTo(105f, 46f)
            cubicTo(95f, 62f, 91f, 62f, 85f, 57f)
            cubicTo(67f, 49f, 58f, 112f, 40f, 80f)
            cubicTo(22f, 39f, 13f, 28f, -5f, 70f)
            close()
        }
        val edge = Path().apply {
            moveTo(-5f, 44f)
            cubicTo(13f, 4f, 22f, 13f, 40f, 54f)
            cubicTo(56f, 88f, 68f, 25f, 85f, 34f)
            cubicTo(95f, 41f, 100f, 28f, 105f, 18f)
        }
        // Transform once so the highlight keeps a consistent dp stroke in wide layouts.
        val viewport = Matrix().apply { scale(size.width / 100f, size.height / 100f) }
        back.transform(viewport)
        ribbon.transform(viewport)
        edge.transform(viewport)
        val depth = Brush.horizontalGradient(
            listOf(tokens.accentMiddle.copy(alpha = 0.03f), tokens.accentMiddle.copy(alpha = 0.11f),
                tokens.accentEnd.copy(alpha = 0.04f)),
        )
        val light = Brush.horizontalGradient(
            0f to tokens.accentStart.copy(alpha = 0.05f),
            0.2f to tokens.accentStart.copy(alpha = 0.12f),
            0.45f to tokens.accentMiddle.copy(alpha = 0.25f),
            0.55f to tokens.accentEnd.copy(alpha = 0.30f),
            0.75f to tokens.accentMiddle.copy(alpha = 0.12f),
            1f to tokens.accentEnd.copy(alpha = 0.05f),
        )
        val volume = Brush.linearGradient(
            0f to tokens.accentStart.copy(alpha = 0.08f),
            0.48f to Color.Transparent,
            1f to tokens.surface.copy(alpha = 0.13f),
            start = Offset.Zero, end = Offset(0f, size.height.coerceAtLeast(1f)),
        )
        val rim = Brush.horizontalGradient(
            0f to tokens.accentStart.copy(alpha = 0f),
            0.25f to tokens.accentMiddle.copy(alpha = 0.14f),
            0.5f to tokens.accentEnd.copy(alpha = 0.34f),
            0.72f to tokens.accentMiddle.copy(alpha = 0.12f),
            1f to tokens.accentEnd.copy(alpha = 0f),
        )
        val rimStroke = Stroke(width = 0.65.dp.toPx(), cap = StrokeCap.Round)
        onDrawBehind {
            if (size.width > 0f && size.height > 0f) {
                drawPath(back, depth)
                drawPath(ribbon, light)
                drawPath(ribbon, volume)
                drawPath(edge, rim, style = rimStroke)
            }
        }
    })
}
