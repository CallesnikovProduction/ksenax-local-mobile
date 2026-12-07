package com.kolesnikovprod.ksetaorch.ui.main.settings.templates

import com.kolesnikovprod.ksetaorch.ui.main.settings.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Regression checks for catalogue projections and layout selection.
 *
 * @since 0.4
 */
class ModelSelectionProjectionTest {
    /**
     * Catalogue identity and description are preserved.
     *
     * @since 0.4
     */
    @Test fun responseCatalogueUsesTypedIdentitiesAndRealMetadata() {
        val items = supportedModelItems(KsenaxSupportedTextModel.FunctionGemma, true, true)
        assertEquals(KsenaxSupportedTextModel.entries.toList(), items.map { it.id })
        assertEquals(listOf(false, true), items.map { it.selected })
        items.forEach { assertEquals(it.id.description, it.description) }
    }
    /**
     * Missing artifacts must not gain selected styling.
     *
     * @since 0.4
     */
    @Test fun uninstalledModelCannotLookSelected() {
        val items = supportedModelItems(KsenaxSupportedTextModel.Gemma, false, true)
        assertFalse(items.first().selected)
        assertFalse(items.first().installed)
    }
    /**
     * Voice availability and experimental status remain independent.
     *
     * @since 0.4
     */
    @Test fun voiceCatalogueRetainsExperimentalLabelAndIndependentAvailability() {
        val items = transcribingModelItems(KsenaxTranscribingModel.Vosk, false, true)
        assertFalse(items.first().installed)
        assertTrue(items.last().selected)
        assertEquals(KsenaxTranscribingModel.Vosk.experimentalLabel, items.last().badge)
    }
    /**
     * An absent confirmed selection stays absent.
     *
     * @since 0.4
     */
    @Test fun noConfirmedSelectionDoesNotInventOne() {
        assertTrue(transcribingModelItems(null, true, true).none { it.selected })
    }
    /**
     * Wide layout is a container decision.
     *
     * @since 0.4
     */
    @Test fun layoutUsesAvailableContainer() {
        assertTrue(modelSelectionIsWide(800f, 360f))
        assertFalse(modelSelectionIsWide(393f, 852f))
        assertFalse(modelSelectionIsWide(500f, 350f))
    }
}
