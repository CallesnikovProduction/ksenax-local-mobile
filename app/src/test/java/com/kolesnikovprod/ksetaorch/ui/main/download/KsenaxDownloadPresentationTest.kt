package com.kolesnikovprod.ksetaorch.ui.main.download

import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTransferMetrics
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadState
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadWaitReason
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallSnapshot
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxInstallOverlayTarget
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxMainUiState
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxModelDownloadOverlayState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KsenaxDownloadPresentationTest {

    @Test
    fun unknownTotalAndGenuineZeroHaveDifferentProgressSemantics() {
        val unknown = requireNotNull(KsenaxMainUiState(
            activeInstallOverlayTarget = KsenaxInstallOverlayTarget.Gemma4E2B,
            modelDownloadOverlayState = KsenaxModelDownloadOverlayState.Progress,
            gemmaInstallSnapshot = OKxInstallSnapshot(
                isDownloading = true,
                downloadProgress = 0f,
                transferMetrics = OKxDownloadTransferMetrics(totalBytes = null),
            ),
        ).activeDownloadPresentation())
        val zero = requireNotNull(KsenaxMainUiState(
            activeInstallOverlayTarget = KsenaxInstallOverlayTarget.Gemma4E2B,
            modelDownloadOverlayState = KsenaxModelDownloadOverlayState.Progress,
            gemmaInstallSnapshot = OKxInstallSnapshot(
                isDownloading = true,
                downloadProgress = 0f,
                transferMetrics = OKxDownloadTransferMetrics(totalBytes = 1_000L),
            ),
        ).activeDownloadPresentation())

        assertTrue(unknown.isProgressIndeterminate)
        assertFalse(zero.isProgressIndeterminate)
        assertEquals(0f, unknown.progress, 0f)
        assertEquals(0f, zero.progress, 0f)
    }

    @Test
    fun verificationWithUnknownOldMetricsKeepsItsRealStage() {
        val presentation = requireNotNull(KsenaxMainUiState(
            activeInstallOverlayTarget = KsenaxInstallOverlayTarget.Gemma4E2B,
            modelDownloadOverlayState = KsenaxModelDownloadOverlayState.Progress,
            gemmaInstallSnapshot = OKxInstallSnapshot(
                isValidating = true,
                transferMetrics = OKxDownloadTransferMetrics(totalBytes = null),
            ),
        ).activeDownloadPresentation())

        assertFalse(presentation.isProgressIndeterminate)
        assertEquals(KsenaxDownloadPresentationStage.Verification, presentation.stage)
        assertEquals("проверка локального файла", presentation.stageDescription)
        assertFalse(presentation.canCancel)
    }

    @Test
    fun rawBytesAreFormattedWithRequestedLocale() {
        val text = formatTransferredBytes(
            metrics = OKxDownloadTransferMetrics(
                downloadedBytes = 6_100_000_000L,
                totalBytes = 10_000_000_000L,
            ),
            locale = Locale.forLanguageTag("ru-RU"),
        )

        assertEquals("6,1 ГБ / 10 ГБ", text)
    }

    @Test
    fun etaUsesMinuteAndSecondClock() {
        assertEquals(
            "ETA 4:20",
            formatDownloadEta(
                OKxDownloadTransferMetrics(
                    estimatedRemainingTimeSeconds = 260L,
                ),
            ),
        )
    }

    @Test
    fun verificationKeepsHundredPercentAndHidesTransferRate() {
        val presentation = KsenaxMainUiState(
            activeInstallOverlayTarget =
                KsenaxInstallOverlayTarget.Gemma4E2B,
            modelDownloadOverlayState =
                KsenaxModelDownloadOverlayState.Progress,
            gemmaInstallSnapshot = OKxInstallSnapshot(
                isDownloading = false,
                isValidating = true,
                downloadProgress = 1f,
                transferMetrics = OKxDownloadTransferMetrics(
                    downloadedBytes = 10_000_000_000L,
                    totalBytes = 10_000_000_000L,
                    averageSpeedBytesPerSecond = 12_400_000L,
                    estimatedRemainingTimeSeconds = 0L,
                ),
            ),
        ).activeDownloadPresentation()

        requireNotNull(presentation)
        assertEquals(
            KsenaxDownloadPresentationStage.Verification,
            presentation.stage,
        )
        assertEquals(100, presentation.percent)
        assertNull(presentation.speedText)
        assertNull(presentation.etaText)
        assertFalse(presentation.canCancel)
    }

    @Test
    fun pausedDownloadExplainsThatUnmeteredNetworkIsRequired() {
        val presentation = KsenaxMainUiState(
            activeInstallOverlayTarget =
                KsenaxInstallOverlayTarget.Gemma4E2B,
            modelDownloadOverlayState =
                KsenaxModelDownloadOverlayState.Progress,
            gemmaInstallSnapshot = OKxInstallSnapshot(
                currentDownloadId = 42L,
                isDownloading = true,
                downloadState = OKxDownloadState.PAUSED,
                downloadWaitReason =
                    OKxDownloadWaitReason.WAITING_FOR_UNMETERED_NETWORK,
                transferMetrics = OKxDownloadTransferMetrics(
                    downloadedBytes = 100L,
                    totalBytes = 200L,
                    averageSpeedBytesPerSecond = 12_400_000L,
                    estimatedRemainingTimeSeconds = 260L,
                ),
            ),
        ).activeDownloadPresentation()

        requireNotNull(presentation)
        assertEquals(
            "ожидание Wi-Fi или нелимитной сети",
            presentation.stageDescription,
        )
        assertNull(presentation.speedText)
        assertNull(presentation.etaText)
    }

    @Test
    fun runningDownloadUsesTransferDescription() {
        assertEquals(
            "скачивание файлов модели",
            downloadStageDescription(
                state = OKxDownloadState.RUNNING,
                waitReason = null,
            ),
        )
    }

    @Test
    fun completedDownloadDisablesActionsAndKeepsHundredPercent() {
        val presentation = KsenaxMainUiState(
            activeInstallOverlayTarget =
                KsenaxInstallOverlayTarget.Gemma4E2B,
            modelDownloadOverlayState =
                KsenaxModelDownloadOverlayState.Completed,
            gemmaInstallSnapshot = OKxInstallSnapshot(
                isInstalled = true,
                downloadProgress = 1f,
            ),
        ).activeDownloadPresentation()

        requireNotNull(presentation)
        assertEquals(KsenaxDownloadPresentationStage.Completed, presentation.stage)
        assertEquals(100, presentation.percent)
        assertFalse(presentation.canCancel)
    }

    @Test
    fun stalledHintIsShownOnlyDuringTransfer() {
        val presentation = KsenaxMainUiState(
            activeInstallOverlayTarget =
                KsenaxInstallOverlayTarget.Gemma4E2B,
            modelDownloadOverlayState =
                KsenaxModelDownloadOverlayState.Progress,
            isActiveDownloadStalled = true,
            gemmaInstallSnapshot = OKxInstallSnapshot(
                currentDownloadId = 42L,
                isDownloading = true,
                downloadState = OKxDownloadState.RUNNING,
            ),
        ).activeDownloadPresentation()

        requireNotNull(presentation)
        assertTrue(presentation.showSlowConnectionHint)
    }
}
