package com.kolesnikovprod.ksetaorch.download.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadGlassSurface
import com.kolesnikovprod.ksetaorch.download.view.theme.DownloadTypography
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentationStage
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.LocalKsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxInstallOverlayTarget

@Preview(name = "Greeting · portrait", widthDp = 393, heightDp = 852)
@Composable
private fun GreetingPortraitPreview() = DownloadPreviewFrame(offer = true)

@Preview(name = "Greeting · landscape", widthDp = 800, heightDp = 360)
@Composable
private fun GreetingLandscapePreview() = DownloadPreviewFrame(offer = true)

@Preview(name = "Download · portrait", widthDp = 393, heightDp = 852)
@Composable
private fun DownloadPortraitPreview() = DownloadPreviewFrame()

@Preview(name = "Download · landscape", widthDp = 852, heightDp = 393)
@Composable
private fun DownloadLandscapePreview() = DownloadPreviewFrame()

@Preview(name = "Cancel · portrait", widthDp = 360, heightDp = 800)
@Composable
private fun CancellationPortraitPreview() = DownloadPreviewFrame(cancel = true)

@Preview(name = "Cancel · landscape", widthDp = 800, heightDp = 360)
@Composable
private fun CancellationLandscapePreview() = DownloadPreviewFrame(cancel = true)

@Preview(name = "Small phone · 0%", widthDp = 320, heightDp = 568)
@Composable
private fun SmallDownloadPreview() = DownloadPreviewFrame(progress = 0f)

@Preview(name = "Verification · large font", widthDp = 393, heightDp = 852, fontScale = 1.5f)
@Composable
private fun VerificationPreview() = DownloadPreviewFrame(progress = 1f, verifying = true)

@Preview(name = "Unknown progress", widthDp = 360, heightDp = 800)
@Composable
private fun UnknownProgressPreview() = DownloadPreviewFrame(indeterminate = true)

@Preview(name = "Long name · Moon Valley", widthDp = 360, heightDp = 800, fontScale = 1.3f)
@Composable
private fun AlternateThemePreview() = DownloadPreviewFrame(theme = KsenaxThemeId.MoonValley,
    modelName = "FunctionGemma 270M · Mobile Actions · локальная модель")

@Composable
private fun DownloadPreviewFrame(
    offer: Boolean = false,
    cancel: Boolean = false,
    progress: Float = 0.42f,
    verifying: Boolean = false,
    indeterminate: Boolean = false,
    theme: KsenaxThemeId = KsenaxThemeId.CozyCode,
    modelName: String = "Gemma 4 E2B",
) {
    CompositionLocalProvider(LocalKsenaxThemeVisuals provides theme.visuals) {
        DownloadTypography {
            BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0E0B20)).padding(16.dp),
                contentAlignment = Alignment.Center) {
                val landscape = usesDownloadLandscape(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
                DownloadGlassSurface(Modifier.widthIn(max = if (cancel) 480.dp else if (landscape) 760.dp else 420.dp)
                    .fillMaxWidth().heightIn(max = maxHeight), ribbon = !offer && !cancel,
                    ribbonHeight = if (landscape) 24.dp else 48.dp) {
                    when {
                        cancel -> DownloadCancellationDialog({}, {})
                        offer -> ModelDownloadGreetingOverlay(KsenaxInstallOverlayTarget.Gemma4E2B, landscape,
                            false, false, false, {}, {}, {}, {})
                        else -> ModelDownloadOverlay(
                            KsenaxDownloadPresentation(
                                modelName, progress, (progress * 100).toInt(),
                                if (verifying) KsenaxDownloadPresentationStage.Verification else KsenaxDownloadPresentationStage.Download,
                                if (verifying) "проверка локального файла" else "скачивание файлов модели",
                                "1,1 ГБ / 2,6 ГБ", "24,3 МБ/с", "ETA 1:02", !verifying, false,
                            ), landscape, indeterminate, "preview", {}, {},
                        )
                    }
                }
            }
        }
    }
}
