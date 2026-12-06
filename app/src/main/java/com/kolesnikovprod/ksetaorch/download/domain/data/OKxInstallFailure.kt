package com.kolesnikovprod.ksetaorch.download.domain.data

/**
 * **Определяет причину неудачной установки модели.**
 *
 * Представляет ошибку без раскрытия URL и учётных данных.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
enum class OKxInstallFailure {
    NETWORK,
    NOT_FOUND,
    AUTHORIZATION,
    RATE_LIMITED,
    SERVER,
    INSUFFICIENT_STORAGE,
    STORAGE,
    INTEGRITY,
    MISSING_TASK,
    SOURCE_CHANGED,
    UNKNOWN;

    /**
     * Показывает, допускает ли ошибка автоматический повтор.
     *
     * Повтор разрешён только для временных сетевых и серверных ошибок.
     *
     * @since 0.4
     */
    val isRetryable: Boolean
        get() = this == NETWORK ||
                this == RATE_LIMITED ||
                this == SERVER
}
