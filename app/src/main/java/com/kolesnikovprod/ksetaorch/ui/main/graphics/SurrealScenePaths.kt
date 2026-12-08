package com.kolesnikovprod.ksetaorch.ui.main.graphics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path

/** Cached silhouettes and open crests share one scene frame. @since 0.4 */
internal class SurrealScenePaths(val geometry: SurrealSceneGeometry) {
    val portal = arch(geometry.centerX, geometry.baseline, geometry.portalWidth, geometry.portalHeight)
    val portalRim = arch(geometry.centerX, geometry.baseline, geometry.portalWidth, geometry.portalHeight, closeBase = false)
    val innerPortal = arch(geometry.centerX, geometry.baseline,
        geometry.portalWidth * 0.64f, geometry.portalHeight * 0.84f)
    val innerPortalRim = arch(geometry.centerX, geometry.baseline,
        geometry.portalWidth * 0.64f, geometry.portalHeight * 0.84f, closeBase = false)
    val sphereCenter = Offset(geometry.x(0.72f), geometry.y(-0.48f))
    val sphere = Path().apply {
        val r = geometry.sphereRadius
        addOval(Rect(sphereCenter.x - r, sphereCenter.y - r, sphereCenter.x + r, sphereCenter.y + r))
    }
    val leftHillCrest = Path().apply {
        moveTo(geometry.x(-0.12f), geometry.y(-0.11f))
        cubicTo(geometry.x(0.045f), geometry.y(-0.27f), geometry.x(0.115f), geometry.y(-0.17f),
            geometry.x(0.22f), geometry.y(-0.08f))
        cubicTo(geometry.x(0.30f), geometry.y(-0.0114f), geometry.x(0.35f), geometry.y(-0.055f),
            geometry.x(0.43f), geometry.y(0.035f))
    }
    val rightHillCrest = Path().apply {
        moveTo(geometry.x(0.56f), geometry.y(0.04f))
        cubicTo(geometry.x(0.655f), geometry.y(0.005f), geometry.x(0.69f), geometry.y(-0.085f),
            geometry.x(0.78f), geometry.y(-0.115f))
        cubicTo(geometry.x(0.87f), geometry.y(-0.145f), geometry.x(0.98f), geometry.y(-0.19f),
            geometry.x(1.14f), geometry.y(-0.12f))
    }
    // The closing edges extend beyond the drawing window, and are never stroked.
    val leftHill = Path().apply {
        addPath(leftHillCrest)
        lineTo(geometry.x(0.43f), geometry.height + geometry.unit)
        lineTo(geometry.x(-0.12f), geometry.height + geometry.unit)
        close()
    }
    val rightHill = Path().apply {
        addPath(rightHillCrest)
        lineTo(geometry.x(1.14f), geometry.height + geometry.unit)
        lineTo(geometry.x(0.56f), geometry.height + geometry.unit)
        close()
    }
    val diamonds = listOf(
        FloatingDiamond(Offset(geometry.x(0.20f), geometry.y(0.005f)), geometry.unit * 0.18f),
        FloatingDiamond(Offset(geometry.x(0.80f), geometry.y(0.055f)), geometry.unit * 0.19f),
        FloatingDiamond(Offset(geometry.x(0.49f), geometry.y(0.16f)), geometry.unit * 0.38f),
    )
}

/** A semicircular crown meets vertical jambs tangentially, with a shared base. @since 0.4 */
private fun arch(centerX: Float, baseline: Float, width: Float, height: Float, closeBase: Boolean = true) = Path().apply {
    val radius = width / 2f
    val top = baseline - height
    val spring = top + radius
    val control = radius * 0.5522848f
    moveTo(centerX - radius, baseline)
    lineTo(centerX - radius, spring)
    cubicTo(centerX - radius, spring - control, centerX - control, top, centerX, top)
    cubicTo(centerX + control, top, centerX + radius, spring - control, centerX + radius, spring)
    lineTo(centerX + radius, baseline)
    if (closeBase) close()
}

/** Facets share vertices; reflection remains below the shallow inverted volume. @since 0.4 */
internal class FloatingDiamond(val center: Offset, val width: Float) {
    val halfDepth = width * IslandHalfDepthRatio
    val lowerDepth = width * IslandLowerDepthRatio
    val reflectionCenter = center + Offset(0f, width * IslandReflectionDistanceRatio)
    val top = Path().apply {
        moveTo(center.x - width / 2f, center.y)
        lineTo(center.x, center.y - halfDepth)
        lineTo(center.x + width / 2f, center.y)
        lineTo(center.x, center.y + halfDepth)
        close()
    }
    val left = Path().apply {
        moveTo(center.x - width / 2f, center.y)
        lineTo(center.x, center.y + halfDepth)
        lineTo(center.x, center.y + lowerDepth)
        close()
    }
    val right = Path().apply {
        moveTo(center.x + width / 2f, center.y)
        lineTo(center.x, center.y + halfDepth)
        lineTo(center.x, center.y + lowerDepth)
        close()
    }
}
