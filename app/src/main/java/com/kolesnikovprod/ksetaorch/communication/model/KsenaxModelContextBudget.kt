package com.kolesnikovprod.ksetaorch.communication.model

/**
 * Ограничивает размер контекста и буферов без предположения о наличии tokenizer API.
 *
 * LiteRT-LM 0.13.1 не предоставляет подсчёт входных токенов до inference.
 * [conservativeInputBytes] — строгий прикладной предел UTF-8 для отбора истории,
 * а не точный token count. Его нельзя применять к полному каталогу FG: native
 * serialization имеет собственный overhead, а байты не равны токенам.
 * [maxInputPayloadBytes] и [maxResponseBytes] защищают память, не заменяя KV-limit.
 * Служебные токены и размер SDK serialization здесь не измеряются.
 *
 * @author Stephan Kolesnikov
 * @since 0.4
 */
class KsenaxModelContextBudget private constructor(val contextTokens: Int) {
    // Резерв при отборе контекста; не является native decode-limit.
    val generationReserveTokens: Int = minOf(512, maxOf(1, contextTokens / 4))

    // Запас на delimiters и расхождение консервативного подсчёта.
    val templateReserveTokens: Int = minOf(128, maxOf(1, contextTokens / 8))

    val conservativeInputBytes: Int =
        (contextTokens - generationReserveTokens - templateReserveTokens).coerceAtLeast(0)

    val maxInputPayloadBytes: Int = minOf(1_048_576L, contextTokens.toLong() * 16L + 4_096L).toInt()
    val maxResponseBytes: Int = minOf(262_144L, contextTokens.toLong() * 16L).toInt()

    fun requireConservativeInput(bytes: Long) {
        require(bytes in 0..conservativeInputBytes.toLong()) {
            "Запрос не помещается в доступный контекст модели. Сократи сообщение или увеличь окно контекста."
        }
    }

    fun requireInputPayload(bytes: Long) {
        require(bytes in 0..maxInputPayloadBytes.toLong()) { "Model input payload exceeds its memory budget." }
    }

    fun requireResponse(bytes: Long) {
        require(bytes in 0..maxResponseBytes.toLong()) { "Model response exceeds its memory budget." }
    }

    companion object {
        // Неизвестный metadata-limit не считается разрешением неограниченного контекста.
        fun fromRuntime(config: KsenaxModelRuntimeConfig): KsenaxModelContextBudget =
            KsenaxModelContextBudget(config.maxContextTokens ?: 1_024)
    }
}
