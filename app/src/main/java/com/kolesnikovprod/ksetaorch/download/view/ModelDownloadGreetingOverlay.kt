package com.kolesnikovprod.ksetaorch.download.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadActions
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadHeader
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadInfoChip
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadNetworkOption
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadScrollLayout
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadIcon
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadSymbol
import com.kolesnikovprod.ksetaorch.download.view.graphics.GreetingRobot
import com.kolesnikovprod.ksetaorch.download.view.theme.currentDownloadTokens
import com.kolesnikovprod.ksetaorch.ui.main.download.formatBytes
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxInstallOverlayTarget
import java.util.Locale

@Composable
internal fun ModelDownloadGreetingOverlay(
    target: KsenaxInstallOverlayTarget,
    landscape: Boolean,
    isInterrupted: Boolean,
    metered: Boolean,
    roaming: Boolean,
    onMeteredChange: (Boolean) -> Unit,
    onRoamingChange: (Boolean) -> Unit,
    onInstall: () -> Unit,
    onLater: () -> Unit,
) {
    var submitted by remember(target) { mutableStateOf(false) }
    DownloadScrollLayout(compact = landscape, actions = {
        DownloadActions(
            secondary = stringResource(R.string.download_later),
            primary = stringResource(if (isInterrupted) R.string.download_retry else R.string.download_install),
            onSecondary = onLater, onPrimary = { if (!submitted) { submitted = true; onInstall() } },
            enabled = !submitted, primarySymbol = DownloadSymbol.Download, compact = landscape,
        )
    }) {
        DownloadHeader(compact = landscape)
        Spacer(Modifier.height(if (landscape) 14.dp else 16.dp))
        if (landscape) {
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    GreetingModelIdentity(target, isInterrupted, compact = true)
                }
                Column(Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OfferChips(target)
                    OfferOptions(metered, roaming, onMeteredChange, onRoamingChange, compact = true)
                }
            }
        } else {
            GreetingModelIdentity(target, isInterrupted, compact = false)
            Spacer(Modifier.height(16.dp))
            OfferChips(target)
            Spacer(Modifier.height(18.dp))
            OfferOptions(metered, roaming, onMeteredChange, onRoamingChange)
        }
    }
}

@Composable
private fun GreetingModelIdentity(target: KsenaxInstallOverlayTarget, interrupted: Boolean, compact: Boolean) {
    val tokens = currentDownloadTokens()
    GreetingRobot(tokens, Modifier.size(if (compact) 100.dp else 120.dp))
    Text(target.overlayTitle, color = tokens.text, fontSize = if (compact) 22.sp else 24.sp,
        lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Spacer(Modifier.height(5.dp))
    Text(target.overlayDescription, color = tokens.secondary, fontSize = 14.sp,
        lineHeight = 20.sp, textAlign = TextAlign.Center)
    if (interrupted) {
        Text(stringResource(R.string.download_interrupted), color = tokens.error, fontSize = 13.sp,
            lineHeight = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 9.dp))
    }
}

@Composable
private fun OfferChips(target: KsenaxInstallOverlayTarget) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DownloadInfoChip(formatBytes(target.downloadSizeBytes, Locale.getDefault()), DownloadSymbol.Download)
        DownloadInfoChip(stringResource(R.string.download_local), DownloadSymbol.Local)
    }
}

@Composable
private fun OfferOptions(metered: Boolean, roaming: Boolean, onMetered: (Boolean) -> Unit, onRoaming: (Boolean) -> Unit,
    compact: Boolean = false) {
    val tokens = currentDownloadTokens()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DownloadNetworkOption(stringResource(R.string.download_metered), metered, onMetered, DownloadSymbol.Metered, compact)
        DownloadNetworkOption(stringResource(R.string.download_roaming), roaming, onRoaming, DownloadSymbol.Roaming, compact)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top) {
            DownloadIcon(DownloadSymbol.Info, tokens.secondary, Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.download_confirmation_hint), color = tokens.secondary,
                fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
