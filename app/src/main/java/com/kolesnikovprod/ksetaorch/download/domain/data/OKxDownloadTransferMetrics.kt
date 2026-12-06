package com.kolesnikovprod.ksetaorch.download.domain.data

/**
 * **Хранит метрики передачи данных одной задачи загрузки.**
 *
 * Содержит необработанные значения без UI-форматирования.
 * Представление единиц измерения и ETA определяется presentation-слоем.
 *
 * @property downloadedBytes количество загруженных байтов.
 * @property totalBytes полный размер файла или `null`, если неизвестен.
 * @property averageSpeedBytesPerSecond сглаженная скорость в байтах в секунду.
 * @property estimatedRemainingTimeSeconds оставшееся время в секундах
 * или `null`, если оценка недоступна.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
data class OKxDownloadTransferMetrics(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val averageSpeedBytesPerSecond: Long = 0L,
    val estimatedRemainingTimeSeconds: Long? = null,
) {

    init {
        require(downloadedBytes >= 0L) {
            "Downloaded byte count must not be negative"
        }

        require(totalBytes == null || totalBytes >= 0L) {
            "Total byte count must not be negative"
        }

        require(averageSpeedBytesPerSecond >= 0L) {
            "Average download speed must not be negative"
        }

        require(
            estimatedRemainingTimeSeconds == null ||
                    estimatedRemainingTimeSeconds >= 0L
        ) {
            "Estimated remaining time must not be negative"
        }
    }
}
