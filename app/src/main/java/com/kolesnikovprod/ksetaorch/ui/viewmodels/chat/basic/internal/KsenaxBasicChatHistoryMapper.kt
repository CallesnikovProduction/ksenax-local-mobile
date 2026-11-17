package com.kolesnikovprod.ksetaorch.ui.viewmodels.chat.basic.internal

import com.kolesnikovprod.ksetaorch.communication.orchestration.basechat.KsenaxBasicChatHistoryMessage
import com.kolesnikovprod.ksetaorch.communication.orchestration.basechat.KsenaxBasicChatRole
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxMessageRole
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredMessage

internal fun List<OKxStoredMessage>.toCoordinatorHistory():
        List<KsenaxBasicChatHistoryMessage> {
    return mapNotNull { message ->
        when (message.role) {
            OKxMessageRole.User      -> KsenaxBasicChatHistoryMessage(
                role = KsenaxBasicChatRole.User,
                text = message.text,
            )

            OKxMessageRole.Assistant -> KsenaxBasicChatHistoryMessage(
                role = KsenaxBasicChatRole.Assistant,
                text = message.text,
            )

            OKxMessageRole.System,
            OKxMessageRole.Tool      -> null
        }
    }
}