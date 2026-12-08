package com.kolesnikovprod.ksetaorch.ui.main.sidepanel

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import com.kolesnikovprod.ksetaorch.ui.main.model.KsenaxChat
import com.kolesnikovprod.ksetaorch.ui.main.topbar.GlassMenuButton
import com.kolesnikovprod.ksetaorch.ui.shared.glass.*
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

/** Full-window history with caller-owned selection and a separately scrollable list. @since 0.4 */
@Composable
internal fun SurrealChatPanel(
    theme: KsenaxThemeVisuals, chats: List<KsenaxChat>, activeChatId: Long?, activeChatMode: ChatMode?,
    onDismiss: () -> Unit, onChatSelected: (KsenaxChat) -> Unit,
    onRenameChat: (KsenaxChat) -> Unit, onDeleteChat: (KsenaxChat) -> Unit,
    onNewChatClick: () -> Unit, onSettingsClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val tokens = glassTokens(theme)
    Column(modifier.fillMaxSize().background(tokens.background).pointerInput(Unit) { detectTapGestures(onTap = {}) }
        .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 20.dp)) {
            GlassIconButton(theme, Icons.AutoMirrored.Outlined.ArrowBack,
                stringResource(R.string.main_close_history), onDismiss)
        }
        LazyColumn(Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (chats.isEmpty()) item {
                Text(stringResource(R.string.history_empty), color = tokens.secondary,
                    fontFamily = KsenaxFontFamily.MANROPE, modifier = Modifier.padding(vertical = 32.dp))
            }
            items(chats, key = { "${it.mode.name}:${it.id}" }) { chat ->
                SurrealChatRow(theme, chat, chat.id == activeChatId && chat.mode == activeChatMode,
                    { onChatSelected(chat) }, { onRenameChat(chat) }, { onDeleteChat(chat) })
            }
        }
        Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            GlassIconButton(theme, Icons.Outlined.Settings, stringResource(R.string.history_settings), onSettingsClick)
            GlassSurface(theme, Modifier.weight(1f).heightIn(min = 48.dp), onNewChatClick, control = true) {
                Row(Modifier.align(Alignment.Center).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Add, null, tint = tokens.text, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.history_new_chat), color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE)
                }
            }
        }
    }
}

/** A stable-height row; menu input is consumed independently of chat selection. @since 0.4 */
@Composable
private fun SurrealChatRow(theme: KsenaxThemeVisuals, chat: KsenaxChat, active: Boolean,
    onClick: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    val tokens = glassTokens(theme)
    var expanded by remember { mutableStateOf(false) }
    val selectedLight by animateColorAsState(if (active) tokens.surface else Color.Transparent, label = "chat selection")
    val body = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(selectedLight)
        .then(if (active) Modifier.glassLighting(tokens, 24.dp, profile = GlassProfile.Selected) else Modifier.drawWithCache {
            val separator = Brush.horizontalGradient(listOf(Color.Transparent, tokens.edge.copy(alpha = 0.28f), Color.Transparent))
            onDrawBehind { drawLine(separator, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 0.5.dp.toPx()) }
        }).clickable(onClick = onClick).semantics(mergeDescendants = true) { selected = active; stateDescription = chat.mode.label }
    Row(body.heightIn(min = 64.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ChatTypeSymbol(chat.mode, tokens.light, Modifier.size(24.dp))
        Text(chat.title, color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium, fontSize = 15.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp))
        Box {
            IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.MoreVert, stringResource(R.string.history_actions, chat.title), tint = tokens.secondary)
            }
            DropdownMenu(expanded, { expanded = false }, shape = RoundedCornerShape(18.dp),
                containerColor = tokens.surface, tonalElevation = 0.dp,
                modifier = Modifier.glassRim(tokens, 18.dp)) {
                DropdownMenuItem(text = { Text(stringResource(R.string.history_rename), fontFamily = KsenaxFontFamily.MANROPE) },
                    colors = MenuDefaults.itemColors(textColor = tokens.text, leadingIconColor = tokens.text),
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = tokens.text) },
                    onClick = { expanded = false; onRename() })
                DropdownMenuItem(text = { Text(stringResource(R.string.history_delete), fontFamily = KsenaxFontFamily.MANROPE) },
                    colors = MenuDefaults.itemColors(textColor = tokens.destructive, leadingIconColor = tokens.destructive),
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = tokens.destructive) },
                    onClick = { expanded = false; onDelete() })
            }
        }
    }
}

