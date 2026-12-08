package com.kolesnikovprod.ksetaorch.download.view.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadRibbon
import com.kolesnikovprod.ksetaorch.download.view.theme.currentDownloadTokens
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassProfile
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.LocalKsenaxThemeVisuals

/** Glass approximation without backdrop capture, blur or offscreen buffers. @since 0.4 */
@Composable
internal fun DownloadGlassSurface(
    modifier: Modifier = Modifier,
    ribbon: Boolean = false,
    ribbonHeight: Dp = 48.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = currentDownloadTokens()
    val theme = LocalKsenaxThemeVisuals.current
    if (theme.id == KsenaxThemeId.SurrealFantasy) {
        GlassSurface(theme, modifier.pointerInput(Unit) { detectTapGestures(onTap = {}) },
            profile = GlassProfile.Floating) {
            if (ribbon) DownloadRibbon(tokens, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(ribbonHeight))
            content()
        }
        return
    }
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
            .drawWithCache {
                val corner = CornerRadius(28.dp.toPx())
                val border = Brush.linearGradient(
                    listOf(tokens.accentStart, tokens.accentMiddle, tokens.accentEnd),
                    end = Offset(size.width, size.height),
                )
                onDrawBehind {
                    for (layer in 3 downTo 1) {
                        drawRoundRect(
                            brush = border, cornerRadius = corner,
                            style = Stroke((layer * 5).dp.toPx()), alpha = 0.012f,
                        )
                    }
                }
            },
    ) {
        Box(
            modifier = Modifier.clip(shape).background(tokens.surface)
                .drawWithCache {
                    val cool = Brush.radialGradient(
                        listOf(tokens.accentStart.copy(alpha = 0.13f), Color.Transparent),
                        center = Offset(0f, 0f), radius = size.width * 0.85f,
                    )
                    val warm = Brush.radialGradient(
                        listOf(tokens.accentEnd.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width, size.height * 0.14f), radius = size.width * 0.8f,
                    )
                    val border = Brush.linearGradient(
                        listOf(tokens.accentStart.copy(alpha = 0.8f),
                            tokens.accentMiddle.copy(alpha = 0.45f), tokens.accentEnd.copy(alpha = 0.75f)),
                        end = Offset(size.width, size.height),
                    )
                    val inset = 0.65.dp.toPx()
                    onDrawWithContent {
                        drawRect(cool)
                        drawRect(warm)
                        drawContent()
                        drawRoundRect(
                            brush = border, topLeft = Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(28.dp.toPx()), style = Stroke(1.3.dp.toPx()),
                        )
                    }
                },
        ) {
            if (ribbon) {
                DownloadRibbon(tokens, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(ribbonHeight))
            }
            content()
        }
    }
}
