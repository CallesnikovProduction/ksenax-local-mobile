package com.kolesnikovprod.ksetaorch.storage.chat.data

import androidx.room.withTransaction
import com.kolesnikovprod.ksetaorch.storage.chat.data.local.OKxChatDatabase
import com.kolesnikovprod.ksetaorch.storage.chat.data.local.entity.OKxChatWithMessages
import com.kolesnikovprod.ksetaorch.storage.chat.domain.OKxChatRepository
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredChat
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredMessage
import com.kolesnikovprod.ksetaorch.storage.chat.mapper.toEntity
import com.kolesnikovprod.ksetaorch.storage.chat.mapper.toDomain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-реализация доменного контракта постоянного хранилища чатов.
 *
 * Репозиторий изолирует остальное приложение от entity-моделей и SQL:
 * преобразует данные между Room и domain, сортирует сообщения по позиции и
 * объединяет составные записи в транзакции.
 *
 * @property database база, через которую выполняются запросы и транзакции.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
class RoomOKxChatRepository(
    private val database: OKxChatDatabase,
) : OKxChatRepository {

    private val chatDao = database.chatDao()

    /**
     * Реактивный (асинхронный) список сохранённых чатов с их сообщениями.
     * Подписчик получает не только один чат, а последовательность с обновлением списка.
     * @since 0.2
     */
    override val chats: Flow<List<OKxStoredChat>> =
        // Первый map (kotlinx.coroutines.flow) - преобразует каждое значение
        chatDao.observeChats().map { storedChats ->
            // List.map для преобразования каждого элемента списка
            storedChats.map(OKxChatWithMessages::toDomain)
        }

    /**
     * Наблюдение за одним чатом по его локальному идентификатору и чтение его.
     * @since 0.2
     */
    override fun observeChat(chatId: Long): Flow<OKxStoredChat?> {
        return chatDao.observeChat(chatId).map { storedChat ->
            storedChat?.toDomain()
        }
    }

    /**
     * Атомарно (через транзакционную границу) создаё
     * или обновляет чат и полностью заменяет его сообщения.
     *
     * @return идентификатор сохранённого чата (`chatId`).
     *
     * @since 0.2
     */
    override suspend fun saveChat(chat: OKxStoredChat): Long {
        // Начало транзакции...
        return database.withTransaction {
            val chatEntity = chat.toEntity()
            val chatId = if (chat.id == 0L) {
                chatDao.insertChat(chatEntity)
            } else {
                val updatedRows = chatDao.updateChat(chatEntity)
                if (updatedRows == 0) chatDao.insertChat(chatEntity) else chat.id
            }

            // TODO: проверь, вообще здесь это проблема? Удаляются все сообщения и встают под новыми id
            //  Тут же если и будет гонка, то потенциально может случиться ситуация: корутина А сохранила
            //  5 сообщений, а корутина B добавила 6-ую. Исправлять нужно этот недуг? Сообщение не исчезнет?
            chatDao.deleteMessages(chatId)
            chatDao.insertMessages(
                // Вызов
                chat.messages.mapIndexed { index, message ->
                    message.toEntity(
                        chatId   = chatId,
                        position = index.toLong(),
                    )
                },
            )

            chatId
        }
    }

    /**
     * Атомарно (через транзакционную границу) добавляет сообщение в конец истории
     * и обновляет время чата.
     *
     * @return идентификатор вставленного сообщения (`chatId`).
     * @since 0.2
     */
    override suspend fun appendMessage(
        chatId : Long,
        message: OKxStoredMessage,
    ): Long {
        // todo: архитектурный вопрос: в методе отсутствует явная проверка существования chatId,
        //  Всё ли тут норм?

        // Начало транзакции...
        return database.withTransaction {
            val position = chatDao.nextMessagePosition(chatId) // позиция отдельная от timestamp
            val messageId = chatDao.insertMessage(
                message.toEntity(chatId, position)
            )

            // todo: тут семантически САМ реши, что означает updatedAtEpochMillis
            chatDao.updateChatTimestamp(
                chatId,
                updatedAtEpochMillis = message.createdAtEpochMillis,
            )
            messageId
        }
    }

    /**
     * Переименовывает чат отдельным SQL update, сохраняя историю и message ID.
     * @since 0.2
     */
    override suspend fun renameChat(
        chatId              : Long,
        title               : String,
        updatedAtEpochMillis: Long,
    ) {
        chatDao.renameChat(
            chatId               = chatId,
            title                = title,
            updatedAtEpochMillis = updatedAtEpochMillis,
        )
    }

    /**
     * Удаляет чат вместе с сообщениями благодаря внешнему ключу `CASCADE`.
     * @since 0.2
     */
    override suspend fun deleteChat(chatId: Long) {
        chatDao.deleteChat(chatId)
    }
}
