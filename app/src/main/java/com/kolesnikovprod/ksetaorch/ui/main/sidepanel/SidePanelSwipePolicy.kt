package com.kolesnikovprod.ksetaorch.ui.main.sidepanel

/** Velocity is measured in panel widths per second; cancellation restores the prior anchor. @since 0.4 */
internal fun shouldOpenFullScreenPanel(progress: Float, velocity: Float): Boolean = when {
    velocity.isFinite() && velocity > 0.8f -> true
    velocity.isFinite() && velocity < -0.8f -> false
    else -> progress.isFinite() && progress >= 0.5f
}
