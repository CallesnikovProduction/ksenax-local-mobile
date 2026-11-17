package com.kolesnikovprod.ksetaorch.ui.viewmodels.chat.agentic

import com.kolesnikovprod.ksetaorch.communication.tools.contracts.KsenaxToolResult
import com.kolesnikovprod.ksetaorch.communication.work.turn.KsenaxAgentTurnResult
import com.kolesnikovprod.ksetaorch.communication.work.turn.KsenaxAgentTurnStage

internal object KsenaxAgentTurnPresenter {

    fun stageText(stage: KsenaxAgentTurnStage): String = when (stage) {
        KsenaxAgentTurnStage.RequestReceived -> "Получаю твой запрос."
        KsenaxAgentTurnStage.Routing -> "Определяю маршрут через FunctionGemma."
        KsenaxAgentTurnStage.Planning -> "Планирую действия."
        KsenaxAgentTurnStage.CompilingAction -> "Готовлю короткий FunctionGemma-вызов."
        is KsenaxAgentTurnStage.ExecutingTools -> {
            when (stage.calls.firstOrNull()?.name) {
                "create_or_edit_markdown_note",
                "obsidian_note_write",
                "obsidian_note_append_analysis" ->
                    "Сохраняю заметку в рабочей директории."
                "torch_tool", "torch_on", "torch_off", "torch_toggle" -> "Переключаю фонарик."
                "alarm_tool",
                "alarm_at_time",
                "alarm_after_hours",
                "alarm_after_minutes",
                "alarm_at_date_time" -> "Создаю будильник."
                "alarm_clear_all" -> "Отключаю системные будильники."
                "calendar_event_tool", "calendar_event_create" -> "Открываю календарь для сохранения события."
                else -> "Выполняю действие."
            }
        }
    }

    fun resultText(result: KsenaxAgentTurnResult): String = when (result) {
        is KsenaxAgentTurnResult.Clarification -> result.question
        is KsenaxAgentTurnResult.Refusal -> result.message
        is KsenaxAgentTurnResult.ModelFailure ->
            "Не удалось обработать запрос: ${result.reason}"

        is KsenaxAgentTurnResult.ToolExecution -> {
            val lines = buildList {
                result.toolResult.executed.forEach { toolResult ->
                    add(
                        when (toolResult) {
                            is KsenaxToolResult.Success -> toolResult.message.ifBlank { "Инструмент завершил вызов." }
                            is KsenaxToolResult.Failure ->
                                "Не удалось выполнить действие: ${toolResult.reason}"
                        },
                    )
                }
                result.toolResult.denied.forEach { denied ->
                    add("Действие отклонено: ${denied.reason}")
                }
                result.toolResult.pendingConfirmation.forEach { pending ->
                    add("Действие не выполнено: ${pending.reason} Подтверждение в этом интерфейсе пока недоступно.")
                }
                result.terminationReason?.let { add(it) }
            }
            lines.joinToString(separator = "\n").ifBlank { "Действие завершено." }
        }
    }
}
