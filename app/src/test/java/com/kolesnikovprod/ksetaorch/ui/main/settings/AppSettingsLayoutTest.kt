package com.kolesnikovprod.ksetaorch.ui.main.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Layout decisions must not depend on device orientation or mutate draft state.
 *
 * @since 0.4
 */
class AppSettingsLayoutTest {
    /**
     * Regression for the connected 369dp phone: section content is about 293dp,
     * which must not trigger the previous unconditional 300dp stacking rule.
     *
     * @since 0.4
     */
    @Test fun normalPhoneRowsStayInlineWithoutSacrificingLargeText() {
        assertFalse(settingsRowIsStacked(293f, 1f))
        assertFalse(settingsRowIsStacked(317f, 1f))
        assertTrue(settingsRowIsStacked(244f, 1f))
        assertTrue(settingsRowIsStacked(293f, 1.5f))
    }
    /**
     * Narrow and square windows retain a readable single column.
     *
     * @since 0.4
     */
    @Test fun narrowAndSquareWindowsStack() {
        assertFalse(settingsUseTwoColumns(393f, 852f, 1f))
        assertFalse(settingsUseTwoColumns(640f, 360f, 1f))
        assertFalse(settingsUseTwoColumns(800f, 800f, 1f))
    }

    /**
     * Both reference landscape sizes can place the same sections side by side.
     *
     * @since 0.4
     */
    @Test fun wideWindowsUseTwoColumns() {
        assertTrue(settingsUseTwoColumns(800f, 360f, 1f))
        assertTrue(settingsUseTwoColumns(852f, 393f, 1f))
    }

    /**
     * Large text falls back to scrolling rather than compressing controls.
     *
     * @since 0.4
     */
    @Test fun fontScaleCanForceStacking() {
        assertFalse(settingsUseTwoColumns(800f, 360f, 1.5f))
        assertTrue(settingsUseTwoColumns(1200f, 600f, 1.5f))
    }

    /**
     * Dirty state remains the real draft comparison, not a presentation flag.
     *
     * @since 0.4
     */
    @Test fun draftComparisonRemainsSourceOfStatus() {
        val saved = KsenaxAppSettingsSnapshot()
        assertFalse(KsenaxSettingsUiState(saved).hasUnsavedChanges)
        assertTrue(KsenaxSettingsUiState(saved, saved.copy(contextWindow = KsenaxContextWindow.Tokens8K)).hasUnsavedChanges)
    }
}
