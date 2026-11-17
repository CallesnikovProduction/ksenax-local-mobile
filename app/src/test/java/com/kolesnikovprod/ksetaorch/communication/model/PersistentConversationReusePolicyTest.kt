package com.kolesnikovprod.ksetaorch.communication.model

import com.kolesnikovprod.ksetaorch.communication.model.internal.litert.PersistentConversationReusePolicy
import org.junit.Assert.*
import org.junit.Test

/** Проверяет допуск reuse независимо от native inference.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
class PersistentConversationReusePolicyTest {
    private fun request(snapshot: Boolean = false) =
        KsenaxModelRequest("next", "same role", KsenaxModelTaskProfile.CHAT, replacePersistentContext = snapshot)

    @Test fun `ordinary persistent request can reuse matching conversation`() {
        assertTrue(PersistentConversationReusePolicy.canReuse(true, "same role", request()))
    }

    @Test fun `bounded snapshot without history never inherits previous KV`() {
        assertFalse(PersistentConversationReusePolicy.canReuse(true, "same role", request(snapshot = true)))
    }

    @Test fun `different system instruction invalidates persistent context`() {
        assertFalse(PersistentConversationReusePolicy.canReuse(true, "old role", request()))
    }

    @Test fun `missing conversation is never reusable`() {
        assertFalse(PersistentConversationReusePolicy.canReuse(false, null, request()))
    }
}
