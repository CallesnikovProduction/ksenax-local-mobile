package com.kolesnikovprod.ksetaorch.ui.main.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SurrealSceneLightingTest {
    @Test fun lightReachesFullTransparencyBeforeItsSupportCanBeSeen() {
        assertEquals(1f, sceneLightFalloff(0f), 0f)
        assertEquals(0f, sceneLightFalloff(1f), 0f)
        assertEquals(0f, sceneLightFalloff(2f), 0f)
        assertTrue(sceneLightFalloff(0.999f) < 0.0000001f)
        assertEquals(0f, sceneLightFalloff(Float.NaN), 0f)
        assertEquals(0f, sceneLightFalloff(Float.POSITIVE_INFINITY), 0f)
    }

    @Test fun scatteringCannotFormAnOuterBrightBand() {
        val profile = (0..100).map { sceneLightFalloff(it / 100f) }
        assertTrue(profile.all { it.isFinite() && it in 0f..1f })
        assertTrue(profile.zipWithNext().all { (inner, outer) -> outer <= inner })
        assertTrue(SceneLightStops.first() == 0f && SceneLightStops.last() == 1f)
        assertTrue(SceneLightStops.zipWithNext().all { (left, right) -> left < right })
    }

    @Test fun allIslandSizesKeepTheirReflectionBelowThePhysicalVolume() {
        for (width in listOf(40f, 100f, 456f)) {
            val planeDepth = width * IslandHalfDepthRatio
            val tipDepth = width * IslandLowerDepthRatio
            val reflectionDistance = width * IslandReflectionDistanceRatio
            assertTrue(planeDepth < tipDepth)
            assertTrue(tipDepth < width / 3f)
            assertTrue(reflectionDistance > tipDepth)
            assertEquals(0.25f, 2f * planeDepth / width, 0.00001f)
        }
    }
}
