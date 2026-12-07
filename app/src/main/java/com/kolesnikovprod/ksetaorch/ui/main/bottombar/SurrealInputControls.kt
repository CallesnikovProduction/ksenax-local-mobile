package com.kolesnikovprod.ksetaorch.ui.main.bottombar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals

/** Only the recorder snapshot enables the coral recording light. @since 0.4 */
@Composable
internal fun SurrealMicButton(theme: KsenaxThemeVisuals, recording: Boolean, permission: Boolean, onClick: () -> Unit) {
    val tokens = glassTokens(theme)
    val color by animateColorAsState(if (recording) tokens.recording else tokens.text, tween(200), label = "recording coral")
    val label = stringResource(if (recording) R.string.voice_stop_recording else R.string.voice_input)
    val status = stringResource(if (recording) R.string.voice_recording else if (!permission) R.string.voice_permission_required else R.string.voice_idle)
    IconButton(onClick, Modifier.size(48.dp).semantics { contentDescription = label; stateDescription = status }) {
        Canvas(Modifier.size(24.dp)) {
            val w = size.width
            val h = size.height
            if (recording) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.16f), Color.Transparent)), radius = w * 0.8f)
            drawRoundRect(color, Offset(w * 0.36f, h * 0.08f), Size(w * 0.28f, h * 0.51f),
                CornerRadius(w * 0.14f), style = Stroke(1.7.dp.toPx()))
            val cradle = Path().apply { moveTo(w * 0.22f, h * 0.4f); lineTo(w * 0.22f, h * 0.5f)
                cubicTo(w * 0.22f, h * 0.83f, w * 0.78f, h * 0.83f, w * 0.78f, h * 0.5f); lineTo(w * 0.78f, h * 0.4f) }
            drawPath(cradle, color, style = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round))
            drawLine(color, Offset(w * 0.5f, h * 0.75f), Offset(w * 0.5f, h * 0.94f), 1.7.dp.toPx(), StrokeCap.Round)
            drawLine(color, Offset(w * 0.34f, h * 0.94f), Offset(w * 0.66f, h * 0.94f), 1.7.dp.toPx(), StrokeCap.Round)
            if (!permission) drawLine(tokens.secondary, Offset(w * 0.08f, h * 0.9f), Offset(w * 0.92f, h * 0.1f), 1.6.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** Stop and send remain distinct accessible actions with the existing callbacks. @since 0.4 */
@Composable
internal fun SurrealSendButton(theme: KsenaxThemeVisuals, generating: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val tokens = glassTokens(theme)
    val label = stringResource(if (generating) R.string.voice_stop_generation else R.string.voice_send)
    GlassSurface(theme, Modifier.size(48.dp).semantics { contentDescription = label }, onClick, enabled, control = true) {
        Canvas(Modifier.align(Alignment.Center).size(24.dp)) {
            val color = tokens.text.copy(alpha = if (enabled) 1f else 0.35f)
            if (generating) drawRoundRect(color, Offset(size.width * 0.25f, size.height * 0.25f), size * 0.5f, CornerRadius(2.dp.toPx()))
            else {
                val w = size.width
                val h = size.height
                val plane = Path().apply { moveTo(w * 0.08f, h * 0.4f); lineTo(w * 0.92f, h * 0.1f)
                    lineTo(w * 0.64f, h * 0.92f); lineTo(w * 0.43f, h * 0.58f); close()
                    moveTo(w * 0.43f, h * 0.58f); lineTo(w * 0.92f, h * 0.1f) }
                drawPath(plane, color, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
