package com.kolesnikovprod.ksetaorch.communication.model

import org.junit.Assert.*
import org.junit.Test

/** Проверяет прикладные пределы; не имитирует tokenizer или Android inference.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
class KsenaxModelContextBudgetTest {
    @Test fun `context allocation reserves generation and template space`() {
        val budget = KsenaxModelContextBudget.fromRuntime(KsenaxModelRuntimeConfig(1_024))
        assertEquals(256, budget.generationReserveTokens)
        assertEquals(128, budget.templateReserveTokens)
        assertEquals(640, budget.conservativeInputBytes)
        budget.requireConservativeInput(640)
        assertThrows(IllegalArgumentException::class.java) { budget.requireConservativeInput(641) }
    }

    @Test fun `native catalog memory ceiling is not a bytes equals tokens guard`() {
        val budget = KsenaxModelContextBudget.fromRuntime(KsenaxModelRuntimeConfig(1_024))
        budget.requireInputPayload(4_096)
        assertTrue(budget.maxInputPayloadBytes > 1_024)
        assertThrows(IllegalArgumentException::class.java) { budget.requireInputPayload(1_048_577) }
    }

    @Test fun `unknown context uses a finite conservative fallback`() {
        val budget = KsenaxModelContextBudget.fromRuntime(KsenaxModelRuntimeConfig(null))
        assertEquals(1_024, budget.contextTokens)
        assertTrue(budget.maxResponseBytes > 0)
    }

    @Test fun `large configured contexts cannot overflow memory ceilings`() {
        val budget = KsenaxModelContextBudget.fromRuntime(KsenaxModelRuntimeConfig(Int.MAX_VALUE))
        assertEquals(1_048_576, budget.maxInputPayloadBytes)
        assertEquals(262_144, budget.maxResponseBytes)
        budget.requireResponse(262_144)
        assertThrows(IllegalArgumentException::class.java) { budget.requireResponse(262_145) }
    }

    @Test fun `tiny context rejects input rather than producing a negative allowance`() {
        val budget = KsenaxModelContextBudget.fromRuntime(KsenaxModelRuntimeConfig(1))
        assertEquals(0, budget.conservativeInputBytes)
        assertThrows(IllegalArgumentException::class.java) { budget.requireConservativeInput(1) }
    }
}
