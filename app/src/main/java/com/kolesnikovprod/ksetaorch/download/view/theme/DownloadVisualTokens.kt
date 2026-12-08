package com.kolesnikovprod.ksetaorch.download.view.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.LocalKsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.SurrealFantasyPalette

/** Local glass palette; never changes the host theme or its typography. @since 0.4 */
@Immutable
internal data class DownloadVisualTokens(
    val surface: Color,
    val raised: Color,
    val text: Color,
    val secondary: Color,
    val muted: Color,
    val accentStart: Color,
    val accentMiddle: Color,
    val accentEnd: Color,
    val error: Color,
) {
    val accentBrush: Brush
        get() = Brush.horizontalGradient(listOf(accentStart, accentMiddle, accentEnd))
}

internal fun downloadVisualTokens(theme: KsenaxThemeVisuals): DownloadVisualTokens {
    if (theme.id == KsenaxThemeId.SurrealFantasy) return with(SurrealFantasyPalette) {
        DownloadVisualTokens(surface, raised, text, secondary, muted,
            silver, reflection, light, destructive)
    }
    if (theme.id == KsenaxThemeId.CozyCode) {
        return DownloadVisualTokens(
            surface = Color(0xF214112B), raised = Color(0xFF2B2449),
            text = Color(0xFFF5F1FF), secondary = Color(0xFFB9AFD2),
            muted = Color(0xFF81759D), accentStart = Color(0xFF9BB9FF),
            accentMiddle = Color(0xFFAA83F3), accentEnd = Color(0xFFF1A1DC),
            error = Color(0xFFFFB4C8),
        )
    }
    val colors = theme.markerColors.ifEmpty { listOf(theme.accentColor) }
    return DownloadVisualTokens(
        surface = lerp(Color(0xFF101219), theme.accentColor, 0.06f).copy(alpha = 0.96f),
        raised = lerp(Color(0xFF22242F), theme.accentColor, 0.12f),
        text = Color(0xFFF5F4F8),
        secondary = lerp(theme.mutedColor, Color.White, 0.35f),
        muted = theme.mutedColor,
        accentStart = colors.first(), accentMiddle = colors[colors.size / 2],
        accentEnd = colors.last(), error = Color(0xFFFFB4C8),
    )
}

@Composable
internal fun currentDownloadTokens(): DownloadVisualTokens =
    downloadVisualTokens(LocalKsenaxThemeVisuals.current)
