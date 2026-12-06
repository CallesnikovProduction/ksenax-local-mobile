package com.kolesnikovprod.ksetaorch.download.view.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadIcon
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadSymbol
import com.kolesnikovprod.ksetaorch.download.view.theme.currentDownloadTokens
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily

@Composable
internal fun DownloadHeader(compact: Boolean = false) {
    val tokens = currentDownloadTokens()
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.download_title),
            style = TextStyle(
                brush = Brush.horizontalGradient(listOf(tokens.accentStart, tokens.text, tokens.accentEnd)),
                fontFamily = KsenaxFontFamily.MANROPE, fontWeight = FontWeight.Bold,
                fontSize = if (compact) 22.sp else 26.sp,
                lineHeight = if (compact) 28.sp else 34.sp, letterSpacing = 0.sp,
            ), textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() },
        )
        Row(
            Modifier.padding(top = if (compact) 2.dp else 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(Modifier.size(height = 1.dp, width = 28.dp)
                .background(Brush.horizontalGradient(listOf(tokens.muted.copy(alpha = 0f), tokens.muted))))
            Text(stringResource(R.string.download_sync), color = tokens.secondary,
                fontSize = if (compact) 11.sp else 12.sp, lineHeight = if (compact) 14.sp else 20.sp,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
            Box(Modifier.size(width = 28.dp, height = 1.dp)
                .background(Brush.horizontalGradient(listOf(tokens.muted, tokens.muted.copy(alpha = 0f)))))
        }
    }
}

@Composable
internal fun DownloadButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    symbol: DownloadSymbol? = null,
    compact: Boolean = false,
) {
    val tokens = currentDownloadTokens()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = RoundedCornerShape(50)
    val fill = if (primary) Brush.horizontalGradient(
        listOf(tokens.accentStart.copy(alpha = 0.83f), tokens.accentMiddle.copy(alpha = 0.9f),
            tokens.accentEnd.copy(alpha = 0.85f)),
    ) else SolidColor(tokens.raised.copy(alpha = 0.42f))
    Row(
        modifier = modifier.heightIn(min = if (compact) 48.dp else 50.dp).alpha(if (enabled) 1f else 0.4f)
            .clip(shape).background(fill)
            .border(1.dp, tokens.accentBrush, shape)
            .clickable(enabled = enabled, interactionSource = source, indication = null,
                role = Role.Button, onClick = onClick)
            .background(tokens.text.copy(alpha = if (pressed) 0.12f else 0f))
            .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        symbol?.let {
            DownloadIcon(it, tokens.text, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = tokens.text, fontSize = 15.sp, lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun DownloadActions(
    secondary: String,
    primary: String,
    onSecondary: () -> Unit,
    onPrimary: () -> Unit,
    enabled: Boolean = true,
    primarySymbol: DownloadSymbol? = null,
    compact: Boolean = false,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth.value / fontScale < 290f) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DownloadButton(secondary, onSecondary, Modifier.fillMaxWidth(), enabled = enabled, compact = compact)
                DownloadButton(primary, onPrimary, Modifier.fillMaxWidth(), primary = true,
                    enabled = enabled, symbol = primarySymbol, compact = compact)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DownloadButton(secondary, onSecondary, Modifier.weight(1f), enabled = enabled, compact = compact)
                DownloadButton(primary, onPrimary, Modifier.weight(1.16f), primary = true,
                    enabled = enabled, symbol = primarySymbol, compact = compact)
            }
        }
    }
}

@Composable
internal fun DownloadNetworkOption(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    symbol: DownloadSymbol,
    compact: Boolean = false,
) {
    val tokens = currentDownloadTokens()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(tokens.raised.copy(alpha = 0.45f))
            .border(1.dp, tokens.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = if (compact) 48.dp else 56.dp)
            .padding(horizontal = 12.dp, vertical = if (compact) 0.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.clip(RoundedCornerShape(9.dp)).background(tokens.muted.copy(alpha = 0.12f)).padding(7.dp)) {
            DownloadIcon(symbol, tokens.secondary, Modifier.size(20.dp))
        }
        Text(label, color = tokens.text, modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            fontSize = 13.sp, lineHeight = 18.sp)
        Switch(checked = checked, onCheckedChange = null, colors = SwitchDefaults.colors(
            checkedThumbColor = tokens.text, checkedTrackColor = tokens.accentMiddle,
            checkedBorderColor = tokens.accentEnd, uncheckedThumbColor = tokens.secondary,
            uncheckedTrackColor = tokens.raised, uncheckedBorderColor = tokens.muted.copy(alpha = 0.55f),
        ))
    }
}

@Composable
internal fun DownloadInfoChip(text: String, symbol: DownloadSymbol) {
    val tokens = currentDownloadTokens()
    Row(
        Modifier.clip(CircleShape).background(tokens.raised.copy(alpha = 0.65f))
            .border(1.dp, tokens.muted.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        DownloadIcon(symbol, tokens.secondary, Modifier.size(17.dp))
        Text(text, color = tokens.text, fontSize = 12.sp, lineHeight = 18.sp)
    }
}
