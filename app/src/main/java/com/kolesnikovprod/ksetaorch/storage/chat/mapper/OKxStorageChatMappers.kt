package com.kolesnikovprod.ksetaorch.storage.chat.mapper

import com.kolesnikovprod.ksetaorch.storage.chat.data.local.entity.OKxChatEntity
import com.kolesnikovprod.ksetaorch.storage.chat.data.local.entity.OKxChatWithMessages
import com.kolesnikovprod.ksetaorch.storage.chat.data.local.entity.OKxMessageEntity
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredChat
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredMessage

// Доменный чат -> Room-сущность
internal fun OKxStoredChat.toEntity(): OKxChatEntity {
    return OKxChatEntity(
        id                   = id,
        mode                 = mode,
        title                = title,
        workspaceTreeUri     = workspaceTreeUri,
        workspaceDisplayPath = workspaceDisplayPath,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )
}

// Доменное сообщение -> Room-сущность
internal fun OKxStoredMessage.toEntity(
    chatId  : Long,
    position: Long,
): OKxMessageEntity {
    return OKxMessageEntity(
        id                       = id,
        chatId                   = chatId,
        role                     = role,
        text                     = text,
        position                 = position,
        createdAtEpochMillis     = createdAtEpochMillis,
        generationDurationMillis = generationDurationMillis,
        isFinalAgenticStep       = isFinalAgenticStep,
    )
}

// Room-сущность -> доменный чат
internal fun OKxChatWithMessages.toDomain(): OKxStoredChat {
    return OKxStoredChat(
        id                   = chat.id,
        mode                 = chat.mode,
        title                = chat.title,
        workspaceTreeUri     = chat.workspaceTreeUri,
        workspaceDisplayPath = chat.workspaceDisplayPath,
        messages             = messages
            .sortedBy(
                OKxMessageEntity::position
            )
            .map(
                OKxMessageEntity::toDomain
            ),
        createdAtEpochMillis = chat.createdAtEpochMillis,
        updatedAtEpochMillis = chat.updatedAtEpochMillis,
    )
}

// Room-сущность -> доменное сообщение
internal fun OKxMessageEntity.toDomain(): OKxStoredMessage {
    return OKxStoredMessage(
        id                       = id,
        role                     = role,
        text                     = text,
        createdAtEpochMillis     = createdAtEpochMillis,
        generationDurationMillis = generationDurationMillis,
        isFinalAgenticStep       = isFinalAgenticStep,
    )
}