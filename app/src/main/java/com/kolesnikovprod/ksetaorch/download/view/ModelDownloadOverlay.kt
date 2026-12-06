package com.kolesnikovprod.ksetaorch.download.view

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.key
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
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadMetrics
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadProgressBar
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadProgressRing
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadStageIndicator
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadScrollLayout
import com.kolesnikovprod.ksetaorch.download.view.theme.currentDownloadTokens
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation

@Composable
internal fun ModelDownloadOverlay(
    presentation: KsenaxDownloadPresentation,
    landscape: Boolean,
    indeterminate: Boolean,
    progressIdentity: String,
    onMinimize: () -> Unit,
    onRequestCancel: () -> Unit,
) {
    val tokens = currentDownloadTokens()
    val progress = key(progressIdentity) {
        val value by animateFloatAsState(normalizedDownloadProgress(presentation.progress), tween(200), label = "download progress")
        value
    }
    DownloadScrollLayout(decorationSpace = if (landscape) 24.dp else 48.dp, compact = landscape, actions = {
        DownloadActions(
            secondary = stringResource(R.string.download_minimize), primary = stringResource(R.string.download_cancel),
            onSecondary = onMinimize, onPrimary = onRequestCancel, enabled = presentation.canCancel, compact = landscape,
        )
    }) {
        DownloadHeader(compact = landscape)
        Spacer(Modifier.height(if (landscape) 8.dp else 22.dp))
        if (landscape) {
            DownloadLandscapeLayout(presentation, progress, indeterminate)
        } else {
            DownloadPortraitLayout(presentation, progress, indeterminate)
        }
        Spacer(Modifier.height(if (landscape) 10.dp else 20.dp))
        DownloadStageIndicator(presentation.stage, compact = landscape)
        if (presentation.showSlowConnectionHint) {
            Text(stringResource(R.string.download_slow), color = tokens.secondary, fontSize = 12.sp,
                lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun DownloadPortraitLayout(presentation: KsenaxDownloadPresentation, progress: Float, indeterminate: Boolean) {
    DownloadProgressRing(progress, indeterminate, Modifier.size(154.dp))
    Spacer(Modifier.height(14.dp))
    DownloadModelIdentity(presentation, centered = true)
    Spacer(Modifier.height(22.dp))
    DownloadProgressBar(progress, indeterminate, Modifier.fillMaxWidth())
    Spacer(Modifier.height(18.dp))
    DownloadMetrics(presentation)
}

@Composable
private fun DownloadLandscapeLayout(presentation: KsenaxDownloadPresentation, progress: Float, indeterminate: Boolean) {
    val tokens = currentDownloadTokens()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.weight(0.32f), contentAlignment = Alignment.Center) {
            DownloadProgressRing(progress, indeterminate, Modifier.size(104.dp))
        }
        Spacer(Modifier.width(1.dp).height(96.dp).background(tokens.muted.copy(alpha = 0.3f)))
        Column(Modifier.weight(0.68f)) {
            DownloadModelIdentity(presentation, centered = false, compact = true)
            Spacer(Modifier.height(8.dp))
            DownloadProgressBar(progress, indeterminate, Modifier.fillMaxWidth(), compact = true)
            Spacer(Modifier.height(8.dp))
            DownloadMetrics(presentation)
        }
    }
}

@Composable
private fun DownloadModelIdentity(presentation: KsenaxDownloadPresentation, centered: Boolean, compact: Boolean = false) {
    val tokens = currentDownloadTokens()
    Text(presentation.modelName, color = tokens.text, fontWeight = FontWeight.Bold,
        fontSize = if (compact) 20.sp else 24.sp, lineHeight = if (compact) 25.sp else 31.sp,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start, modifier = Modifier.fillMaxWidth())
    Text(presentation.stageDescription, color = tokens.secondary, fontSize = if (compact) 12.sp else 14.sp,
        lineHeight = if (compact) 16.sp else 20.sp, textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 4.dp))
}
