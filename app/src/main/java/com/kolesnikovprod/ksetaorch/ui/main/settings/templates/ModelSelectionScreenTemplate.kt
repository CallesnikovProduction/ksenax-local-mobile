package com.kolesnikovprod.ksetaorch.ui.main.settings.templates

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.theme.modelSelectionTokens
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.graphics.ModelSelectionBackground

/**
 * Shared presentation only. The caller retains selection, downloads and navigation.
 *
 * @since 0.4
 */
@Composable
fun <T : Any> ModelSelectionScreenTemplate(
    title: String,
    items: List<ModelSelectionItem<T>>,
    theme: KsenaxThemeVisuals,
    onBack: () -> Unit,
    onSelect: (T) -> Unit,
    onDownload: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = modelSelectionTokens(theme)
    CompositionLocalProvider(LocalTextStyle provides TextStyle(
        fontFamily = KsenaxFontFamily.MANROPE, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp,
    )) {
        BoxWithConstraints(modifier.fillMaxSize().background(tokens.background).safeDrawingPadding()) {
            val wide = modelSelectionIsWide(maxWidth.value, maxHeight.value)
            val ribbonHeight = if (wide) 72.dp else 140.dp
            ModelSelectionBackground(tokens, wide, Modifier.matchParentSize())
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (wide) 8.dp else 16.dp)) {
                    GlassSelectionIconButton(Icons.AutoMirrored.Outlined.ArrowBack,
                        stringResource(R.string.model_selection_back), tokens, onBack,
                        modifier = Modifier.align(Alignment.CenterStart), round = true)
                    Text(title, color = tokens.text, fontWeight = FontWeight.SemiBold,
                        fontSize = if (wide) 22.sp else 20.sp, lineHeight = 28.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 56.dp).align(Alignment.Center))
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = ribbonHeight)
                        .selectableGroup(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = if (wide) 8.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    items(items, key = { it.id.toString() }) { item ->
                        GlassModelCard(item, tokens, wide, { onSelect(item.id) }, { onDownload(item.id) },
                            Modifier.widthIn(max = 780.dp).fillMaxWidth(if (wide) 0.76f else 1f))
                    }
                }
            }
        }
    }
}
