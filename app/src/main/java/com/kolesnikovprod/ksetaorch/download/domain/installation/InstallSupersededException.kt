package com.kolesnikovprod.ksetaorch.download.domain.installation

/**
 * **Сигнализирует о замещении текущей задачи установки.**
 *
 * Отличает потерю владения задачей от отмены наблюдающей корутины.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal class InstallSupersededException :
    kotlinx.coroutines.CancellationException("Install task superseded")
