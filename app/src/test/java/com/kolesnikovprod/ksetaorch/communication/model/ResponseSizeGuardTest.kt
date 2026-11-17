package com.kolesnikovprod.ksetaorch.communication.model

import com.kolesnikovprod.ksetaorch.communication.model.internal.litert.ResponseSizeGuard
import org.junit.Assert.assertThrows
import org.junit.Test

/** Проверяет предел накопления ответа, в том числе разорванные Unicode pairs.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
class ResponseSizeGuardTest {
    @Test fun `separate chunks share a finite response budget`() {
        val guard = ResponseSizeGuard(KsenaxModelContextBudget.fromRuntime(KsenaxModelRuntimeConfig(1)))
        guard.add("ab")
        guard.add("cde")
        assertThrows(IllegalArgumentException::class.java) { guard.add("f") }
    }

    @Test fun `split surrogate pairs cannot bypass the response bound`() {
        val guard = ResponseSizeGuard(KsenaxModelContextBudget.fromRuntime(KsenaxModelRuntimeConfig(1)))
        guard.add("\uD83D")
        guard.add("\uDE00")
        guard.add("\uD83D")
        guard.add("\uDE00")
        assertThrows(IllegalArgumentException::class.java) { guard.add("\uD83D\uDE00") }
    }

    @Test fun `unbuffered channel snapshots are bounded individually without cumulative double counting`() {
        val guard = ResponseSizeGuard(KsenaxModelContextBudget.fromRuntime(KsenaxModelRuntimeConfig(1)))
        repeat(10) { guard.checkUnbuffered("12345") }
        guard.add("12345")
        assertThrows(IllegalArgumentException::class.java) { guard.checkUnbuffered("123456") }
    }
}
