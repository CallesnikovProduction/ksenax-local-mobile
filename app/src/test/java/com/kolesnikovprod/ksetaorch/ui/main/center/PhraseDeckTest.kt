package com.kolesnikovprod.ksetaorch.ui.main.center

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhraseDeckTest {
    @Test fun roundsContainAllPhrasesWithoutImmediateRepetition() {
        val phrases = listOf("Локальный мир", "A local world", "Мягкий свет")
        val deck = PhraseDeck(phrases, Random(31))
        val selected = List(30) { requireNotNull(deck.next()) }
        selected.chunked(phrases.size).forEach { round ->
            assertEquals(phrases.toSet(), round.toSet())
        }
        selected.zipWithNext().forEach { (previous, next) -> assertNotEquals(previous, next) }
    }

    @Test fun emptyAndSinglePhraseSetsDoNotFailAtRoundBoundary() {
        assertNull(PhraseDeck(emptyList()).next())
        val deck = PhraseDeck(listOf("Один мир"), Random(9))
        repeat(5) { assertEquals("Один мир", deck.next()) }
    }

    @Test fun supplementaryCharactersCountAsOneTimingUnitAndLongTextIsBounded() {
        assertEquals(phraseRevealDuration("abc"), phraseRevealDuration("a😀c"))
        assertEquals(4000, phraseRevealDuration("Длинная фраза ".repeat(1000)))
        assertTrue(phraseRevealDuration("Мягкий свет") > phraseRevealDuration("Свет"))
    }
}
