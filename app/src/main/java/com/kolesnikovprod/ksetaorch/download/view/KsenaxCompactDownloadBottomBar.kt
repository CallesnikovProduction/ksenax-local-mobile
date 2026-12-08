package com.kolesnikovprod.ksetaorch.download.view

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadProgressBar
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadProgressRing
import com.kolesnikovprod.ksetaorch.download.view.theme.DownloadTypography
import com.kolesnikovprod.ksetaorch.ui.components.KsenaxPressableBox
import com.kolesnikovprod.ksetaorch.ui.components.PixelGradientSpinner
import com.kolesnikovprod.ksetaorch.ui.components.PixelSegmentedProgressBar
import com.kolesnikovprod.ksetaorch.ui.components.whileKsenaxPressed
import com.kolesnikovprod.ksetaorch.ui.shared.pixel.PixelBarFrame
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassProfile
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.LocalKsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily
import com.kolesnikovprod.ksetaorch.ui.theme.design.OVERLAY_COVERED_TEXT_COLOUR
import com.kolesnikovprod.ksetaorch.ui.theme.design.OVERLAY_CURRENT_MINT_COLOUR

/**
 * Stateless minimized install view. Expanding delegates to the existing callback;
 * the same presentation drives the ring, bar, model name and verification stage.
 * Other themes retain their existing pixel rendering.
 *
 * @since 0.4
 */
@Composable
internal fun KsenaxCompactDownloadBottomBar(
    theme: KsenaxThemeVisuals,
    presentation: KsenaxDownloadPresentation,
    onClick: () -> Unit,
    bottomContentPadding: Dp = 0.dp,
    onHeightChanged: (Dp) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val currentOnHeightChanged by rememberUpdatedState(onHeightChanged)
    var measuredHeight by remember { mutableStateOf(70.dp) }
    val surreal = theme.id == KsenaxThemeId.SurrealFantasy
    val topPadding = if (surreal) 8.dp else 44.dp
    LaunchedEffect(measuredHeight, bottomContentPadding, topPadding) {
        currentOnHeightChanged(measuredHeight + topPadding + bottomContentPadding)
    }
    Box(
        modifier.fillMaxWidth().then(if (surreal)
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)) else Modifier)
            .padding(horizontal = 13.dp)
            .padding(top = topPadding, bottom = bottomContentPadding),
        contentAlignment = Alignment.Center,
    ) {
        val measured = Modifier.onSizeChanged { size ->
            measuredHeight = with(density) { size.height.toDp() }
        }
        if (surreal) {
            CompositionLocalProvider(LocalKsenaxThemeVisuals provides theme) {
                DownloadTypography {
                    CompactGlassDownload(presentation, theme, onClick,
                        measured.widthIn(max = 680.dp).fillMaxWidth())
                }
            }
        } else {
            CompactPixelDownload(presentation, theme, onClick, measured.fillMaxWidth().height(70.dp))
        }
    }
}

/** The compact drawing reuses the full download view's robot and progress semantics. @since 0.4 */
@Composable
private fun CompactGlassDownload(
    presentation: KsenaxDownloadPresentation,
    theme: KsenaxThemeVisuals,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val tokens = glassTokens(theme)
    GlassSurface(theme, modifier.heightIn(min = 76.dp), onClick = onClick, control = true, profile = GlassProfile.Floating) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DownloadProgressRing(presentation.progress, presentation.isProgressIndeterminate, Modifier.size(48.dp))
            Box(Modifier.width(1.dp).height(44.dp).background(Brush.verticalGradient(listOf(
                tokens.edge.copy(alpha = 0.03f), tokens.light.copy(alpha = 0.48f), tokens.edge.copy(alpha = 0.03f),
            ))))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(presentation.modelName, color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
                        fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    CompactSparkle(theme, Modifier.size(10.dp))
                    Text(presentation.stageDescription, color = tokens.secondary,
                        fontFamily = KsenaxFontFamily.MANROPE, fontSize = 10.sp, lineHeight = 14.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                DownloadProgressBar(presentation.progress, presentation.isProgressIndeterminate,
                    Modifier.fillMaxWidth(), compact = true)
            }
        }
    }
}

/** @since 0.4 */
@Composable
private fun CompactSparkle(theme: KsenaxThemeVisuals, modifier: Modifier) {
    val color = glassTokens(theme).light
    Spacer(modifier.drawWithCache {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val path = Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx * 1.2f, cy * 0.8f, size.width, cy)
            quadraticTo(cx * 1.2f, cy * 1.2f, cx, size.height)
            quadraticTo(cx * 0.8f, cy * 1.2f, 0f, cy)
            quadraticTo(cx * 0.8f, cy * 0.8f, cx, 0f)
            close()
        }
        onDrawBehind { drawPath(path, color.copy(alpha = 0.6f)) }
    })
}

/** Existing non-Surreal material remains an active consumer of shared pixel graphics. @since 0.4 */
@Composable
private fun CompactPixelDownload(
    presentation: KsenaxDownloadPresentation,
    theme: KsenaxThemeVisuals,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    KsenaxPressableBox(onClick = onClick, modifier = modifier) { pressed ->
        val pressedBrush = theme.overlayMainBrush.whileKsenaxPressed(pressed)
        PixelBarFrame(modifier = Modifier.matchParentSize(), frameBrush = pressedBrush)
        Row(Modifier.fillMaxSize().padding(horizontal = 15.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            PixelGradientSpinner(gradientColors = theme.markerColors, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(12.dp))
            PixelSegmentedProgressBar(
                progress = presentation.progress, activeBrush = pressedBrush, borderBrush = pressedBrush,
                activeTextColor = OVERLAY_CURRENT_MINT_COLOUR, coveredTextColor = OVERLAY_COVERED_TEXT_COLOUR,
                modifier = Modifier.weight(1f).height(36.dp),
            )
        }
    }
}
