package com.kolesnikovprod.ksetaorch.download.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentationStage
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals

@Preview(name = "Compact Download · 0%", widthDp = 360, heightDp = 140)
@Composable
private fun CompactZeroPreview() = CompactDownloadPreview(0f)

@Preview(name = "Compact Download · 42%", widthDp = 393, heightDp = 140)
@Composable
private fun CompactFortyTwoPreview() = CompactDownloadPreview(0.42f)

@Preview(name = "Compact Download · verification", widthDp = 393, heightDp = 160, fontScale = 1.4f)
@Composable
private fun CompactVerificationPreview() = CompactDownloadPreview(1f, verifying = true)

@Preview(name = "Compact Download · unknown", widthDp = 320, heightDp = 160)
@Composable
private fun CompactUnknownPreview() = CompactDownloadPreview(0f, unknown = true)

@Composable
private fun CompactDownloadPreview(progress: Float, verifying: Boolean = false, unknown: Boolean = false) {
    Box(Modifier.fillMaxSize().background(Color(0xFF0C0C15)), contentAlignment = Alignment.Center) {
        KsenaxCompactDownloadBottomBar(
            theme = KsenaxThemeId.SurrealFantasy.visuals,
            presentation = KsenaxDownloadPresentation(
                modelName = "Gemma 4 E2B",
                progress = progress,
                percent = (progress * 100).toInt(),
                stage = if (verifying) KsenaxDownloadPresentationStage.Verification
                    else KsenaxDownloadPresentationStage.Download,
                stageDescription = if (verifying) "проверка локального файла" else "скачивание файлов модели",
                transferredText = "1,1 ГБ / 2,6 ГБ", speedText = null, etaText = null,
                canCancel = !verifying, showSlowConnectionHint = false,
                isProgressIndeterminate = unknown,
            ),
            onClick = {},
        )
    }
}
