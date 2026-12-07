package com.kolesnikovprod.ksetaorch.communication.voice.view

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceRibbonEnvelopeTest {
    @Test fun carrierHasNoJumpAtCycleBoundary() {
        for (ribbon in 0..2) for (point in 0..36) {
            assertEquals(voiceRibbonCarrier(point / 36f, ribbon, 0f),
                voiceRibbonCarrier(point / 36f, ribbon, 1f), 0.00001f)
        }
    }
    @Test fun silenceAndInvalidSamplesNeverInventActivity() {
        val envelope = VoiceRibbonEnvelope()
        for (level in listOf(0f, 0.001f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            repeat(60) { envelope.advance(level, recording = true, elapsedMillis = 16f) }
            assertEquals(0f, envelope.amplitudeAt(0.5f), 0f)
        }
    }

    @Test fun attackUsesElapsedTimeAndReleaseIsSlower() {
        val sixtyHz = VoiceRibbonEnvelope()
        val thirtyHz = VoiceRibbonEnvelope()
        repeat(60) { sixtyHz.advance(1f, true, 16f) }
        repeat(30) { thirtyHz.advance(1f, true, 32f) }
        assertEquals(sixtyHz.level, thirtyHz.level, 0.00001f)
        assertTrue(sixtyHz.level > 0.99f)
        sixtyHz.advance(0f, true, 65f)
        assertTrue(sixtyHz.level > 0.65f)
    }

    @Test fun stoppingPreservesThenSettlesTheActualShape() {
        val envelope = VoiceRibbonEnvelope()
        repeat(60) { envelope.advance(0.8f, true, 16f) }
        val before = envelope.amplitudeAt(0.5f)
        envelope.advance(0f, false, 100f)
        assertTrue(envelope.amplitudeAt(0.5f) in 0f..before)
        assertTrue(envelope.amplitudeAt(0.5f) > 0f)
        envelope.advance(0f, false, 180f)
        assertEquals(0f, envelope.amplitudeAt(0.5f), 0f)
        envelope.advance(0f, true, 16f)
        assertEquals(0f, envelope.amplitudeAt(0.5f), 0f)
    }

    @Test fun taperAndNormalizationKeepGeometryBounded() {
        val envelope = VoiceRibbonEnvelope()
        repeat(100) { envelope.advance(100f, true, 33f) }
        assertEquals(0f, envelope.amplitudeAt(0f), 0f)
        assertEquals(0f, envelope.amplitudeAt(1f), 0.00001f)
        repeat(100) { assertTrue(envelope.amplitudeAt(it / 99f) in 0f..1f) }
        assertTrue(envelope.amplitudeAt(0.5f) > envelope.amplitudeAt(0.1f))
        assertEquals(0f, envelope.amplitudeAt(Float.NaN), 0f)
    }

    @Test fun invalidInputAfterSpeechDecaysWithoutPoisoningTheBuffer() {
        val envelope = VoiceRibbonEnvelope()
        repeat(60) { envelope.advance(1f, true, 16f) }
        repeat(120) { envelope.advance(Float.NaN, true, 33f) }
        assertTrue(envelope.amplitudeAt(0.5f).isFinite())
        assertTrue(envelope.amplitudeAt(0.5f) < 0.001f)
        envelope.advance(1f, true, Float.NaN)
        assertTrue(envelope.level.isFinite())
    }
}
