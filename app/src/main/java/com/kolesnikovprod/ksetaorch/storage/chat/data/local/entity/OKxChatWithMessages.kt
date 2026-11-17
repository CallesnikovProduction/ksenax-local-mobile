package com.kolesnikovprod.ksetaorch.storage.chat.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

/**
 * Составная модель чтения чата и принадлежащих ему сообщений.
 *
 * `@Embedded` отображает строку `chats` в [chat],
 * `@Relation` загружает сообщения по `chats.id = chat_messages.chat_id`.
 *
 * Порядок [messages] не гарантирован: сортировка по `position`
 * выполняется при преобразовании в domain-модель.
 *
 * Не является самостоятельной таблицей Room.
 *
 * @author Stephan Kolesnikov
 */
data class OKxChatWithMessages(
    @Embedded
    val chat: OKxChatEntity,

    @Relation(
        parentColumn = "id",
        entityColumn = "chat_id",
    )
    val messages: List<OKxMessageEntity>,
)
