package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.components.KsenaxBackArrowButton
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

// Still owned by the non-migrated settings screens; not used by model selection.
/**
 * Unchanged back control retained for ThemeSwitcherScreen.
 *
 * @since 0.4
 */
@Composable
internal fun PixelBackButton(brush: Brush, onClick: () -> Unit, modifier: Modifier = Modifier) {
    KsenaxBackArrowButton(brush = brush, onClick = onClick, pointsLeft = true, modifier = modifier.size(40.dp))
}

/**
 * Existing text renderer retained for the other settings screens.
 *
 * @since 0.4
 */
@Composable
internal fun GradientText(
    text: String, fontSize: TextUnit, lineHeight: TextUnit, brush: Brush,
    modifier: Modifier = Modifier, fontFamily: FontFamily = KsenaxFontFamily.SETTINGS_MINECRAFT,
    textAlign: TextAlign = TextAlign.Start,
) {
    Text(text = text, color = Color.White, fontFamily = fontFamily, fontSize = fontSize,
        lineHeight = lineHeight, textAlign = textAlign,
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithCache {
            onDrawWithContent { drawContent(); drawRect(brush = brush, blendMode = BlendMode.SrcAtop) }
        })
}
