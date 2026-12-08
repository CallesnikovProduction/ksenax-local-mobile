package com.kolesnikovprod.ksetaorch.ui.main.center

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassActionPill
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily
import com.kolesnikovprod.ksetaorch.ui.theme.visuals

/**
 * Surreal landing content only; scene, chat state and navigation remain caller-owned.
 * A short or enlarged-font window scrolls the same content rather than clipping actions.
 * Wide windows reserve the right-hand scene and keep the wordmark's aspect ratio.
 * @since 0.4
 */
@Composable
internal fun SurrealCenterContent(
    theme: KsenaxThemeVisuals,
    isTypingStarted: Boolean,
    isAgenticModeSelected: Boolean,
    workingFolderPath: String,
    workingFolderError: String?,
    onWorkingFolderClick: () -> Unit,
    onLogoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = glassTokens(theme)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight * 1.3f
        val contentWidth = (maxWidth * if (wide) 0.4f else 0.72f).coerceAtMost(420.dp)
        Column(
            modifier = Modifier
                .align(if (wide) Alignment.TopStart else Alignment.TopCenter)
                .padding(start = if (wide) maxWidth * 0.055f else 0.dp)
                .width(contentWidth)
                .verticalScroll(rememberScrollState())
                .padding(top = (maxHeight * if (wide) 0.1f else 0.105f).coerceAtMost(84.dp), bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isAgenticModeSelected) {
                val density = LocalDensity.current
                val pathHeight = with(density) { (17.sp.toPx() * 2f).toDp() }
                Text(workingFolderPath, color = tokens.secondary, fontFamily = KsenaxFontFamily.MANROPE,
                    fontSize = 11.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().height(pathHeight).testTag("workspace_path"))
                Spacer(Modifier.height(12.dp))
            }
            KsenaxWordmark(tokens.light, onLogoClick,
                Modifier.fillMaxWidth().height((contentWidth / (565f / 104f)).coerceAtLeast(48.dp)))
            Spacer(Modifier.height(if (wide) 16.dp else 22.dp))
            StablePhraseRegion(theme.typingPhrases, Modifier.fillMaxWidth()) {
                SoftPhraseReveal(theme.typingPhrases, tokens.secondary, isTypingStarted, Modifier.fillMaxWidth())
            }
            if (isAgenticModeSelected) {
                Spacer(Modifier.height(20.dp))
                GlassActionPill(theme, "Рабочая папка", onWorkingFolderClick,
                    Modifier.fillMaxWidth().testTag("workspace_action"))
            }
            workingFolderError?.takeIf(String::isNotBlank)?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(error, color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
                    fontSize = 12.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * Reserves the maximum measured height of the real phrase deck at its current
 * width, font scale and inherited text style. Alpha frames never remeasure it.
 * The enclosing column scrolls in short windows, so a long phrase is not clipped.
 * @since 0.4
 */
@Composable
internal fun StablePhraseRegion(
    phrases: List<String>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val style = LocalTextStyle.current.merge(TextStyle(fontFamily = KsenaxFontFamily.MANROPE,
        fontSize = 13.sp, lineHeight = 21.sp, textAlign = TextAlign.Center))
    val measurer = rememberTextMeasurer(cacheSize = phrases.size.coerceAtLeast(1))
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth.coerceAtLeast(1)
        val phraseHeight = remember(phrases, width, style, measurer, density, direction) {
            phrases.maxOfOrNull { phrase ->
                measurer.measure(phrase, style, constraints = Constraints(maxWidth = width)).size.height
            } ?: 0
        }
        Box(Modifier.fillMaxWidth().height(with(density) { phraseHeight.toDp() }),
            contentAlignment = Alignment.TopCenter) { content() }
    }
}

/** Demonstration callbacks do not invoke SAF or About navigation. @since 0.4 */
@Preview(name = "Ksenax Center Content", widthDp = 390, heightDp = 600, backgroundColor = 0xFF101012, showBackground = true)
@Preview(name = "Ksenax Center — Landscape", widthDp = 780, heightDp = 270, backgroundColor = 0xFF101012, showBackground = true)
@Preview(name = "Ksenax Center — Large Font", widthDp = 320, heightDp = 380, fontScale = 1.8f, backgroundColor = 0xFF101012, showBackground = true)
@Composable
private fun SurrealCenterPreview() {
    SurrealCenterContent(KsenaxThemeId.SurrealFantasy.visuals, false, true,
        "Документы / Рабочая папка", null, {}, {})
}
