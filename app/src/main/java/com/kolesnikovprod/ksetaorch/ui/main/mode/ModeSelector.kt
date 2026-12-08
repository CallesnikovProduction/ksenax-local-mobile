package com.kolesnikovprod.ksetaorch.ui.main.mode

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/** A centered anchor opens a native mode panel; selection always remains caller-owned. @since 0.4 */
@Composable
internal fun ModeSelector(
    theme: KsenaxThemeVisuals,
    selectedMode: ChatMode?,
    onModeSelected: (ChatMode) -> Unit,
    workingFolderPath: String,
    onWorkingFolderClick: () -> Unit,
) {
    val selected = selectedMode ?: ChatMode.Basic
    var expanded by rememberSaveable { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val labelStyle = TextStyle(fontFamily = KsenaxFontFamily.MANROPE, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val width = remember(measurer, density.density, fontScale) {
        with(density) { ChatMode.entries.maxOf { measurer.measure(it.label, labelStyle).size.width }.toDp() + 40.dp }
            .coerceIn(100.dp, 180.dp)
    }
    BoxWithConstraints {
        // The anchor's center stays the screen center; reserve both menu-sized side gutters.
        val fittedWidth = width.coerceAtMost((maxWidth - 104.dp).coerceAtLeast(96.dp))
        GlassSurface(theme, Modifier.width(fittedWidth).heightIn(min = 48.dp).semantics {
            stateDescription = if (expanded) "Выбор режима открыт" else "Выбор режима закрыт"
        }, onClick = { expanded = true }, control = true) {
            Text(selected.label, color = glassTokens(theme).text, style = labelStyle,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
    if (expanded) ModeSelectionPanel(theme, selected, onModeSelected, workingFolderPath,
        onWorkingFolderClick, onDismiss = { expanded = false })
}
