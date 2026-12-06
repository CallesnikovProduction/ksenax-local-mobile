package com.kolesnikovprod.ksetaorch.download.domain.installation

import com.kolesnikovprod.ksetaorch.download.domain.data.*

/**
 * **Создаёт согласованные снимки состояния установки модели.**
 *
 * Централизует формирование состояний загрузки, установки и завершения.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal object InstallSnapshots {

    // DOWNLOAD / ЗАГРУЗКА

    /**
     * Создаёт состояние задачи, ожидающей начала загрузки.
     *
     * @since 0.4
     */
    fun queued(
        id: Long
    ) = OKxInstallSnapshot(
        currentDownloadId = id,
        isDownloading     = true,
        downloadState     = OKxDownloadState.PENDING,
    )

    /**
     * Обновляет состояние загрузки по снимку системной задачи.
     *
     * Нормализует прогресс в диапазон от 0 до 1.
     *
     * @since 0.4
     */
    fun transfer(
        id: Long,
        task: OKxDownloadTaskSnapshot,
    ) = queued(id).copy(
        downloadProgress   = task.progress
                                    .takeIf { it.isFinite() }
                                    ?.coerceIn(0f, 1f) ?: 0f,
        downloadState      = task.state,
        downloadWaitReason = task.waitReason,
        transferMetrics    = task.transferMetrics,
    )

    // COMPLETION / ЗАВЕРШЕНИЕ

    /**
     * Создаёт состояние успешно установленной модели.
     *
     * @since 0.4
     */
    fun installed(
        metrics: OKxDownloadTransferMetrics = OKxDownloadTransferMetrics(),
    ) = OKxInstallSnapshot(
        isInstalled         = true,
        downloadProgress    = 1f,
        downloadState       = OKxDownloadState.SUCCESSFUL,
        preparationState    = OKxInstallCheckState.SUCCESS,
        hasCandidate        = OKxInstallCheckState.SUCCESS,
        isValidInstallation = OKxInstallCheckState.SUCCESS,
        transferMetrics     = metrics,
    )

    /**
     * Создаёт состояние неудачной установки с причиной ошибки.
     *
     * @since 0.4
     */
    fun failed(
        reason: OKxInstallFailure
    ) = OKxInstallSnapshot(
        isInterrupted       = true,
        downloadState       = OKxDownloadState.FAILED,
        preparationState    = OKxInstallCheckState.FAILURE,
        hasCandidate        = OKxInstallCheckState.FAILURE,
        isValidInstallation = OKxInstallCheckState.FAILURE,
        failure             = reason,
    )

    /**
     * Создаёт состояние отменённой установки.
     *
     * @since 0.4
     */
    fun cancelled() = OKxInstallSnapshot(
        isCancelled = true,
    )
}
