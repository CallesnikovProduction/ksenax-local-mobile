package com.kolesnikovprod.ksetaorch.download.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadGlassSurface
import com.kolesnikovprod.ksetaorch.download.view.theme.DownloadTypography
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxInstallOverlayTarget
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxModelDownloadOverlayState

/**
 * Stateless install UI. All commands belong to the existing host callbacks;
 * leaving composition or resizing this window never starts or cancels a transfer.
 * Dismiss rejects confirmation, dismisses an offer, or minimizes a transfer.
 * Verification cannot be dismissed here.
 * The scrim covers the window; safe insets and margins apply only to content.
 *
 * @since 0.4
 */
@Composable
fun KsenaxDownloadOverlay(
    state: KsenaxModelDownloadOverlayState,
    target: KsenaxInstallOverlayTarget?,
    presentation: KsenaxDownloadPresentation?,
    isMinimized: Boolean,
    isInterrupted: Boolean,
    allowOverMeteredNetwork: Boolean,
    allowOverRoaming: Boolean,
    isCancelConfirmationVisible: Boolean,
    onAllowOverMeteredNetworkChange: (Boolean) -> Unit,
    onAllowOverRoamingChange: (Boolean) -> Unit,
    onInstallClick: () -> Unit,
    onBackClick: () -> Unit,
    onCancelClick: () -> Unit,
    onMinimizeClick: () -> Unit,
    onConfirmCancelClick: () -> Unit,
    onKeepDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
    isProgressIndeterminate: Boolean = false,
    progressIdentity: String = target?.name.orEmpty(),
) {
    if (state == KsenaxModelDownloadOverlayState.Hidden || target == null || isMinimized) return
    val dismiss = {
        when {
            isCancelConfirmationVisible -> onKeepDownloadClick()
            state == KsenaxModelDownloadOverlayState.ModelOffer -> onBackClick()
            presentation?.canCancel == true -> onMinimizeClick()
            else -> Unit
        }
    }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
    )) {
        DownloadTypography {
            Box(modifier.fillMaxSize()) {
                Box(Modifier.matchParentSize().background(Color(0xA3090718))
                    .clickable(remember { MutableInteractionSource() }, indication = null, onClick = dismiss)
                    .clearAndSetSemantics {})
                BoxWithConstraints(
                    Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val landscape = usesDownloadLandscape(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
                    DownloadGlassSurface(
                        Modifier.widthIn(max = if (landscape) 760.dp else 420.dp)
                            .fillMaxWidth().heightIn(max = maxHeight),
                        ribbon = state != KsenaxModelDownloadOverlayState.ModelOffer,
                        ribbonHeight = if (landscape) 24.dp else 48.dp,
                    ) {
                        key(target) {
                            if (state == KsenaxModelDownloadOverlayState.ModelOffer) {
                                ModelDownloadGreetingOverlay(
                                    target, landscape, isInterrupted, allowOverMeteredNetwork, allowOverRoaming,
                                    onAllowOverMeteredNetworkChange, onAllowOverRoamingChange, onInstallClick, onBackClick,
                                )
                            } else if (presentation != null) {
                                ModelDownloadOverlay(presentation, landscape, isProgressIndeterminate,
                                    progressIdentity, onMinimizeClick, onCancelClick)
                            }
                        }
                    }
                }
            }
            if (isCancelConfirmationVisible && presentation?.canCancel == true) {
                Dialog(onDismissRequest = onKeepDownloadClick, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.matchParentSize().background(Color(0x55090718))
                            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onKeepDownloadClick)
                            .clearAndSetSemantics {})
                        BoxWithConstraints(
                            Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), contentAlignment = Alignment.Center,
                        ) {
                            DownloadGlassSurface(Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(max = maxHeight)) {
                                DownloadCancellationDialog(onConfirmCancelClick, onKeepDownloadClick)
                            }
                        }
                    }
                }
            }
        }
    }
}
