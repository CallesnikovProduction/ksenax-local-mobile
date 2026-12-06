package com.kolesnikovprod.ksetaorch.download.domain.data

/**
 * **Представляет состояние задачи загрузки в конкретный момент времени.**
 *
 * Содержит прогресс, статус, причину ожидания и метрики передачи.
 *
 * @property progress прогресс загрузки в диапазоне `[0; 1]`.
 * @property state текущее состояние загрузки.
 * @property reasonCode необязательный код причины от платформенного загрузчика.
 * @property waitReason причина временного ожидания.
 * @property transferMetrics метрики передачи данных.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
data class OKxDownloadTaskSnapshot(
    val progress: Float,
    val state: OKxDownloadState,
    val reasonCode: Int? = null,
    val waitReason: OKxDownloadWaitReason? = null,
    val transferMetrics: OKxDownloadTransferMetrics = OKxDownloadTransferMetrics(),
) {

    init {
        require(progress in 0f..1f) {
            "Download progress must be in 0f <= range <= 1f, but was $progress"
        }
    }
}

/**
 * **Определяет причину временной остановки загрузки.**
 *
 * Не зависит от констант Android DownloadManager.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
enum class OKxDownloadWaitReason {
    WAITING_TO_RETRY,
    WAITING_FOR_NETWORK,
    WAITING_FOR_UNMETERED_NETWORK,
    PAUSED_BY_SYSTEM,
}

/**
 * **Определяет состояние задачи загрузки.**
 *
 * Используется вместо платформенных констант Android
 * во внутренних контрактах и UI.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
enum class OKxDownloadState {

    /** Загрузка успешно завершена. */
    SUCCESSFUL,

    /** Загрузка завершилась ошибкой. */
    FAILED,

    /** Задача ожидает начала передачи. */
    PENDING,

    /** Данные активно загружаются. */
    RUNNING,

    /** Передача временно приостановлена. */
    PAUSED,

    /** Состояние загрузки неизвестно. */
    UNKNOWN;
}
