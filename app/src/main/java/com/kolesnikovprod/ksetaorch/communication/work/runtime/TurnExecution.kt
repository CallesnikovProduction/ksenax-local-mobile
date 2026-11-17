package com.kolesnikovprod.ksetaorch.communication.work.runtime

import com.kolesnikovprod.ksetaorch.communication.tools.contracts.*
import com.kolesnikovprod.ksetaorch.communication.tools.driver.*
import com.kolesnikovprod.ksetaorch.communication.work.planning.KsenaxWorkPlan
import com.kolesnikovprod.ksetaorch.communication.work.turn.KsenaxAgentTurnResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

/** Бюджет и журнал одного запроса; не сохраняет полномочия и не возобновляет действия.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
internal class TurnExecution(private val limits: KsenaxAgentExecutionLimits) {
    var plan: KsenaxWorkPlan.ActionPlan? = null
    val calls = mutableListOf<KsenaxToolCall>()
    val executed = mutableListOf<KsenaxToolResult>()
    val denied = mutableListOf<KsenaxDeniedToolCall>()
    val pending = mutableListOf<KsenaxPendingToolCall>()
    private val startedIds = mutableSetOf<String>()
    private var modelCalls = 0
    val modelCallCount: Int get() = modelCalls
    val startedActionCount: Int get() = startedIds.size

    val hasStartedActions: Boolean get() = startedIds.isNotEmpty()

    suspend fun <T : Any> model(block: suspend () -> T): T {
        currentCoroutineContext().ensureActive()
        check(modelCalls < limits.maxModelCalls) { "Исчерпан лимит обращений к модели." }
        modelCalls++
        return withTimeoutOrNull(limits.modelTimeoutMillis) { block() }
            ?: throw IllegalStateException("Истекло время обращения к модели.")
    }

    fun checkPlan(size: Int) {
        require(size <= limits.maxPlanSteps && size <= limits.maxToolCalls) { "План превышает лимит действий." }
        require(size <= limits.maxModelCalls - modelCalls) { "Недостаточно модельных вызовов для проверки всего плана." }
    }

    fun start(call: KsenaxToolCall) {
        check(startedIds.size < limits.maxToolCalls) { "Исчерпан лимит исполнения инструментов." }
        check(startedIds.add(call.id)) { "Повторное исполнение одного вызова запрещено." }
    }

    fun result(reason: String? = null) = KsenaxAgentTurnResult.ToolExecution(
        calls.toList(), KsenaxToolOrchestrationResult(executed.toList() + unknownResults(), denied.toList(), pending.toList()), plan, reason,
    )

    private fun unknownResults(): List<KsenaxToolResult> = calls.filter { call ->
        call.id in startedIds && executed.none { it.callId == call.id }
    }.map { call ->
        KsenaxToolResult.Failure(call.id, call.name,
            "Исполнение прервано; результат Android-действия неизвестен. Автоматического повтора нет.", "EXECUTION_OUTCOME_UNKNOWN")
    }
}
