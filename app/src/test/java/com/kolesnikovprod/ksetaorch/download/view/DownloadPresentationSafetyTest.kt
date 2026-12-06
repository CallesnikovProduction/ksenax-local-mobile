package com.kolesnikovprod.ksetaorch.download.view

import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallSnapshot
import com.kolesnikovprod.ksetaorch.ui.main.download.activeDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxInstallOverlayTarget
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxMainUiState
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxModelDownloadOverlayState
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadPresentationSafetyTest {
    @Test fun invalidSnapshotProgressDoesNotCrashPresentationFactory() {
        for (invalid in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            val presentation = requireNotNull(KsenaxMainUiState(
                activeInstallOverlayTarget = KsenaxInstallOverlayTarget.Gemma4E2B,
                modelDownloadOverlayState = KsenaxModelDownloadOverlayState.Progress,
                gemmaInstallSnapshot = OKxInstallSnapshot(isDownloading = true, downloadProgress = invalid),
            ).activeDownloadPresentation())
            assertEquals(0, presentation.percent)
            assertEquals(0f, presentation.progress, 0f)
        }
    }
}
