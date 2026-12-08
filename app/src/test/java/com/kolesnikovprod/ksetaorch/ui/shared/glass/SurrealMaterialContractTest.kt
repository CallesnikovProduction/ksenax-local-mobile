package com.kolesnikovprod.ksetaorch.ui.shared.glass

import androidx.compose.ui.graphics.Color
import com.kolesnikovprod.ksetaorch.download.view.theme.downloadVisualTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow

/** Protects neutral roles, opaque popup readability and a single palette across features. @since 0.4 */
class SurrealMaterialContractTest {
    @Test fun decorativeRolesAreNeutralAndPopupBodyIsOpaque() {
        val tokens = glassTokens(KsenaxThemeId.SurrealFantasy.visuals)
        for (color in listOf(tokens.background, tokens.surface, tokens.edge, tokens.text,
            tokens.secondary, tokens.accent, tokens.light)) {
            assertTrue(abs(color.red - color.green) <= 0.02f)
            assertTrue(abs(color.red - color.blue) <= 0.04f)
        }
        assertEquals(1f, tokens.surface.alpha, 0f)
    }
    @Test fun bodyAndMenuTextHaveReadableContrast() {
        val tokens = glassTokens(KsenaxThemeId.SurrealFantasy.visuals)
        for (foreground in listOf(tokens.text, tokens.secondary, tokens.destructive)) {
            assertTrue("contrast for $foreground", contrast(foreground, tokens.surface) >= 4.5)
        }
    }
    @Test fun downloadAndCommonMaterialShareRoles() {
        val theme = KsenaxThemeId.SurrealFantasy.visuals
        val glass = glassTokens(theme)
        val download = downloadVisualTokens(theme)
        assertEquals(glass.surface, download.surface)
        assertEquals(glass.text, download.text)
        assertEquals(glass.secondary, download.secondary)
        assertEquals(glass.light, download.accentEnd)
        assertEquals(glass.destructive, download.error)
    }
    private fun contrast(a: Color, b: Color): Double {
        fun luminance(c: Color): Double {
            fun channel(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
            return channel(c.red) * 0.2126 + channel(c.green) * 0.7152 + channel(c.blue) * 0.0722
        }
        return (maxOf(luminance(a), luminance(b)) + 0.05) / (minOf(luminance(a), luminance(b)) + 0.05)
    }
}
