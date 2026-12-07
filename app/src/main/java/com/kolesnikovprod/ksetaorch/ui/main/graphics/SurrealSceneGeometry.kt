package com.kolesnikovprod.ksetaorch.ui.main.graphics

import kotlin.math.min

/**
 * One isotropic scene scale keeps the sphere circular and the portal arch stable.
 * Wide windows reserve the left half for branding rather than stretching the art.
 * @since 0.4
 */
internal data class SurrealSceneGeometry(
    val width: Float,
    val height: Float,
    val unit: Float,
    val centerX: Float,
    val baseline: Float,
    val wide: Boolean,
) {
    val portalWidth: Float get() = unit * 0.29f
    val portalHeight: Float get() = unit * 0.32f
    val sphereRadius: Float get() = unit * 0.06f
    fun x(position: Float): Float = centerX + (position - 0.5f) * unit
    fun y(distanceFromBase: Float): Float = baseline + distanceFromBase * unit
}

/** Finite container dimensions are the only inputs; no physical orientation is used. @since 0.4 */
internal fun surrealSceneGeometry(width: Float, height: Float): SurrealSceneGeometry {
    val safeWidth = width.takeIf { it.isFinite() && it > 0f } ?: 1f
    val safeHeight = height.takeIf { it.isFinite() && it > 0f } ?: 1f
    val wide = safeWidth > safeHeight * 1.2f
    return SurrealSceneGeometry(
        width = safeWidth,
        height = safeHeight,
        unit = if (wide) min(safeWidth * 0.52f, safeHeight * 0.95f)
            else min(safeWidth, safeHeight * 0.85f),
        centerX = safeWidth * if (wide) 0.74f else 0.5f,
        baseline = safeHeight * 0.68f,
        wide = wide,
    )
}
