package com.kolesnikovprod.ksetaorch.download.view.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadIcon
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadRobotFace
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadSymbol
import com.kolesnikovprod.ksetaorch.download.view.normalizedDownloadProgress
import com.kolesnikovprod.ksetaorch.download.view.theme.currentDownloadTokens
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentationStage
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun DownloadProgressRing(progress: Float, indeterminate: Boolean, modifier: Modifier = Modifier) {
    val tokens = currentDownloadTokens()
    val rotation = if (indeterminate) {
        val transition = rememberInfiniteTransition(label = "unknown transfer")
        val angle by transition.animateFloat(0f, 360f,
            infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "ring")
        angle
    } else 0f
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            val stroke = size.minDimension * 0.055f
            val inset = stroke * 1.6f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val origin = Offset(inset, inset)
            val safe = normalizedDownloadProgress(progress)
            val sweep = if (indeterminate) 78f else safe * 360f
            drawArc(tokens.raised, 0f, 360f, false, origin, arcSize, style = Stroke(stroke))
            if (sweep > 0f) {
                rotate(-90f + rotation) {
                    val brush = Brush.sweepGradient(
                        0f to tokens.accentMiddle, 0.5f to tokens.accentEnd,
                        1f to tokens.accentMiddle, center = center,
                    )
                    drawArc(brush, 0f, sweep, false, origin, arcSize,
                        alpha = 0.07f, style = Stroke(stroke * 2f, cap = StrokeCap.Round))
                    drawArc(brush, 0f, sweep, false, origin, arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round))
                }
                val angle = Math.toRadians((sweep - 90f + rotation).toDouble())
                val end = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (arcSize.width / 2f)
                drawCircle(Brush.radialGradient(listOf(tokens.accentEnd.copy(alpha = 0.3f), Color.Transparent),
                    center = end, radius = stroke * 2f), radius = stroke * 2f, center = end)
            }
        }
        DownloadRobotFace(tokens, Modifier.fillMaxSize())
    }
}

/** Sole progress announcement; the decorative ring and percentage are silent. @since 0.4 */
@Composable
internal fun DownloadProgressBar(progress: Float, indeterminate: Boolean, modifier: Modifier = Modifier, compact: Boolean = false) {
    val tokens = currentDownloadTokens()
    val safe = normalizedDownloadProgress(progress)
    val percent = if (indeterminate) stringResource(R.string.download_unknown) else "${(safe * 100).roundToInt()} %"
    Box(
        modifier.heightIn(min = if (compact) 24.dp else 28.dp).semantics {
            progressBarRangeInfo = if (indeterminate) ProgressBarRangeInfo.Indeterminate
            else ProgressBarRangeInfo(safe, 0f..1f)
        }.clip(CircleShape).background(tokens.surface)
            .drawWithCache {
                val fill = Brush.horizontalGradient(listOf(tokens.accentMiddle, tokens.accentEnd))
                val border = tokens.accentBrush
                onDrawBehind {
                    if (!indeterminate && safe > 0f) {
                        drawRoundRect(fill, size = Size(size.width * safe, size.height), cornerRadius = CornerRadius(size.height / 2))
                    }
                    drawRoundRect(border, cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
                }
            }, contentAlignment = Alignment.CenterEnd,
    ) {
        Text(percent, color = tokens.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                .background(tokens.surface.copy(alpha = 0.7f), CircleShape)
                .padding(horizontal = 4.dp).clearAndSetSemantics {})
    }
}

@Composable
internal fun DownloadMetrics(presentation: KsenaxDownloadPresentation) {
    val tokens = currentDownloadTokens()
    val texts = listOf(presentation.transferredText, presentation.speedText ?: "—", presentation.etaText ?: "—")
    val labels = listOf(
        stringResource(R.string.download_metric_bytes, texts[0]),
        stringResource(R.string.download_metric_speed, texts[1]),
        stringResource(R.string.download_metric_eta, texts[2]),
    )
    val symbols = listOf(DownloadSymbol.Download, DownloadSymbol.Speed, DownloadSymbol.Clock)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        texts.forEachIndexed { index, text ->
            if (index > 0) Box(Modifier.size(width = 1.dp, height = 22.dp).background(tokens.muted.copy(alpha = 0.35f)))
            Row(Modifier.weight(if (index == 0) 1.35f else 1f).padding(horizontal = 4.dp)
                .clearAndSetSemantics { contentDescription = labels[index] },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
                DownloadIcon(symbols[index], tokens.secondary, Modifier.size(18.dp))
                Text(text, color = tokens.secondary, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.weight(1f, fill = false))
            }
        }
    }
}

@Composable
internal fun DownloadStageIndicator(stage: KsenaxDownloadPresentationStage, compact: Boolean = false) {
    val tokens = currentDownloadTokens()
    val labels = listOf(stringResource(R.string.download_stage_transfer), stringResource(R.string.download_stage_verify))
    val done = stringResource(R.string.download_stage_done)
    val active = stringResource(R.string.download_stage_active)
    val pending = stringResource(R.string.download_stage_pending)
    Box(Modifier.widthIn(max = 440.dp).fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(if (compact) 26.dp else 36.dp)) {
            drawLine(tokens.muted.copy(alpha = 0.4f), Offset(size.width / 4, size.height / 2),
                Offset(size.width * 3 / 4, size.height / 2), strokeWidth = 1.5.dp.toPx())
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { index, label ->
                val complete = stage == KsenaxDownloadPresentationStage.Completed ||
                    (index == 0 && stage == KsenaxDownloadPresentationStage.Verification)
                val current = if (index == 0) stage == KsenaxDownloadPresentationStage.Download
                    else stage == KsenaxDownloadPresentationStage.Verification
                val color = if (complete || current) tokens.accentStart else tokens.muted
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {
                    stateDescription = when { complete -> done; current -> active; else -> pending }
                }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(if (compact) 26.dp else 36.dp).clip(CircleShape).background(tokens.surface)
                        .border(1.4.dp, color, CircleShape), contentAlignment = Alignment.Center) {
                        DownloadIcon(if (complete || index == 1) DownloadSymbol.Check else DownloadSymbol.Download,
                            color, Modifier.size(if (compact) 17.dp else 21.dp))
                    }
                    Spacer(Modifier.height(if (compact) 3.dp else 6.dp))
                    Text(label, color = if (current || complete) tokens.text else tokens.secondary,
                        fontSize = if (compact) 11.sp else 12.sp,
                        lineHeight = if (compact) 14.sp else 20.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
