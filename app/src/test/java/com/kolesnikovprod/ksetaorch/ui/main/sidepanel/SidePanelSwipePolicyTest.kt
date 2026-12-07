package com.kolesnikovprod.ksetaorch.ui.main.sidepanel

import org.junit.Assert.*
import org.junit.Test

class SidePanelSwipePolicyTest {
    @Test fun slowReleaseUsesNearestAnchor() {
        assertFalse(shouldOpenFullScreenPanel(0.49f, 0f))
        assertTrue(shouldOpenFullScreenPanel(0.51f, 0f))
    }
    @Test fun flingDirectionOverridesPosition() {
        assertTrue(shouldOpenFullScreenPanel(0.2f, 1.1f))
        assertFalse(shouldOpenFullScreenPanel(0.8f, -1.1f))
    }
    @Test fun invalidVelocityFallsBackToPosition() {
        assertTrue(shouldOpenFullScreenPanel(0.7f, Float.NaN))
        assertFalse(shouldOpenFullScreenPanel(Float.NaN, Float.NaN))
    }
}
