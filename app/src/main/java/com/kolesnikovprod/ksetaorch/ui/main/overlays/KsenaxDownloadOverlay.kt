package com.kolesnikovprod.ksetaorch.ui.main.overlays

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.kolesnikovprod.ksetaorch.download.view.KsenaxDownloadOverlay
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentationStage
import com.kolesnikovprod.ksetaorch.ui.main.download.activeDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.main.download.toVerificationUiState
import com.kolesnikovprod.ksetaorch.ui.main.overlays.modelvalidation.KsenaxModelVerificationOverlayHost
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.LocalKsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxMainViewModel
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxModelDownloadOverlayState

/**
 * Compatibility host for existing screens. Drawing is owned by download.view;
 * the separate post-install runtime validation overlay is deliberately unchanged.
 *
 * @since 0.3
 * @since 0.4 Delegates presentation without changing install commands or observers.
 */
@Composable
fun KsenaxDownloadOverlayHost(
    viewModel: KsenaxMainViewModel,
    theme: KsenaxThemeVisuals,
    modifier: Modifier = Modifier,
) {
    val uiState = viewModel.uiState
    val presentation = uiState.activeDownloadPresentation()
    val snapshot = uiState.activeInstallSnapshot
    CompositionLocalProvider(LocalKsenaxThemeVisuals provides theme) {
        KsenaxDownloadOverlay(
            state = uiState.modelDownloadOverlayState,
            target = uiState.activeInstallOverlayTarget,
            presentation = presentation,
            isMinimized = uiState.isModelDownloadOverlayMinimized,
            isInterrupted = snapshot?.isInterrupted == true,
            allowOverMeteredNetwork = uiState.allowDownloadOverMeteredNetwork,
            allowOverRoaming = uiState.allowDownloadOverRoaming,
            isCancelConfirmationVisible = uiState.isCancelDownloadConfirmationVisible,
            onAllowOverMeteredNetworkChange = viewModel::onAllowDownloadOverMeteredNetworkChange,
            onAllowOverRoamingChange = viewModel::onAllowDownloadOverRoamingChange,
            onInstallClick = viewModel::onInstallModelClick,
            onBackClick = viewModel::onDismissModelOfferClick,
            onCancelClick = viewModel::onCancelDownloadClick,
            onMinimizeClick = viewModel::onMinimizeDownloadOverlayClick,
            onConfirmCancelClick = {
                // Reject a stale affirmative tap after verification or task replacement.
                val current = viewModel.uiState
                if (current.activeInstallOverlayTarget == uiState.activeInstallOverlayTarget &&
                    current.activeInstallSnapshot?.currentDownloadId == snapshot?.currentDownloadId &&
                    current.activeInstallSnapshot?.isDownloading == true &&
                    current.modelDownloadOverlayState == KsenaxModelDownloadOverlayState.Progress
                ) {
                    viewModel.onConfirmCancelDownloadClick()
                } else {
                    viewModel.onKeepDownloadClick()
                }
            },
            onKeepDownloadClick = viewModel::onKeepDownloadClick,
            modifier = modifier,
            isProgressIndeterminate = presentation?.stage == KsenaxDownloadPresentationStage.Download &&
                snapshot?.transferMetrics?.totalBytes == null,
            progressIdentity = "${uiState.activeInstallOverlayTarget?.name}:${snapshot?.currentDownloadId}",
        )
        uiState.postInstallVerificationTarget?.let { verificationTarget ->
            KsenaxModelVerificationOverlayHost(
                theme = theme,
                state = uiState.postInstallVerificationState.toVerificationUiState(),
                modelName = verificationTarget.overlayTitle,
                onCancel = viewModel::onCancelPostInstallVerification,
                modifier = modifier,
            )
        }
    }
}
