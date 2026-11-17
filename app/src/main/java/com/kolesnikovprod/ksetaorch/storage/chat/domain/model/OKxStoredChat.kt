package com.kolesnikovprod.ksetaorch.storage.chat.domain.model

/**
 * Доменное представление сохраняемого состояния диалога,
 * независимое от Room и UI
 * (иными словами, независимая от UI модель сохранённого диалога).
 *
 * Порядок сообщений определяется их порядком в [messages].
 * Идентификатор `0L` обозначает ещё не сохранённый чат.
 *
 * @property mode режим диалога: обычный или агентный.
 * @property title отображаемое название.
 * @property workspaceTreeUri SAF URI рабочей директории;
 * для Agentic-чата значение `null` означает стандартную рабочую директорию.
 * @property workspaceDisplayPath человекочитаемое имя рабочей директории.
 * @property messages упорядоченная история сообщений.
 * @property createdAtEpochMillis время создания (Unix epoch milliseconds).
 * @property updatedAtEpochMillis время последнего изменения (Unix epoch milliseconds).
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 * @see OKxStoredChatMode
 */
data class OKxStoredChat(
    val id:                   Long                   = 0L,
    val mode:                 OKxStoredChatMode,
    val title:                String,
    val workspaceTreeUri:     String?                = null,
    val workspaceDisplayPath: String?                = null,
    val messages:             List<OKxStoredMessage> = emptyList(),
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

/**
 * Режим сохранённого диалога.
 *
 * Значения сохраняются в Room по имени enum-константы, поэтому их
 * переименование требует миграции уже записанных данных.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
enum class OKxStoredChatMode {
    /** Обычный диалог с локальной языковой моделью. */
    Basic,

    /** Агентный диалог с оркестрацией инструментов. */
    Agentic,
}
