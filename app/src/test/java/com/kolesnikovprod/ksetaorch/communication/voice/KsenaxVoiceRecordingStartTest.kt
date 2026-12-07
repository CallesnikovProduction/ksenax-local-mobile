package com.kolesnikovprod.ksetaorch.communication.voice

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KsenaxVoiceRecordingStartTest {
    @Test fun confirmedStartPublishesRecordingOnlyForThePendingProfile() {
        val pending = KsenaxVoiceSnapshot(isStartingRecording = true,
            recordingProfile = KsenaxVoiceRecordingProfile.Vosk)
        val recording = pending.afterRecordingStarted(KsenaxVoiceRecordingProfile.Vosk)
        assertTrue(recording.isRecording)
        assertFalse(recording.isStartingRecording)
        assertEquals(KsenaxVoiceRecordingProfile.Vosk, recording.recordingProfile)
        assertEquals(0L, recording.recordingDurationMillis)
        assertSame(pending, pending.afterRecordingStarted(KsenaxVoiceRecordingProfile.Gemma))
    }

    @Test fun lateNativeStartCannotRestoreStoppedClosedOrProcessingRecording() {
        val closed = KsenaxVoiceSnapshot()
        val stopped = KsenaxVoiceSnapshot(isProcessingVoice = true)
        val processing = KsenaxVoiceSnapshot(isStartingRecording = true,
            isProcessingVoice = true, recordingProfile = KsenaxVoiceRecordingProfile.Gemma)
        for (snapshot in listOf(closed, stopped, processing)) {
            assertSame(snapshot, snapshot.afterRecordingStarted(KsenaxVoiceRecordingProfile.Gemma))
            assertFalse(snapshot.isRecording)
        }
    }

    @Test fun pendingRequestDoesNotPublishRecordingAndDuplicateStartIsIgnored() = runTest {
        val scope = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
        val controller = KsenaxVoiceController()
        var callbackCount = 0
        controller.startRecording(scope, File("unused-voice-start-test.wav"),
            KsenaxVoiceRecordingProfile.Gemma, { callbackCount++ }, { callbackCount++ })
        val pending = controller.currentSnapshot()
        assertTrue(pending.isStartingRecording)
        assertFalse(pending.isRecording)
        assertEquals(0L, pending.recordingDurationMillis)
        controller.startRecording(scope, File("unused-voice-start-test-duplicate.wav"),
            KsenaxVoiceRecordingProfile.Vosk, { callbackCount++ }, { callbackCount++ })
        assertEquals(KsenaxVoiceRecordingProfile.Gemma, controller.currentSnapshot().recordingProfile)
        controller.stopRecording()
        assertFalse(controller.currentSnapshot().isStartingRecording)
        scope.cancel()
        runCurrent()
        assertFalse(controller.currentSnapshot().isRecording)
        assertFalse(controller.currentSnapshot().isProcessingVoice)
        assertEquals(0, callbackCount)
        controller.close()
    }

    @Test fun scopeCancelledBeforeLaunchCannotLeavePendingMicrophoneState() = runTest {
        val scope = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
        scope.cancel()
        val controller = KsenaxVoiceController()
        controller.startRecording(scope, File("unused-voice-start-test-cancelled.wav"),
            KsenaxVoiceRecordingProfile.Gemma, { error("Cancelled request completed") },
            { error("Cancellation was converted into failure: $it") })
        runCurrent()
        assertFalse(controller.currentSnapshot().isStartingRecording)
        assertFalse(controller.currentSnapshot().isRecording)
        assertFalse(controller.currentSnapshot().isProcessingVoice)
        controller.close()
    }
}
