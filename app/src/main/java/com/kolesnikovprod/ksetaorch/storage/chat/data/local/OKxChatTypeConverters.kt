package com.kolesnikovprod.ksetaorch.storage.chat.data.local

import androidx.room.TypeConverter
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxMessageRole
import com.kolesnikovprod.ksetaorch.storage.chat.domain.model.OKxStoredChatMode

/**
 * Преобразует enum-значения chat domain в строки SQLite и обратно.
 *
 * Room вызывает эти методы при чтении и записи полей, тип которых SQLite не
 * умеет хранить напрямую.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
class OKxChatTypeConverters {

    /**
     * Сохраняет режим чата по имени enum-константы.
     *
     * @since 0.2
     */
    @TypeConverter fun chatModeToString(
        mode: OKxStoredChatMode
    ): String = mode.name

    /**
     * Восстанавливает режим чата из сохранённого имени enum-константы.
     *
     * @since 0.2
     */
    @TypeConverter fun stringToChatMode(
        value: String
    ): OKxStoredChatMode = enumValueOf(value)

    /**
     * Сохраняет роль сообщения по имени enum-константы.
     *
     * @since 0.2
     */
    @TypeConverter fun messageRoleToString(
        role: OKxMessageRole
    ): String = role.name

    /**
     * Восстанавливает роль сообщения из сохранённого имени enum-константы.
     *
     * @since 0.2
     */
    @TypeConverter fun stringToMessageRole(
        value: String
    ): OKxMessageRole = enumValueOf(value)
}
