package com.kolesnikovprod.ksetaorch.communication.model.internal.litert

import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelContextBudget

/** Ограничивает суммарный текст и arguments, не считая байты токенами.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
internal class ResponseSizeGuard(private val budget: KsenaxModelContextBudget) {
    private var conservativeBytes: Long = 0

    fun checkUnbuffered(text: String) {
        budget.requireResponse(text.length.toLong() * 3L)
    }

    fun add(text: String) {
        // До трёх UTF-8 байт на UTF-16 code unit. Верхняя оценка сохраняется
        // даже когда surrogate pair разделена между streaming chunks.
        val next = conservativeBytes + text.length.toLong() * 3L
        budget.requireResponse(next)
        conservativeBytes = next
    }
}
