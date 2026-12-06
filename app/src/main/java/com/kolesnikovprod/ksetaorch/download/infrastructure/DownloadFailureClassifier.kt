package com.kolesnikovprod.ksetaorch.download.infrastructure

import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallFailure

/**
 * **Преобразует HTTP- и платформенные коды ошибок в причины отказа установки.**
 *
 * Изолирует внешние коды ошибок от доменной модели загрузки.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal object DownloadFailureClassifier {

    /**
     * Определяет доменную причину отказа по внешнему коду ошибки.
     *
     * Неизвестные коды и `null` преобразуются в [OKxInstallFailure.UNKNOWN].
     *
     * @param reason HTTP- или платформенный код ошибки.
     * @return классифицированная причина отказа установки.
     * @since 0.4
     */
    fun classify(
        reason: Int?
    ): OKxInstallFailure = when (reason) {
        -2
            -> OKxInstallFailure.SOURCE_CHANGED
        401, 403
            -> OKxInstallFailure.AUTHORIZATION
        404, 410
            -> OKxInstallFailure.NOT_FOUND
        429
            -> OKxInstallFailure.RATE_LIMITED
        in 500..599
            -> OKxInstallFailure.SERVER
        1006
            -> OKxInstallFailure.INSUFFICIENT_STORAGE
        1001, 1007
            -> OKxInstallFailure.STORAGE
        1004, 1008
            -> OKxInstallFailure.NETWORK
        else
             -> OKxInstallFailure.UNKNOWN
    }
}
