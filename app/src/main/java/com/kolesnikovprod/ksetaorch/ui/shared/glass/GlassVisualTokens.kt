package com.kolesnikovprod.ksetaorch.ui.shared.glass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.SurrealFantasyPalette

/**
 * Screen-local glass material; never changes the global theme.
 *
 * @since 0.4
 */
@Immutable
internal data class GlassVisualTokens(
    /**
     * Base screen fill.
     *
     * @since 0.4
     */
    val background: Color,
    /**
     * Card glass body.
     *
     * @since 0.4
     */
    val surface: Color,
    /**
     * Unselected outline.
     *
     * @since 0.4
     */
    val edge: Color,
    /**
     * Primary foreground.
     *
     * @since 0.4
     */
    val text: Color,
    /**
     * Description foreground.
     *
     * @since 0.4
     */
    val secondary: Color,
    /**
     * Theme-derived chromatic light.
     *
     * @since 0.4
     */
    val accent: Color,
    /**
     * Bright fold and selected-outline light.
     *
     * @since 0.4
     */
    val light: Color,
    /** Solid input surface; it carries no internal reflections. @since 0.4 */
    val inputSurface: Color = surface,
    /** Functional recording indicator, independent of decorative light. @since 0.4 */
    val recording: Color = accent,
    /** Destructive actions, never used as decorative lighting. @since 0.4 */
    val destructive: Color = SurrealFantasyPalette.destructive,
)

/**
 * Maps the active stable theme identity without modifying its global tokens.
 *
 * @since 0.4
 */
internal fun glassTokens(theme: KsenaxThemeVisuals): GlassVisualTokens =
    if (theme.id == KsenaxThemeId.SurrealFantasy) GlassVisualTokens(
        SurrealFantasyPalette.background, SurrealFantasyPalette.surface, SurrealFantasyPalette.edge,
        SurrealFantasyPalette.text, SurrealFantasyPalette.secondary, SurrealFantasyPalette.reflection,
        SurrealFantasyPalette.light, inputSurface = SurrealFantasyPalette.surface,
        recording = SurrealFantasyPalette.recording, destructive = SurrealFantasyPalette.destructive,
    ) else GlassVisualTokens(
        lerp(Color(0xFF090A10), theme.accentColor, 0.025f),
        lerp(Color(0xFF191925), theme.accentColor, 0.06f), theme.mutedColor,
        Color(0xFFF3F2F8), lerp(theme.mutedColor, Color.White, 0.35f),
        theme.accentColor, lerp(theme.accentColor, Color.White, 0.65f),
    )
