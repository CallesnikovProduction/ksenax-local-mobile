package com.kolesnikovprod.ksetaorch.storage.chat.domain.model

/**
 * Сохранённое сообщение диалога, независимое от Room и UI.
 *
 * Идентификатор `0L` обозначает новое сообщение.
 * Порядок определяется позицией в [OKxStoredChat.messages].
 *
 * @property role роль сообщения в диалоге.
 * @property text текстовое содержимое.
 * @property createdAtEpochMillis время создания, Unix epoch milliseconds.
 * @property generationDurationMillis длительность генерации в миллисекундах;
 * `null`, если измерение отсутствует или неприменимо.
 * @property isFinalAgenticStep признак финального ответа агентного сценария.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 * @see OKxMessageRole
 */
data class OKxStoredMessage(
    val id:                       Long    = 0L,
    val role:                     OKxMessageRole,
    val text:                     String,
    val createdAtEpochMillis:     Long,
    val generationDurationMillis: Long?   = null,
    val isFinalAgenticStep:       Boolean = false,
)

/**
 * Роль сообщения в сохранённой истории.
 *
 * Значения сохраняются в Room по имени enum-константы, поэтому их
 * переименование требует миграции уже записанных данных.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
enum class OKxMessageRole {
    /** Запрос пользователя. */
    User,

    /** Ответ языковой модели. */
    Assistant,

    /** Системная инструкция или служебный контекст модели. */
    System,

    /** Результат выполнения инструмента. */
    Tool,
}
