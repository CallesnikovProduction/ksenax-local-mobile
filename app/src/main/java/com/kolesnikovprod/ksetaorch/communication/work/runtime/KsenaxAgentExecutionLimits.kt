package com.kolesnikovprod.ksetaorch.communication.work.runtime

/** Ограничивает один запрос; лимиты не разрешают повтор побочного эффекта.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
data class KsenaxAgentExecutionLimits(
    val maxUserInputBytes: Int = 16_384,
    val maxPlanSteps: Int = 32,
    val maxModelCalls: Int = 36,
    val maxToolCalls: Int = 32,
    val maxObservationBytes: Int = 16_384,
    val turnTimeoutMillis: Long = 240_000,
    val modelTimeoutMillis: Long = 180_000,
    val toolTimeoutMillis: Long = 30_000,
) {
    init {
        require(maxUserInputBytes > 0 && maxPlanSteps > 0 && maxModelCalls > 0 && maxToolCalls > 0 && maxObservationBytes > 0)
        require(turnTimeoutMillis > 0 && modelTimeoutMillis > 0 && toolTimeoutMillis > 0)
    }
}
