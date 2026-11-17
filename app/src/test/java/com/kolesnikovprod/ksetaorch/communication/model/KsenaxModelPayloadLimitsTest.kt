package com.kolesnikovprod.ksetaorch.communication.model

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.collect
import org.junit.Assert.*
import org.junit.Test

/** Пределы входа проверяются до открытия отсутствующего model-файла.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
class KsenaxModelPayloadLimitsTest {
    private fun session() = LiteRtKsenaxModelSession(
        modelPath = "not-opened-for-rejected-input.litertlm",
        cacheDirPath = "not-created-for-rejected-input",
        audioBackend = null,
    )

    @Test fun `oversized stateless input fails before model initialization`() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                session().askStateless(KsenaxModelRequest("x".repeat(100_000), "role", KsenaxModelTaskProfile.ROUTER))
            }
        }
        assertTrue(failure.message.orEmpty().contains("memory budget"))
    }

    @Test fun `oversized function declaration fails before model initialization`() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                session().askFunctions(KsenaxModelFunctionRequest("request", listOf(
                    KsenaxModelFunctionDeclaration("action", "x".repeat(100_000)),
                )))
            }
        }
        assertTrue(failure.message.orEmpty().contains("memory budget"))
    }

    @Test fun `persistent replacement flag is rejected by stateless entry`() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                session().askStateless(KsenaxModelRequest("request", "role", KsenaxModelTaskProfile.ROUTER,
                    replacePersistentContext = true))
            }
        }
        assertTrue(failure.message.orEmpty().contains("only valid for CHAT"))
    }

    @Test fun `context shrink after flow creation rejects snapshot before model initialization`() = runBlocking {
        val session = session()
        session.configureRuntime(KsenaxModelRuntimeConfig(4_096))
        val pending = session.streamPersistent(KsenaxModelRequest("x".repeat(800), "role", KsenaxModelTaskProfile.CHAT,
            replacePersistentContext = true))
        session.configureRuntime(KsenaxModelRuntimeConfig(1_024))

        val failure = assertThrows(IllegalArgumentException::class.java) {
            runBlocking { pending.collect() }
        }
        assertTrue(failure.message.orEmpty().contains("доступный контекст"))
    }
}
