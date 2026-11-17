package com.kolesnikovprod.ksetaorch.communication.tools.builtin.flashlight

import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxRawToolArgumentsObject
import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolCall
import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolExecutor
import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolResult
import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolRiskLevel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Проверяет реальное основание инверсии без Android-оборудования.
 * Качество FG и CameraManager на телефоне этими тестами не подтверждается.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TorchExecutorTest {
    @Test fun `toggle reads current hardware state instead of assuming initial off`() = runTest {
        var state = true
        val hardware = RecordingExecutor { state = it }
        val executor = TorchExecutor(hardware) { state }
        assertTrue(executor.execute(call("torch_toggle")) is KsenaxToolResult.Success)
        assertEquals(listOf(false), hardware.requests)

        // Системная шторка изменила состояние вне нашего executor-а.
        state = true
        executor.execute(call("torch_toggle"))
        assertEquals(listOf(false, false), hardware.requests)
    }

    @Test fun `unknown torch state never guesses a toggle direction`() = runTest {
        val hardware = RecordingExecutor { }
        val executor = TorchExecutor(hardware) { null }
        val result = executor.execute(call("torch_toggle")) as KsenaxToolResult.Failure
        assertEquals("TORCH_STATE_UNAVAILABLE", result.errorCode)
        assertTrue(hardware.requests.isEmpty())
    }

    @Test fun `explicit direction does not need a state observation`() = runTest {
        val hardware = RecordingExecutor { }
        val executor = TorchExecutor(hardware) { error("No state read for explicit direction") }
        executor.execute(call("torch_on"))
        executor.execute(call("torch_off"))
        assertEquals(listOf(true, false), hardware.requests)
    }

    @Test fun `read and write are serialized across executor instances`() = runTest {
        var state = true
        val hardware = RecordingExecutor { state = it }
        val first = TorchExecutor(hardware) { val observed = state; delay(1); observed }
        val second = TorchExecutor(hardware) { val observed = state; delay(1); observed }
        launch { first.execute(call("torch_toggle")) }
        launch { second.execute(call("torch_toggle")) }
        advanceUntilIdle()
        assertEquals(listOf(false, true), hardware.requests)
        assertTrue(state)
    }

    @Test fun `cancellation while observing state does not switch hardware`() = runTest {
        val hardware = RecordingExecutor { }
        val pending = CompletableDeferred<Boolean?>()
        val executor = TorchExecutor(hardware) { pending.await() }
        val job = launch { executor.execute(call("torch_toggle")) }
        runCurrent()
        job.cancel()
        pending.complete(false)
        advanceUntilIdle()
        assertTrue(job.isCancelled)
        assertTrue(hardware.requests.isEmpty())
    }

    private fun call(name: String) = KsenaxToolCall("test", name, KsenaxRawToolArgumentsObject("{}"), false, KsenaxToolRiskLevel.LOW)

    private class RecordingExecutor(private val onChange: (Boolean) -> Unit) : KsenaxToolExecutor {
        val requests = mutableListOf<Boolean>()
        override suspend fun execute(call: KsenaxToolCall): KsenaxToolResult {
            val enabled = Json.parseToJsonElement(call.arguments.JSONtoString()).jsonObject.getValue("enabled").jsonPrimitive.boolean
            requests += enabled
            onChange(enabled)
            return KsenaxToolResult.Success(call.id, call.name, "ok")
        }
    }
}
