package com.kolesnikovprod.ksetaorch.communication.tools.builtin.flashlight

import android.content.Context
import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxRawToolArgumentsObject
import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolCall
import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolExecutor
import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Исполнитель коротких FunctionGemma-вызовов `torch_on{}`, `torch_off{}` и
 * `torch_toggle{}`.
 *
 * Новый протокол не передаёт boolean-аргумент: направление действия уже
 * находится в имени функции. Android-операция пока делегируется проверенному
 * [FlashlightToolExecutor], чтобы тест one-shot prompt-а не создавал вторую
 * реализацию CameraManager, permission checks и обработки ошибок.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
class TorchExecutor internal constructor(
    private val flashlightToolExecutor: KsenaxToolExecutor,
    private val readTorchState: suspend () -> Boolean?,
) : KsenaxToolExecutor {

    constructor(context: Context) : this(FlashlightToolExecutor(context))

    private constructor(executor: FlashlightToolExecutor) : this(executor, executor::currentTorchEnabled)

    override suspend fun execute(call: KsenaxToolCall): KsenaxToolResult = hardwareMutex.withLock {
        val hasNoArguments = runCatching {
            (Json.parseToJsonElement(call.arguments.JSONtoString()) as? JsonObject)?.isEmpty() == true
        }.getOrDefault(false)
        if (!hasNoArguments) {
            return@withLock KsenaxToolResult.Failure(
                callId    = call.id,
                toolName  = call.name,
                reason    = "One-shot torch functions accept only an empty arguments object.",
                errorCode = "INVALID_ARGUMENTS",
            )
        }

        val enabled = when (call.name) {
            TorchToolOneShot.On.codeName  -> true
            TorchToolOneShot.Off.codeName -> false
            TorchToolOneShot.Toggle.codeName -> {
                val currentState = readTorchState()
                    ?: return@withLock KsenaxToolResult.Failure(
                        callId = call.id,
                        toolName = call.name,
                        reason = "Не удалось определить текущее состояние фонарика. Укажи включение или выключение явно.",
                        errorCode = "TORCH_STATE_UNAVAILABLE",
                    )
                !currentState
            }
            else                         -> {
                return@withLock KsenaxToolResult.Failure(
                    callId    = call.id,
                    toolName  = call.name,
                    reason    = "TorchExecutor cannot execute tool: ${call.name}.",
                    errorCode = "INVALID_TOOL",
                )
            }
        }

        val legacyCall = call.copy(
            name      = FlashlightToolExecutor.TOOL_NAME,
            arguments = KsenaxRawToolArgumentsObject(
                if (enabled) """{"enabled":true}""" else """{"enabled":false}"""
            ),
        )

        currentCoroutineContext().ensureActive()
        flashlightToolExecutor.execute(legacyCall).withToolName(call.name)
    }

    /**
     * Возвращает результат Android-операции под именем one-shot функции.
     *
     * Старый executor не знает о `torch_on`/`torch_off` и закономерно пишет в
     * result имя `torch_tool`. На внешней границе сохраняем имя исходного
     * FunctionGemma call-а, чтобы call/result оставались связаны.
     */
    private fun KsenaxToolResult.withToolName(toolName: String): KsenaxToolResult =
        when (this) {
            is KsenaxToolResult.Success -> copy(toolName = toolName)
            is KsenaxToolResult.Failure -> copy(toolName = toolName)
        }

    private companion object {
        // Несколько workspace-runtime используют один физический фонарик.
        private val hardwareMutex = Mutex()
    }
}
