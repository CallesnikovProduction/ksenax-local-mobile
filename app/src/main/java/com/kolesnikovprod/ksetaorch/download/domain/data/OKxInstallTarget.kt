package com.kolesnikovprod.ksetaorch.download.domain.data

/**
 * **Определяет поддерживаемые цели установки локальных моделей.**
 *
 * Содержит стабильный идентификатор, отображаемое имя
 * и директорию хранения для каждой модели.
 *
 * @property id стабильный идентификатор цели установки.
 * @property displayName отображаемое название модели.
 * @property storageDirectoryName имя директории хранения.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
enum class OKxInstallTarget(
    val id: String,
    val displayName: String,
    val storageDirectoryName: String,
) {

    /** Основная локальная языковая модель агента. */
    GEMMA_4_E2B(
        id = "gemma-4-e2b",
        displayName = "Gemma 4 E2B",
        storageDirectoryName = "gemma-4-e2b",
    ),

    /** Специализированная модель выбора Android-действий. */
    FUNCTION_GEMMA_270M(
        id = "functiongemma-270m",
        displayName = "FunctionGemma 270M Mobile Actions",
        storageDirectoryName = "functiongemma-270m",
    ),

    /** Компактная русскоязычная модель офлайн-распознавания речи. */
    VOSK_RU_SMALL(
        id = "vosk-ru-small",
        displayName = "Vosk Russian Small",
        storageDirectoryName = "vosk",
    ),
}
