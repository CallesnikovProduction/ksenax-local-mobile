package com.kolesnikovprod.ksetaorch.download.domain.transfer

import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTransferMetrics
import java.util.ArrayDeque
import kotlin.math.ceil

/**
 * **Оценивает скорость загрузки и оставшееся время по скользящему окну измерений.**
 *
 * Использует монотонное время и разницу между крайними замерами.
 * При остановке передачи скорость постепенно снижается до нуля.
 *
 * Хранит состояние одной задачи. Смена downloadId, откат счётчика
 * байтов или времени сбрасывают накопленные измерения.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
internal class DownloadTransferMetricsEstimator(
    private val sampleWindowSize: Int = DEFAULT_SAMPLE_WINDOW_SIZE,
) {

    /**
     * Фиксирует объём загруженных данных и момент измерения.
     *
     * @since 0.3
     */
    private data class TransferSample(
        val downloadedBytes: Long,
        val observedAtNanos: Long,
    )

    private var activeDownloadId: Long? = null
    private val samples = ArrayDeque<TransferSample>(sampleWindowSize)

    init {
        require(sampleWindowSize >= MINIMUM_SAMPLE_WINDOW_SIZE) {
            "Transfer metric window must contain at least two samples"
        }
    }

    // METRICS / МЕТРИКИ

    /**
     * Обновляет окно измерений и возвращает метрики загрузки.
     *
     * Отрицательные значения байтов нормализуются. При смене задачи
     * или откате измерений окно сбрасывается.
     *
     * @param observedAtNanos момент измерения по монотонным часам.
     * @return текущие метрики скорости и оставшегося времени.
     * @since 0.3
     */
    @Synchronized fun estimate(
        downloadId: Long,
        downloadedBytes: Long,
        totalBytes: Long?,
        observedAtNanos: Long = System.nanoTime(),
    ): OKxDownloadTransferMetrics {
        val normalizedDownloadedBytes = downloadedBytes.coerceAtLeast(0L)
        val normalizedTotalBytes = totalBytes?.takeIf { it >= 0L }
        val latestSample = samples.peekLast()

        if (
            activeDownloadId != downloadId ||
            latestSample?.let {
                normalizedDownloadedBytes < it.downloadedBytes ||
                        observedAtNanos <= it.observedAtNanos
            } == true
        ) {
            samples.clear()
            activeDownloadId = downloadId
        }

        samples.addLast(
            TransferSample(
                downloadedBytes = normalizedDownloadedBytes,
                observedAtNanos = observedAtNanos,
            )
        )

        while (samples.size > sampleWindowSize) {
            samples.removeFirst()
        }

        val averageSpeedBytesPerSecond = calculateAverageSpeed()

        val estimatedRemainingTimeSeconds = calculateRemainingTime(
            downloadedBytes = normalizedDownloadedBytes,
            totalBytes = normalizedTotalBytes,
            averageSpeedBytesPerSecond = averageSpeedBytesPerSecond,
        )

        return OKxDownloadTransferMetrics(
            downloadedBytes = normalizedDownloadedBytes,
            totalBytes = normalizedTotalBytes,
            averageSpeedBytesPerSecond = averageSpeedBytesPerSecond,
            estimatedRemainingTimeSeconds = estimatedRemainingTimeSeconds,
        )
    }

    // CALCULATIONS / ВЫЧИСЛЕНИЯ

    /**
     * Рассчитывает среднюю скорость между крайними измерениями окна.
     *
     * @return скорость в байтах в секунду или `0` при недостатке данных.
     * @since 0.3
     */
    private fun calculateAverageSpeed(): Long {
        if (samples.size < MINIMUM_SAMPLE_WINDOW_SIZE) {
            return 0L
        }

        val firstSample = samples.first
        val lastSample = samples.last

        val transferredBytes =
            (lastSample.downloadedBytes - firstSample.downloadedBytes)
                .coerceAtLeast(0L)

        val elapsedNanos =
            lastSample.observedAtNanos - firstSample.observedAtNanos

        if (transferredBytes == 0L || elapsedNanos <= 0L) {
            return 0L
        }

        return (
                transferredBytes.toDouble() *
                        NANOS_PER_SECOND.toDouble() /
                        elapsedNanos.toDouble()
                ).toLong().coerceAtLeast(0L)
    }

    /**
     * Оценивает оставшееся время по текущей средней скорости.
     *
     * @return секунды до завершения или `null`, если ETA неизвестно.
     * @since 0.3
     */
    private fun calculateRemainingTime(
        downloadedBytes: Long,
        totalBytes: Long?,
        averageSpeedBytesPerSecond: Long,
    ): Long? {
        val knownTotalBytes = totalBytes ?: return null
        val remainingBytes =
            (knownTotalBytes - downloadedBytes).coerceAtLeast(0L)

        if (remainingBytes == 0L) {
            return 0L
        }

        if (averageSpeedBytesPerSecond <= 0L) {
            return null
        }

        return ceil(
            remainingBytes.toDouble() /
                    averageSpeedBytesPerSecond.toDouble()
        ).toLong()
    }

    private companion object {
        const val DEFAULT_SAMPLE_WINDOW_SIZE = 5
        const val MINIMUM_SAMPLE_WINDOW_SIZE = 2
        const val NANOS_PER_SECOND = 1_000_000_000L
    }
}
