package com.kolesnikovprod.ksetaorch.storage.chat.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.kolesnikovprod.ksetaorch.storage.chat.data.local.entity.OKxChatEntity
import com.kolesnikovprod.ksetaorch.storage.chat.data.local.entity.OKxChatWithMessages
import com.kolesnikovprod.ksetaorch.storage.chat.data.local.entity.OKxMessageEntity
import kotlinx.coroutines.flow.Flow

/**
 * SQL-интерфейс Room для таблиц чатов и сообщений.
 *
 * Room генерирует реализацию этого интерфейса на этапе сборки. Аннотированные
 * методы здесь играют роль типизированных запросов: параметры Kotlin
 * подставляются в SQL, а результаты преобразуются в entity-классы и [Flow].
 *
 * Составные операции, которым нужна атомарность, собираются в транзакции на
 * уровне [RoomOKxChatRepository][com.kolesnikovprod.ksetaorch.storage.chat.data.RoomOKxChatRepository].
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
@Dao
interface OKxChatDao {

    /**
     * Наблюдает за всеми чатами с сообщениями, начиная с недавно изменённых.
     * // todo Я подставил id DESC, всё же норм, по идее это SQL-запрос, и тут уже не будет проблем?
     * @since 0.2
     */
    @Transaction
    @Query(
        """
            select * from chats
            order by updated_at_epoch_millis desc, id desc
        """
    )
    fun observeChats(): Flow<List<OKxChatWithMessages>>

    /**
     * Наблюдает за одним чатом или возвращает `null`, если такой строки нет.
     * @param chatId аргумент, связывающийся с именованным SQL-параметром Room
     * @since 0.2
     */
    @Transaction
    @Query(
        """
            select * from chats
            where id = :chatId
            limit 1
        """
    )
    fun observeChat(chatId: Long): Flow<OKxChatWithMessages?>

    /**
     * Вставляет чат и возвращает его идентификатор.
     *
     * При вставке Room переносит поля [OKxChatEntity] в соответствующие колонки таблицы
     *
     * @since 0.2
     */
    @Insert
    suspend fun insertChat(chat: OKxChatEntity): Long

    /**
     * Вставляет одно сообщение и возвращает его идентификатор.
     *
     * @since 0.2
     */
    @Insert
    suspend fun insertMessage(message: OKxMessageEntity): Long

    /**
     * Вставляет список сообщений.
     *
     * @since 0.2
     */
    @Insert
    suspend fun insertMessages(messages: List<OKxMessageEntity>)

    /**
     * Обновляет чат по первичному ключу и возвращает число изменённых строк.
     * @return количество обновлённых строк;
     * `0` трактуется как «соответствующая запись не была обновлена»
     * @since 0.2
     */
    @Update
    suspend fun updateChat(chat: OKxChatEntity): Int

    /**
     * Меняет только заголовок и время обновления, не затрагивая сообщения.
     * // todo: я сделал теперь по API Int, нормально же? Есть варик прикрутить эту логику, или излишне?
     * @since 0.2
     */
    @Query(
        """
            update chats
            set title = :title,
                updated_at_epoch_millis = :updatedAtEpochMillis
            where id = :chatId
        """
    )
    suspend fun renameChat(
        chatId              : Long,
        title               : String,
        updatedAtEpochMillis: Long,
    )

    /**
     * Удаляет чат; связанные сообщения удаляются внешним ключом `CASCADE`.
     * @since 0.2
     */
    @Query(
        """
            delete from chats
            where id = :chatId
        """
    )
    suspend fun deleteChat(chatId: Long): Int

    /**
     * Удаляет все сообщения чата перед полной заменой его истории.
     *
     * @since 0.2
     */
    @Query(
        """
            delete from chat_messages
            where chat_id = :chatId
        """
    )
    suspend fun deleteMessages(chatId: Long)

    /**
     * Вычисляет следующую свободную позицию в истории указанного чата.
     *
     * Для пустой истории возвращает `0`.
     *
     * @since 0.2
     */
    @Query(
        """
            select COALESCE(MAX(position), -1) + 1
            from chat_messages
            where chat_id = :chatId
        """
    )
    suspend fun nextMessagePosition(chatId: Long): Long

    /**
     * Обновляет время последнего изменения чата после добавления сообщения.
     *
     * @since 0.2
     */
    @Query(
        """
            update chats
            set updated_at_epoch_millis = :updatedAtEpochMillis
            where id = :chatId
        """
    )
    suspend fun updateChatTimestamp(
        chatId              : Long,
        updatedAtEpochMillis: Long
    )
}
