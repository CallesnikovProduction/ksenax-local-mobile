package com.kolesnikovprod.ksetaorch.ui.shared.pixel

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Отрисовка самого bottom-бара, не кнопок.
 *
 * @since 0.2
 * @since 0.4 Общая рамка для действующих пиксельных тем.
 * @author Stephan Kolesnikov
 */
@Composable
internal fun PixelBarFrame(
    frameBrush: Brush,
    modifier:   Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val pixel = 1.5.dp.toPx()
        val stroke = pixel * 2
        val bg = Color(0xFF05070A)

        drawRect(
            color = bg,
            topLeft = Offset(stroke, stroke),
            size = Size(size.width - stroke * 2, size.height - stroke * 2),
        )

        drawRect(
            brush = frameBrush,
            topLeft = Offset(stroke * 3, 0f),
            size = Size(size.width - stroke * 6, stroke),
        )
        drawRect(
            brush = frameBrush,
            topLeft = Offset(stroke * 3, size.height - stroke),
            size = Size(size.width - stroke * 6, stroke),
        )
        drawRect(
            brush = frameBrush,
            topLeft = Offset(0f, stroke * 3),
            size = Size(stroke, size.height - stroke * 6),
        )
        drawRect(
            brush = frameBrush,
            topLeft = Offset(size.width - stroke, stroke * 3),
            size = Size(stroke, size.height - stroke * 6),
        )

        drawRect(frameBrush, Offset(stroke * 2, stroke), Size(stroke, stroke))
        drawRect(Color.Black, Offset(stroke, stroke), Size(stroke, stroke))
        drawRect(frameBrush, Offset(stroke, stroke * 2), Size(stroke, stroke))

        drawRect(frameBrush, Offset(size.width - stroke * 3, stroke), Size(stroke, stroke))
        drawRect(frameBrush, Offset(size.width - stroke * 2, stroke * 2), Size(stroke, stroke))

        drawRect(frameBrush, Offset(stroke, size.height - stroke * 3), Size(stroke, stroke))
        drawRect(frameBrush, Offset(stroke * 2, size.height - stroke * 2), Size(stroke, stroke))

        drawRect(frameBrush, Offset(size.width - stroke * 2, size.height - stroke * 3), Size(stroke, stroke))
        drawRect(frameBrush, Offset(size.width - stroke * 3, size.height - stroke * 2), Size(stroke, stroke))
    }
}
