package com.kolesnikovprod.ksetaorch.storage.chat.domain

import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredChat
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredMessage
import kotlinx.coroutines.flow.Flow

/**
 * Контракт постоянного хранилища чатов.
 *
 * Доменный слой не знает, используется ли Room, файл или другая реализация.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
interface OKxChatRepository {

    /**
     * Реактивный список всех сохранённых чатов.
     *
     * @since 0.2
     */
    val chats: Flow<List<OKxStoredChat>>

    /**
     * Наблюдает за одним чатом или возвращает `null`, если он не найден.
     *
     * @since 0.2
     */
    fun observeChat(chatId: Long): Flow<OKxStoredChat?>

    /**
     * Создаёт новый чат или сохраняет полное состояние существующего.
     *
     * @return постоянный идентификатор сохранённого чата.
     *
     * @since 0.2
     */
    suspend fun saveChat(chat: OKxStoredChat): Long

    /**
     * Добавляет сообщение в конец существующего чата.
     * // todo: контракт недостаточно точно описывает поведение при ошибках. Что, если chatId не существует?
     * @return постоянный идентификатор сохранённого сообщения.
     *
     * @since 0.2
     */
    suspend fun appendMessage(chatId: Long, message: OKxStoredMessage): Long

    /**
     * Переименовывает существующий чат без перезаписи его сообщений.
     * // todo: тут тоже непонятно, если чат найден, операция должна выбрасывать исключения, возвращать false или молча завершаться? Разрули этот вопрос
     * @since 0.2
     */
    suspend fun renameChat(
        chatId: Long,
        title: String,
        updatedAtEpochMillis: Long,
    )

    /**
     * Удаляет чат и принадлежащую ему историю сообщений.
     *
     * @since 0.2
     */
    suspend fun deleteChat(chatId: Long)
}
