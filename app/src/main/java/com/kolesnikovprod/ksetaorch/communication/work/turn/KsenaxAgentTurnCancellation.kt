package com.kolesnikovprod.ksetaorch.communication.work.turn

import kotlinx.coroutines.CancellationException

/** Отмена с уже наблюдёнными результатами; не означает откат или право на повтор.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
class KsenaxAgentTurnCancellation(
    val partialResult: KsenaxAgentTurnResult.ToolExecution,
    cause: CancellationException,
) : CancellationException("Запрос остановлен; выполненные действия не отменены.") {
    init { initCause(cause) }
}
