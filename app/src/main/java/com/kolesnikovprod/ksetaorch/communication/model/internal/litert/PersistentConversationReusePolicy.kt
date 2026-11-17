package com.kolesnikovprod.ksetaorch.communication.model.internal.litert

import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelRequest

/** Снимок контекста заменяет KV даже при неизменной системной инструкции.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
internal object PersistentConversationReusePolicy {
    fun canReuse(hasConversation: Boolean, activeInstruction: String?, request: KsenaxModelRequest): Boolean =
        hasConversation && !request.replacePersistentContext && activeInstruction == request.systemInstruction
}
