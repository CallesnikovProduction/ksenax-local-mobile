package com.kolesnikovprod.ksetaorch.communication.voice.view

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassProfile
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

/**
 * Amplitude-driven voice view. The caller owns capture, permissions and operation state.
 * A single resumed-only frame consumer samples the latest scalar at at most 30 Hz;
 * its state invalidates drawing without recomposing the input bar.
 *
 * @since 0.4
 */
@Composable
internal fun SurrealVoiceRecordingBar(
    theme: KsenaxThemeVisuals,
    isRecordingVoice: Boolean,
    isProcessingVoice: Boolean,
    voiceLevel: Float,
    modifier: Modifier = Modifier,
) {
    val tokens = remember(theme) { glassTokens(theme) }
    val latestLevel = rememberUpdatedState(voiceLevel)
    val inspecting = LocalInspectionMode.current
    val envelope = remember {
        VoiceRibbonEnvelope().also { state ->
            if (inspecting) repeat(36) { state.advance(voiceLevel, isRecordingVoice, 33f) }
        }
    }
    val drawRevision = remember { mutableIntStateOf(0) }
    val phase = remember { floatArrayOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner, isRecordingVoice, isProcessingVoice) {
        if (inspecting) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var previousFrame = 0L
            var pendingMillis = 0f
            var finishedMillis = 0f
            while (currentCoroutineContext().isActive) {
                val now = withFrameNanos { it }
                if (previousFrame == 0L) {
                    previousFrame = now
                    continue
                }
                pendingMillis += ((now - previousFrame) / 1_000_000f).coerceIn(0f, 100f)
                previousFrame = now
                if (pendingMillis < 32f) continue
                val elapsed = pendingMillis
                pendingMillis = 0f
                val motionScale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
                envelope.advance(latestLevel.value, isRecordingVoice,
                    if (motionScale == 0f) 280f else elapsed)
                if (motionScale > 0f) phase[0] = (phase[0] + elapsed / (1800f * motionScale)) % 1f
                else phase[0] = 0.5f
                drawRevision.intValue++
                if (!isRecordingVoice && !isProcessingVoice) {
                    finishedMillis += elapsed
                    if (finishedMillis >= 280f) break
                }
            }
        }
    }

    GlassSurface(
        theme = theme,
        control = true,
        profile = GlassProfile.Floating,
        modifier = modifier.semantics {
            stateDescription = when {
                isRecordingVoice -> "Идёт запись голоса"
                isProcessingVoice -> "Обработка голосового сообщения"
                else -> "Запись остановлена"
            }
        },
    ) {
        Spacer(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp).drawWithCache {
            val upper = Array(3) { Path() }
            val body = Array(3) { Path() }
            val points = FloatArray(VoiceRibbonEnvelope.SampleCount)
            val silver = tokens.light
            val lavender = tokens.accent
            val edge = Brush.horizontalGradient(
                0f to Color.Transparent, 0.25f to lavender.copy(alpha = 0.55f),
                0.51f to silver, 0.76f to lavender.copy(alpha = 0.7f), 1f to Color.Transparent,
            )
            val fill = Brush.verticalGradient(
                listOf(silver.copy(alpha = 0.48f), lavender.copy(alpha = 0.13f), Color.Transparent),
                startY = size.height * 0.12f, endY = size.height * 0.88f,
            )
            val axis = Brush.horizontalGradient(listOf(
                Color.Transparent, lavender.copy(alpha = 0.28f), Color.Transparent,
            ))
            val stroke = Stroke(1.dp.toPx(), cap = StrokeCap.Round)
            val glowStroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
            onDrawBehind {
                drawRevision.intValue // Frame state is observed exclusively by the drawing phase.
                val middle = size.height / 2f
                drawLine(axis, Offset(0f, middle), Offset(size.width, middle), strokeWidth = 0.8.dp.toPx())
                repeat(3) { ribbon ->
                    val line = upper[ribbon]
                    val ribbonBody = body[ribbon]
                    line.reset()
                    ribbonBody.reset()
                    val amplitude = size.height * (0.43f - ribbon * 0.075f)
                    for (i in points.indices) {
                        val x = i.toFloat() / points.lastIndex
                        val carrier = voiceRibbonCarrier(x, ribbon, phase[0])
                        points[i] = envelope.amplitudeAt(x) * carrier * amplitude
                    }
                    val step = size.width / points.lastIndex
                    line.moveTo(0f, middle - points[0])
                    ribbonBody.moveTo(0f, middle - points[0])
                    for (i in 1..points.lastIndex) {
                        // Flat tangents at knots bound interpolation to adjacent samples.
                        val startX = (i - 1) * step
                        val endX = i * step
                        val previousY = middle - points[i - 1]
                        val nextY = middle - points[i]
                        line.cubicTo(startX + step * 0.5f, previousY, endX - step * 0.5f, nextY, endX, nextY)
                        ribbonBody.cubicTo(startX + step * 0.5f, previousY, endX - step * 0.5f, nextY, endX, nextY)
                    }
                    for (i in points.lastIndex downTo 1) {
                        val startX = i * step
                        val endX = (i - 1) * step
                        val previousY = middle + points[i] * 0.32f
                        val nextY = middle + points[i - 1] * 0.32f
                        if (i == points.lastIndex) ribbonBody.lineTo(startX, previousY)
                        ribbonBody.cubicTo(startX - step * 0.5f, previousY, endX + step * 0.5f, nextY, endX, nextY)
                    }
                    ribbonBody.close()
                    drawPath(ribbonBody, fill, alpha = 0.8f - ribbon * 0.15f)
                    drawPath(line, edge, alpha = 0.075f, style = glowStroke)
                    drawPath(line, edge, alpha = 0.85f - ribbon * 0.2f, style = stroke)
                }
                if (isProcessingVoice && !isRecordingVoice && envelope.isSettled) {
                    val lightRadius = (size.width * 0.15f).coerceAtLeast(1f)
                    val head = -lightRadius + (size.width + 2f * lightRadius) * phase[0]
                    val light = Brush.radialGradient(
                        listOf(silver.copy(alpha = 0.92f), lavender.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(head, middle), radius = lightRadius,
                    )
                    drawLine(light, Offset(0f, middle), Offset(size.width, middle), strokeWidth = 1.6.dp.toPx())
                    drawLine(light, Offset(0f, middle), Offset(size.width, middle), alpha = 0.18f, strokeWidth = 5.dp.toPx())
                }
            }
        })
    }
}
