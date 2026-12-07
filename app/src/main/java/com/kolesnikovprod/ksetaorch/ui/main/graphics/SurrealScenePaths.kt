package com.kolesnikovprod.ksetaorch.ui.main.graphics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path

/** Cached paths in one scene coordinate system, independent of application state. @since 0.4 */
internal class SurrealScenePaths(val geometry: SurrealSceneGeometry) {
    val portal = arch(geometry.centerX, geometry.baseline, geometry.portalWidth, geometry.portalHeight)
    val innerPortal = arch(geometry.centerX, geometry.baseline,
        geometry.portalWidth * 0.64f, geometry.portalHeight * 0.84f)
    val sphereCenter = Offset(geometry.x(0.72f), geometry.y(-0.48f))
    val sphere = Path().apply {
        val r = geometry.sphereRadius
        addOval(Rect(sphereCenter.x - r, sphereCenter.y - r, sphereCenter.x + r, sphereCenter.y + r))
    }
    val leftHill = Path().apply {
        moveTo(geometry.x(-0.12f), geometry.y(-0.10f))
        cubicTo(geometry.x(0.05f), geometry.y(-0.28f), geometry.x(0.14f), geometry.y(-0.15f),
            geometry.x(0.22f), geometry.y(-0.08f))
        cubicTo(geometry.x(0.29f), geometry.y(-0.015f), geometry.x(0.29f), geometry.y(-0.08f),
            geometry.x(0.43f), geometry.y(0.035f))
        lineTo(geometry.x(0.51f), geometry.y(0.4f))
        lineTo(geometry.x(-0.12f), geometry.y(0.4f))
        close()
    }
    val rightHill = Path().apply {
        moveTo(geometry.x(0.56f), geometry.y(0.04f))
        cubicTo(geometry.x(0.66f), geometry.y(-0.015f), geometry.x(0.69f), geometry.y(-0.10f),
            geometry.x(0.76f), geometry.y(-0.08f))
        cubicTo(geometry.x(0.87f), geometry.y(-0.21f), geometry.x(0.98f), geometry.y(-0.20f),
            geometry.x(1.14f), geometry.y(-0.12f))
        lineTo(geometry.x(1.14f), geometry.y(0.4f))
        lineTo(geometry.x(0.56f), geometry.y(0.4f))
        close()
    }
    val floor = listOf(
        perspective(0.45f, 0.50f, 0.05f, 0.43f),
        perspective(0.50f, 0.55f, 0.43f, 0.86f),
        perspective(0.55f, 0.60f, 0.86f, 1.12f),
    )
    val diamonds = listOf(
        FloatingDiamond(Offset(geometry.x(0.20f), geometry.y(0.005f)), geometry.unit * 0.18f),
        FloatingDiamond(Offset(geometry.x(0.80f), geometry.y(0.055f)), geometry.unit * 0.19f),
        FloatingDiamond(Offset(geometry.x(0.49f), geometry.y(0.16f)), geometry.unit * 0.38f),
    )

    private fun perspective(startLeft: Float, startRight: Float, endLeft: Float, endRight: Float) = Path().apply {
        moveTo(geometry.x(startLeft), geometry.baseline)
        lineTo(geometry.x(startRight), geometry.baseline)
        lineTo(geometry.x(endRight), geometry.y(0.44f))
        lineTo(geometry.x(endLeft), geometry.y(0.44f))
        close()
    }
}

/** A semicircular crown meets the vertical jambs tangentially. @since 0.4 */
private fun arch(centerX: Float, baseline: Float, width: Float, height: Float) = Path().apply {
    val radius = width / 2f
    val top = baseline - height
    val spring = top + radius
    val control = radius * 0.5522848f
    moveTo(centerX - radius, baseline)
    lineTo(centerX - radius, spring)
    cubicTo(centerX - radius, spring - control, centerX - control, top, centerX, top)
    cubicTo(centerX + control, top, centerX + radius, spring - control, centerX + radius, spring)
    lineTo(centerX + radius, baseline)
    close()
}

/** Upper plane and differently lit lower facets share vertices and the same reflection anchor. @since 0.4 */
internal class FloatingDiamond(val center: Offset, val width: Float) {
    val top = Path().apply {
        moveTo(center.x - width / 2f, center.y)
        lineTo(center.x, center.y - width * 0.19f)
        lineTo(center.x + width / 2f, center.y)
        lineTo(center.x, center.y + width * 0.19f)
        close()
    }
    val left = Path().apply {
        moveTo(center.x - width / 2f, center.y)
        lineTo(center.x, center.y + width * 0.19f)
        lineTo(center.x, center.y + width * 0.42f)
        close()
    }
    val right = Path().apply {
        moveTo(center.x + width / 2f, center.y)
        lineTo(center.x, center.y + width * 0.19f)
        lineTo(center.x, center.y + width * 0.42f)
        close()
    }
}
