package com.kolesnikovprod.ksetaorch.ui.main.overlays

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.theme.LocalKsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.OVERLAY_CARD_BACKGROUND_COLOUR
import com.kolesnikovprod.ksetaorch.ui.theme.design.OVERLAY_GRADIENT_MASK_COLOUR

/**
 * Общая пиксельная карточка overlay.
 *
 * Пустой tap-detector не объявляет карточку кнопкой в accessibility-дереве,
 * но не пропускает нажатие к fullscreen-dismiss слою позади неё. Реальные
 * кнопки внутри content сохраняют собственную обработку.
 *
 * @since 0.3
 */
@Composable
internal fun PixelOverlayCard(
    modifier: Modifier = Modifier,
    borderWidth: Dp = 1.dp,
    content: @Composable () -> Unit,
) {
    val theme = LocalKsenaxThemeVisuals.current

    Box(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures(onTap = {})
        },
    ) {
        PixelSteppedCornerFrame(
            brush = theme.overlayMainBrush,
            backgroundColor = OVERLAY_CARD_BACKGROUND_COLOUR,
            strokeWidth = borderWidth,
            modifier = Modifier.matchParentSize(),
        )
        content()
    }
}

/**
 * Рисует тонкую градиентную рамку с двумя ортогональными пиксельными
 * ступенями на каждом углу.
 *
 * Компонент не размещает контент и не обрабатывает события, поэтому может
 * переиспользоваться install- и validation-overlay.
 *
 * @since 0.3
 */
@Composable
internal fun PixelSteppedCornerFrame(
    brush: Brush,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 1.dp,
) {
    Canvas(modifier = modifier) {
        val strokeWidthPx = strokeWidth.toPx()
        val edge = strokeWidthPx / 2f
        val step = 4.dp.toPx()
        val corner = step * 2f
        val left = edge
        val top = edge
        val right = size.width - edge
        val bottom = size.height - edge
        val path = Path().apply {
            moveTo(left + corner, top)
            lineTo(right - corner, top)
            lineTo(right - corner, top + step)
            lineTo(right - step, top + step)
            lineTo(right - step, top + corner)
            lineTo(right, top + corner)
            lineTo(right, bottom - corner)
            lineTo(right - step, bottom - corner)
            lineTo(right - step, bottom - step)
            lineTo(right - corner, bottom - step)
            lineTo(right - corner, bottom)
            lineTo(left + corner, bottom)
            lineTo(left + corner, bottom - step)
            lineTo(left + step, bottom - step)
            lineTo(left + step, bottom - corner)
            lineTo(left, bottom - corner)
            lineTo(left, top + corner)
            lineTo(left + step, top + corner)
            lineTo(left + step, top + step)
            lineTo(left + corner, top + step)
            close()
        }

        drawPath(
            path = path,
            color = backgroundColor,
        )
        drawPath(
            path = path,
            brush = brush,
            style = Stroke(
                width = strokeWidthPx,
                join = StrokeJoin.Miter,
            ),
        )
    }
}

@Composable
internal fun DownloadGradientText(
    text: String,
    brush: Brush,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = OVERLAY_GRADIENT_MASK_COLOUR,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontFamily = fontFamily,
        textAlign = TextAlign.Center,
        modifier = modifier
            .graphicsLayer(
                compositingStrategy = CompositingStrategy.Offscreen,
            )
            .drawWithCache {
                onDrawWithContent {
                    drawContent()
                    drawRect(
                        brush = brush,
                        blendMode = BlendMode.SrcAtop,
                    )
                }
            },
    )
}
