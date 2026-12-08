package com.kolesnikovprod.ksetaorch.ui.main.mode

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassIconButton
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassProfile
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/** Native focus/Back ownership, safe bounds and one stable track alongside scrollable details. @since 0.4 */
@Composable
internal fun ModeSelectionPanel(
    theme: KsenaxThemeVisuals,
    selected: ChatMode,
    onModeSelected: (ChatMode) -> Unit,
    workingFolderPath: String,
    onWorkingFolderClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    var previewMode by remember(selected) { mutableStateOf(selected) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().pointerInput(onDismiss) { detectTapGestures(onTap = { onDismiss() }) }
            .windowInsetsPadding(WindowInsets.safeDrawing).imePadding().padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.TopCenter) {
            val topGap = if (maxHeight >= 440.dp) 64.dp else 0.dp
            val panelHeight = (maxHeight - topGap).coerceIn(192.dp, 344.dp)
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                GlassSurface(theme, Modifier.padding(top = topGap).widthIn(max = 580.dp).fillMaxWidth()
                    .height(panelHeight).pointerInput(Unit) { detectTapGestures(onTap = {}) }, profile = GlassProfile.Floating) {
                    Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        VerticalModeTrack(theme, selected, onModeSelected, onPreview = { previewMode = it },
                            modifier = Modifier.width(64.dp).fillMaxHeight())
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            Crossfade(previewMode, Modifier.fillMaxSize(), tween(180), label = "mode details") { mode ->
                                ModeDetails(theme, mode, workingFolderPath, onWorkingFolderClick)
                            }
                            GlassIconButton(theme, Icons.Outlined.Close, "Закрыть выбор режима", onDismiss,
                                Modifier.align(Alignment.TopEnd))
                        }
                    }
                }
            }
        }
    }
}

/** Descriptions are the original shared copy; no capabilities are inferred from the reference image. @since 0.4 */
@Composable
private fun ModeDetails(theme: KsenaxThemeVisuals, mode: ChatMode, path: String, onFolderClick: () -> Unit) {
    val tokens = glassTokens(theme)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(1.dp).heightIn(max = 96.dp).fillMaxHeight().padding(vertical = 8.dp)
                .background(Brush.verticalGradient(listOf(tokens.light.copy(alpha = 0.02f),
                    tokens.light.copy(alpha = 0.55f), tokens.light.copy(alpha = 0.02f)))))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(mode.label, color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
                    fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 29.sp,
                    modifier = Modifier.heightIn(min = 48.dp).padding(end = 48.dp, top = 7.dp))
                Text(mode.description, color = tokens.secondary, fontFamily = KsenaxFontFamily.MANROPE,
                    fontSize = 14.sp, lineHeight = 21.sp)
            }
        }
        if (mode == ChatMode.Agentic) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(
                tokens.edge.copy(alpha = 0.05f), tokens.edge.copy(alpha = 0.5f), tokens.edge.copy(alpha = 0.05f)))))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.FolderOpen, null, tint = tokens.secondary, modifier = Modifier.size(20.dp))
                Text("Рабочая папка", color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE, fontSize = 13.sp,
                    modifier = Modifier.weight(1f))
                GlassIconButton(theme, Icons.Outlined.Edit, "Изменить рабочую папку", onFolderClick)
            }
            Text(path, color = tokens.secondary, fontFamily = KsenaxFontFamily.MANROPE, fontSize = 12.sp,
                lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}