/** Large lists and long labels are fixtures only; production consumes the original history. @since 0.4 */
@Preview(name = "Left Side Panel - Portrait", widthDp = 393, heightDp = 852)
@Preview(name = "Left Side Panel - Landscape", widthDp = 852, heightDp = 393)
@Preview(name = "Left Side Panel - Large Font", widthDp = 320, heightDp = 568, fontScale = 1.8f)
@Composable
private fun SurrealChatPanelPreview() {
    val chats = List(30) { KsenaxChat(it.toLong(), if (it % 2 == 0) ChatMode.Basic else ChatMode.Agentic,
        "Чат $it — длинное название рабочего проекта", emptyList()) }
    SurrealChatPanel(KsenaxThemeId.SurrealFantasy.visuals, chats, 1L, ChatMode.Agentic, {}, {}, {}, {}, {}, {})
}

/** Temporaric keeps a circle fallback; stored Basic and Agentic retain their type symbols. @since 0.4 */
@Composable
internal fun ChatTypeSymbol(mode: ChatMode, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(1.3.dp.toPx(), join = StrokeJoin.Round)
        when (mode) {
            ChatMode.Basic -> {
                drawRoundRect(color.copy(alpha = 0.06f), Offset(size.width / 6f, size.height / 6f), size * (2f / 3f), CornerRadius(size.width / 6f))
                drawRoundRect(color, Offset(size.width / 6f, size.height / 6f), size * (2f / 3f), CornerRadius(size.width / 6f), style = stroke)
            }
            ChatMode.Agentic -> {
                val path = Path().apply { moveTo(size.width / 2f, size.height / 8f); lineTo(size.width * 7f / 8f, size.height / 2f)
                    lineTo(size.width / 2f, size.height * 7f / 8f); lineTo(size.width / 8f, size.height / 2f); close() }
                drawPath(path, color.copy(alpha = 0.06f)); drawPath(path, color, style = stroke)
            }
            ChatMode.Temporaric -> drawCircle(color, size.minDimension / 3f, style = stroke)
        }
    }
}

/** Preserves the existing 80-character rename contract and owner callback. @since 0.4 */
@Composable
internal fun SurrealRenameChatDialog(theme: KsenaxThemeVisuals, chat: KsenaxChat,
    onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var title by remember(chat.id, chat.mode, chat.title) { mutableStateOf(chat.title) }
    val tokens = glassTokens(theme)
    AlertDialog(onDismissRequest = onDismiss, containerColor = tokens.background,
        titleContentColor = tokens.text, textContentColor = tokens.text,
        title = { Text(stringResource(R.string.history_rename), fontFamily = KsenaxFontFamily.MANROPE) },
        text = { OutlinedTextField(title, { title = it.take(80) }, singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = tokens.text, unfocusedTextColor = tokens.text,
                focusedLabelColor = tokens.secondary, unfocusedLabelColor = tokens.secondary,
                focusedBorderColor = tokens.light, unfocusedBorderColor = tokens.edge, cursorColor = tokens.text),
            label = { Text(stringResource(R.string.history_title)) }) },
        confirmButton = { TextButton({ onRename(title) }, enabled = title.isNotBlank(),
            colors = ButtonDefaults.textButtonColors(contentColor = tokens.text)) { Text(stringResource(R.string.history_save)) } },
        dismissButton = { TextButton(onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = tokens.text)) {
            Text(stringResource(android.R.string.cancel)) } })
}
