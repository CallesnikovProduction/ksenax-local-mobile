package com.kolesnikovprod.ksetaorch.ui.main.mode

import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import org.junit.Assert.*
import org.junit.Test

/** Guards release semantics independently of pixels, gestures and model/navigation state. @since 0.4 */
class ModePresentationTest {
    @Test fun nearestSegmentUsesActualSegmentHeightAndClampsEdges() {
        assertEquals(0, nearestModeIndex(-100f, 80f, 3))
        assertEquals(1, nearestModeIndex(41f, 80f, 3))
        assertEquals(2, nearestModeIndex(500f, 80f, 3))
        assertEquals(1, nearestModeIndex(130f, 160f, 3))
    }
    @Test fun nonFiniteOrDegenerateGeometryCannotSelectOutsideTheTrack() {
        for (offset in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            assertEquals(0, nearestModeIndex(offset, 80f, 3))
        }
        assertEquals(0, nearestModeIndex(100f, 0f, 3))
        assertEquals(0, nearestModeIndex(100f, Float.NaN, 3))
        assertEquals(0, nearestModeIndex(100f, 80f, 1))
    }
    @Test fun releaseOnAuthoritativeModeDoesNotEmitDuplicateTransition() {
        assertNull(modeChangeAtRelease(80f, 80f, ChatMode.entries, ChatMode.Agentic))
        assertEquals(ChatMode.Temporaric, modeChangeAtRelease(159f, 80f, ChatMode.entries, ChatMode.Agentic))
        assertEquals(ChatMode.Basic, modeChangeAtRelease(0f, 80f, ChatMode.entries, ChatMode.Agentic))
        assertNull(modeChangeAtRelease(Float.NaN, 80f, ChatMode.entries, ChatMode.Agentic))
        assertNull(modeChangeAtRelease(80f, 0f, ChatMode.entries, ChatMode.Agentic))
    }
    @Test fun existingCopyIsRetainedRatherThanReferenceCapabilities() {
        assertEquals("Стандартный диалог с локальной моделью", ChatMode.Basic.description)
        assertEquals("Режим для действий\nна устройстве из рабочей папки.", ChatMode.Agentic.description)
        assertEquals("Временный чат. Не регистрируется в памяти.", ChatMode.Temporaric.description)
    }
}
