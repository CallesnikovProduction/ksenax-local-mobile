package com.kolesnikovprod.ksetaorch.ui.main.model

import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxMessageRole
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredChat
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredChatMode

internal fun OKxStoredChat.toPresentationChat(): KsenaxChat {
    return KsenaxChat(
        id       = id,
        mode     = when (mode) {
            OKxStoredChatMode.Basic   -> ChatMode.Basic
            OKxStoredChatMode.Agentic -> ChatMode.Agentic
        },
        title    = title,
        messages = messages.map { message ->
            KsenaxMessage(
                text                     = message.text,
                isUser                   = message.role == OKxMessageRole.User,
                generationDurationMillis = message.generationDurationMillis,
                isFinalAgenticStep       = message.isFinalAgenticStep,
            )
        },
    )
}
