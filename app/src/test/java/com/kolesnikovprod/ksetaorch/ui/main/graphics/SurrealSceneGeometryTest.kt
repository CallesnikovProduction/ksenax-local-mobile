package com.kolesnikovprod.ksetaorch.ui.main.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SurrealSceneGeometryTest {
    @Test fun portraitMatchesSpatialAnchorsWithoutDistortingPortal() {
        val scene = surrealSceneGeometry(393f, 700f)
        assertFalse(scene.wide)
        assertEquals(196.5f, scene.centerX, 0.001f)
        assertEquals(476f, scene.baseline, 0.001f)
        assertEquals(0.32f / 0.29f, scene.portalHeight / scene.portalWidth, 0.001f)
        assertEquals(0.06f, scene.sphereRadius / scene.unit, 0.001f)
        assertTrue(scene.y(-0.32f) > 700f * 0.45f)
    }

    @Test fun wideWindowReservesBrandSpaceAndRetainsObjectProportions() {
        val portrait = surrealSceneGeometry(393f, 852f)
        val wide = surrealSceneGeometry(852f, 393f)
        assertTrue(wide.wide)
        assertTrue(wide.x(0f) > wide.width * 0.5f)
        assertTrue(wide.x(1f) < wide.width)
        assertTrue(wide.y(-0.48f) > 0f)
        assertEquals(portrait.portalHeight / portrait.portalWidth,
            wide.portalHeight / wide.portalWidth, 0.001f)
    }

    @Test fun resizedWindowScalesAllObjectsTogether() {
        val small = surrealSceneGeometry(320f, 568f)
        val large = surrealSceneGeometry(640f, 1136f)
        assertEquals(small.unit * 2, large.unit, 0.001f)
        assertEquals(small.portalWidth * 2, large.portalWidth, 0.001f)
        assertEquals(small.sphereRadius * 2, large.sphereRadius, 0.001f)
    }

    @Test fun unusableConstraintsNeverProduceInvalidGeometry() {
        for (value in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            val scene = surrealSceneGeometry(value, value)
            assertTrue(scene.unit.isFinite() && scene.unit > 0f)
            assertTrue(scene.portalHeight.isFinite() && scene.portalHeight > 0f)
        }
    }
}
