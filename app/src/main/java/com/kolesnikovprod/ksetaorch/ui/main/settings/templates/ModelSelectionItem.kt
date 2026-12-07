package com.kolesnikovprod.ksetaorch.ui.main.settings.templates

/**
 * Immutable projection of caller-owned selection/availability, not a catalogue.
 *
 * @since 0.4
 */
data class ModelSelectionItem<T : Any>(
    /**
     * Stable caller-owned identity.
     *
     * @since 0.4
     */
    val id: T,
    /**
     * Model catalogue title.
     *
     * @since 0.4
     */
    val title: String,
    /**
     * Unabridged model description.
     *
     * @since 0.4
     */
    val description: String,
    /**
     * Confirmed selection, not an optimistic local choice.
     *
     * @since 0.4
     */
    val selected: Boolean,
    /**
     * Availability reported by the caller.
     *
     * @since 0.4
     */
    val installed: Boolean,
    /**
     * Optional catalogue qualification, including experimental status.
     *
     * @since 0.4
     */
    val badge: String? = null,
    /**
     * Enables both card and download interactions.
     *
     * @since 0.4
     */
    val enabled: Boolean = true,
)

/**
 * Selects the indicator-bearing layout from container bounds in dp.
 *
 * @since 0.4
 */
internal fun modelSelectionIsWide(width: Float, height: Float): Boolean =
    width >= 600f && width > height * 1.25f
