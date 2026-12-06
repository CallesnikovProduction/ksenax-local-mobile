package com.kolesnikovprod.ksetaorch.download.view

import com.kolesnikovprod.ksetaorch.download.platform.FunctionGemmaDownloadGateway
import com.kolesnikovprod.ksetaorch.download.platform.Gemma4E2BDownloadGateway
import com.kolesnikovprod.ksetaorch.download.platform.VoskRuSmallDownloadGateway
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxInstallOverlayTarget

// Read pinned metadata only: no gateway instances, filesystem access or duplicate size catalogue.
internal val KsenaxInstallOverlayTarget.downloadSizeBytes: Long
    get() = when (this) {
        KsenaxInstallOverlayTarget.Gemma4E2B -> Gemma4E2BDownloadGateway.GEMMA_4_E2B_SIZE_BYTES
        KsenaxInstallOverlayTarget.FunctionGemma270M -> FunctionGemmaDownloadGateway.FUNCTION_GEMMA_SIZE_BYTES
        KsenaxInstallOverlayTarget.VoskSmallRu -> VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES
    }
