package com.kolesnikovprod.ksetaorch.download.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadActions
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadScrollLayout
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadIcon
import com.kolesnikovprod.ksetaorch.download.view.graphics.DownloadSymbol
import com.kolesnikovprod.ksetaorch.download.view.theme.currentDownloadTokens

@Composable
internal fun DownloadCancellationDialog(onConfirm: () -> Unit, onKeep: () -> Unit) {
    val tokens = currentDownloadTokens()
    var submitted by remember { mutableStateOf(false) }
    DownloadScrollLayout(actions = {
        DownloadActions(
            secondary = stringResource(R.string.download_keep), primary = stringResource(R.string.download_confirm_cancel),
            onSecondary = onKeep, onPrimary = { if (!submitted) { submitted = true; onConfirm() } },
            enabled = !submitted,
        )
    }) {
        DownloadIcon(DownloadSymbol.Warning, tokens.accentEnd,
            Modifier.background(tokens.raised.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .padding(10.dp).size(28.dp))
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.download_cancel_title), color = tokens.text,
            fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 27.sp,
            textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.download_cancel_description), color = tokens.secondary,
            fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
    }
}
