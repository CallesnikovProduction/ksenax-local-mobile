package com.kolesnikovprod.ksetaorch.download.view

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadLayoutTest {
    @Test fun portraitAndSmallSplitScreenStayVertical() {
        assertFalse(usesDownloadLandscape(393f, 852f, 1f))
        assertFalse(usesDownloadLandscape(500f, 300f, 1f))
        assertFalse(usesDownloadLandscape(800f, 700f, 1f))
    }

    @Test fun landscapeUsesContainerNotDeviceOrientation() {
        assertTrue(usesDownloadLandscape(768f, 328f, 1f))
        assertTrue(usesDownloadLandscape(820f, 361f, 1.5f))
    }

    @Test fun largeFontFallsBackToScrollableVerticalContent() {
        assertFalse(usesDownloadLandscape(600f, 328f, 1.5f))
    }

    @Test fun progressNeverExposesInvalidNumbers() {
        assertEquals(0f, normalizedDownloadProgress(Float.NaN), 0f)
        assertEquals(0f, normalizedDownloadProgress(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0f, normalizedDownloadProgress(-1f), 0f)
        assertEquals(1f, normalizedDownloadProgress(2f), 0f)
        assertEquals(0.42f, normalizedDownloadProgress(0.42f), 0f)
    }
}
