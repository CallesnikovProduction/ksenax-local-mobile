package com.kolesnikovprod.ksetaorch.download.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentationStage
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxInstallOverlayTarget
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxModelDownloadOverlayState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Stateless UI contract tests; never starts a real transfer or model runtime. @since 0.4 */
class DownloadOverlayContractTest {
    @get:Rule val compose = createComposeRule()

    @Test fun dismissingConfirmationDoesNotCancelTransfer() {
        var confirmation by mutableStateOf(false)
        var cancelled = 0
        var minimized = 0
        compose.setContent {
            Overlay(confirmation = confirmation, onRequestCancel = { confirmation = true },
                onKeep = { confirmation = false }, onConfirm = { cancelled++ }, onMinimize = { minimized++ })
        }
        compose.onNodeWithText("Отменить").performClick()
        compose.onNodeWithText("Нет").performClick()
        compose.runOnIdle { assertEquals(0, cancelled); assertEquals(0, minimized) }
        compose.onNodeWithText("Отменить").performClick()
        compose.onNodeWithText("Да, отменить").performClick()
        compose.runOnIdle { assertEquals(1, cancelled) }
    }

    @Test fun minimizingOnlyCallsExistingMinimizeCallback() {
        var minimized = 0
        var cancelled = 0
        compose.setContent { Overlay(onMinimize = { minimized++ }, onConfirm = { cancelled++ }) }
        compose.onNodeWithText("Свернуть").performClick()
        compose.runOnIdle { assertEquals(1, minimized); assertEquals(0, cancelled) }
    }

    @Test fun verificationDisablesDownloadActions() {
        compose.setContent { Overlay(verifying = true) }
        compose.onNodeWithText("Свернуть").assertIsNotEnabled()
        compose.onNodeWithText("Отменить").assertIsNotEnabled()
    }

    @Test fun confirmationCannotCancelAfterTransitionToVerification() {
        var confirmation by mutableStateOf(false)
        var verifying by mutableStateOf(false)
        var cancelled = 0
        compose.setContent {
            Overlay(confirmation = confirmation, verifying = verifying,
                onRequestCancel = { confirmation = true }, onConfirm = { cancelled++ })
        }
        compose.onNodeWithText("Отменить").performClick()
        compose.onNodeWithText("Да, отменить").assertExists()
        compose.runOnIdle { verifying = true }
        compose.onNodeWithText("Да, отменить").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, cancelled) }
    }

    @Test fun unknownSizeExposesExactlyOneIndeterminateProgress() {
        compose.setContent { Overlay(indeterminate = true) }
        compose.onNode(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate,
        )).assertExists()
    }

    @Test fun networkPolicyIsControlledByCaller() {
        var metered by mutableStateOf(false)
        compose.setContent {
            KsenaxDownloadOverlay(
                state = KsenaxModelDownloadOverlayState.ModelOffer,
                target = KsenaxInstallOverlayTarget.Gemma4E2B, presentation = null,
                isMinimized = false, isInterrupted = false,
                allowOverMeteredNetwork = metered, allowOverRoaming = false,
                isCancelConfirmationVisible = false,
                onAllowOverMeteredNetworkChange = { metered = it }, onAllowOverRoamingChange = {},
                onInstallClick = {}, onBackClick = {}, onCancelClick = {}, onMinimizeClick = {},
                onConfirmCancelClick = {}, onKeepDownloadClick = {},
            )
        }
        compose.onNodeWithText("Разрешить лимитную сеть").performClick().assertIsOn()
        compose.runOnIdle { assertEquals(true, metered) }
    }

    @Composable
    private fun Overlay(
        confirmation: Boolean = false,
        verifying: Boolean = false,
        indeterminate: Boolean = false,
        onRequestCancel: () -> Unit = {},
        onKeep: () -> Unit = {},
        onConfirm: () -> Unit = {},
        onMinimize: () -> Unit = {},
    ) {
        KsenaxDownloadOverlay(
            state = KsenaxModelDownloadOverlayState.Progress,
            target = KsenaxInstallOverlayTarget.Gemma4E2B,
            presentation = KsenaxDownloadPresentation(
                "Gemma 4 E2B", 0.42f, 42,
                if (verifying) KsenaxDownloadPresentationStage.Verification else KsenaxDownloadPresentationStage.Download,
                "скачивание файлов модели", "1,1 ГБ / 2,6 ГБ", "24 МБ/с", "ETA 1:02", !verifying, false,
            ),
            isMinimized = false, isInterrupted = false,
            allowOverMeteredNetwork = false, allowOverRoaming = false,
            isCancelConfirmationVisible = confirmation,
            onAllowOverMeteredNetworkChange = {}, onAllowOverRoamingChange = {},
            onInstallClick = {}, onBackClick = {}, onCancelClick = onRequestCancel,
            onMinimizeClick = onMinimize, onConfirmCancelClick = onConfirm,
            onKeepDownloadClick = onKeep, isProgressIndeterminate = indeterminate,
        )
    }
}
