package com.kolesnikovprod.ksetaorch.ui.main.topbar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import com.kolesnikovprod.ksetaorch.ui.main.mode.ModeSelector
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/** The same panel action, with a rounded, non-pixel glyph. @since 0.4 */
@Composable
internal fun GlassMenuButton(theme: KsenaxThemeVisuals, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = glassTokens(theme).text
    GlassSurface(theme, modifier.size(48.dp).semantics { contentDescription = label }, onClick, control = true) {
        Canvas(Modifier.align(Alignment.Center).size(22.dp)) {
            repeat(3) { index ->
                val y = size.height * (0.25f + index * 0.25f)
                drawLine(color, Offset(0f, y), Offset(size.width, y), 1.8.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

/** Uses the existing three mode choices and caller-owned selection. @since 0.4 */
@Composable
internal fun SurrealModeSelect(
    theme: KsenaxThemeVisuals,
    selectedMode: ChatMode?,
    onModeSelected: (ChatMode) -> Unit,
    workingFolderPath: String = "",
    onWorkingFolderClick: () -> Unit = {},
) {
    ModeSelector(theme, selectedMode, onModeSelected, workingFolderPath, onWorkingFolderClick)
}

/** An active chat remains a badge rather than a mode-switching control. @since 0.4 */
@Composable
internal fun SurrealModeBadge(theme: KsenaxThemeVisuals, mode: ChatMode, chatTitle: String?, modifier: Modifier) {
    GlassSurface(theme, modifier.heightIn(min = 48.dp), control = true) {
        Text(listOfNotNull(mode.label, chatTitle?.takeIf(String::isNotBlank)).joinToString(" · "),
            color = glassTokens(theme).text, fontFamily = KsenaxFontFamily.MANROPE,
            fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 18.dp, vertical = 10.dp))
    }
}
