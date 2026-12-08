package com.kolesnikovprod.ksetaorch.ui.main.graphics

import kotlin.math.exp

/** Finite, smooth support with zero value and slope at its outer boundary. @since 0.4 */
internal fun sceneLightFalloff(distance: Float): Float {
    if (!distance.isFinite()) return 0f
    val radius = distance.coerceIn(0f, 1f)
    val remaining = 1f - radius * radius
    return exp(-7f * radius * radius) * remaining * remaining
}

/** Cached radial stops are shared by portal, orbit atmosphere and island reflections. @since 0.4 */
internal val SceneLightStops = listOf(0f, 0.16f, 0.32f, 0.5f, 0.7f, 0.86f, 1f)

/** A shallow shared projection avoids arbitrarily tilted or overdeep island silhouettes. @since 0.4 */
internal const val IslandHalfDepthRatio = 0.125f
/** The inverted volume remains smaller than one third of its upper-plane width. @since 0.4 */
internal const val IslandLowerDepthRatio = 0.29f
/** Ground reflection follows the same geometric scale, below the lowest facet. @since 0.4 */
internal const val IslandReflectionDistanceRatio = 0.39f
