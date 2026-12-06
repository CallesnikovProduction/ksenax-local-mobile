package com.kolesnikovprod.ksetaorch.download.domain.data

/**
 * Идентификатор, обозначающий отсутствие активной задачи загрузки.
 *
 * Используется как sentinel в снимках состояния, use case
 * и координаторе установки.
 *
 * @since 0.1
 * @author Stephan Kolesnikov
 */
const val NO_DOWNLOAD_ID = -1L

/**
 * **Представляет текущее состояние установки локальной модели.**
 *
 * Содержит данные о загрузке, подготовке, проверке и результате установки.
 * Используется координатором, use case и UI без зависимости
 * от Android DownloadManager.
 *
 * @property currentDownloadId ID активной загрузки или [NO_DOWNLOAD_ID].
 * @property isInstalled подтверждена ли успешная установка модели.
 * @property isDownloading наблюдается ли активная загрузка.
 * @property isInterrupted прервана ли установка из-за ошибки.
 * @property isCancelled отменена ли загрузка пользователем.
 * @property preparationState состояние подготовки артефакта к использованию.
 * @property isValidating выполняется ли проверка локального артефакта.
 * @property downloadProgress прогресс загрузки в диапазоне `[0f; 1f]`.
 * @property downloadState последнее известное состояние задачи загрузки.
 * @property downloadWaitReason причина временного ожидания передачи данных.
 * @property transferMetrics метрики передачи, включая скорость и ETA.
 * @property hasCandidate результат проверки наличия кандидата установки.
 * @property isValidInstallation результат проверки установленного артефакта.
 * @property failure причина последнего отказа, если она известна.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
data class OKxInstallSnapshot(
    val currentDownloadId: Long = NO_DOWNLOAD_ID,
    val isInstalled: Boolean = false,
    val isDownloading: Boolean = false,
    val isInterrupted: Boolean = false,
    val isCancelled: Boolean = false,
    val preparationState: OKxInstallCheckState = OKxInstallCheckState.NON_CONFIRMED,
    val isValidating: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadState: OKxDownloadState = OKxDownloadState.UNKNOWN,
    val downloadWaitReason: OKxDownloadWaitReason? = null,
    val transferMetrics: OKxDownloadTransferMetrics = OKxDownloadTransferMetrics(),
    val hasCandidate: OKxInstallCheckState = OKxInstallCheckState.NON_CONFIRMED,
    val isValidInstallation: OKxInstallCheckState = OKxInstallCheckState.NON_CONFIRMED,

    /**
     * Сохранённая причина последнего отказа установки.
     *
     * UI самостоятельно преобразует её в сообщение пользователю.
     *
     * @since 0.4
     */
    val failure: OKxInstallFailure? = null,
)

/**
 * **Определяет состояние отдельного шага проверки модельного артефакта.**
 *
 * Позволяет различать успешную проверку, выполнение,
 * неподтверждённый результат и ошибку.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
enum class OKxInstallCheckState {

    /** Проверка успешно завершена. */
    SUCCESS,

    /** Проверка ещё не выполнялась или её результат не подтверждён. */
    NON_CONFIRMED,

    /** Проверка выполняется. */
    LOADING,

    /** Проверка завершилась неудачно. */
    FAILURE,
}
