package com.kolesnikovprod.ksetaorch.communication.voice.view

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** A complete cycle meets itself at phase wrap, avoiding a periodic waveform jump. @since 0.4 */
internal fun voiceRibbonCarrier(position: Float, ribbon: Int, phase: Float): Float =
    sin((position * (3.8f + ribbon * 0.6f) + phase * 2f + ribbon * 0.33f) * PI.toFloat())

/**
 * Bounded RMS history for presentation only, not a frequency spectrum.
 * Attack/release use elapsed time; stopping preserves the last shape while it settles.
 *
 * @since 0.4
 */
internal class VoiceRibbonEnvelope {
    private val samples = FloatArray(SampleCount)
    private var sampleElapsedMillis = 0f
    private var settleMillis = SettleMillis
    private var wasRecording = false

    internal var level: Float = 0f
        private set

    /** True once the previous recording has reached the processing axis. @since 0.4 */
    internal val isSettled: Boolean
        get() = settleMillis >= SettleMillis

    /** Advances from the latest normalized RMS value without retaining audio buffers. @since 0.4 */
    internal fun advance(value: Float, recording: Boolean, elapsedMillis: Float) {
        val elapsed = elapsedMillis.takeIf { it.isFinite() }?.coerceIn(0f, 500f) ?: 0f
        if (recording) {
            if (!wasRecording) {
                samples.fill(0f)
                level = 0f
                sampleElapsedMillis = 0f
            }
            settleMillis = 0f
            val normalized = value.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
            val target = if (normalized < 0.008f) 0f else normalized
            val timeConstant = if (target > level) 65f else 180f
            level += (target - level) * (1f - exp(-elapsed / timeConstant))
            sampleElapsedMillis += elapsed
            while (sampleElapsedMillis >= SampleMillis) {
                samples.copyInto(samples, destinationOffset = 0, startIndex = 1)
                samples[samples.lastIndex] = level
                sampleElapsedMillis -= SampleMillis
            }
            samples[samples.lastIndex] = level
        } else {
            settleMillis = (settleMillis + elapsed).coerceAtMost(SettleMillis)
            if (settleMillis >= SettleMillis) {
                samples.fill(0f)
                level = 0f
            }
        }
        wasRecording = recording
    }

    /** Newer amplitude is centered; the edge taper is artistic, not spectral. @since 0.4 */
    internal fun amplitudeAt(position: Float): Float {
        val x = position.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        val historyPosition = (1f - abs(x - 0.5f) * 2f) * samples.lastIndex
        val left = historyPosition.toInt().coerceIn(samples.indices)
        val right = (left + 1).coerceAtMost(samples.lastIndex)
        val fraction = historyPosition - left
        val sample = samples[left] + (samples[right] - samples[left]) * fraction
        val taper = sin(PI.toFloat() * x).coerceAtLeast(0f).pow(1.4f)
        val remaining = 1f - (settleMillis / SettleMillis).coerceIn(0f, 1f)
        val settle = remaining * remaining * (3f - 2f * remaining)
        return sample * taper * settle
    }

    /** @since 0.4 */
    internal companion object {
        const val SampleCount = 36
        private const val SampleMillis = 33f
        private const val SettleMillis = 280f
    }
}
