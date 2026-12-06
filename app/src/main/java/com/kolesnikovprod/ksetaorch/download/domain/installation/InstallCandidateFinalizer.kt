package com.kolesnikovprod.ksetaorch.download.domain.installation

import com.kolesnikovprod.ksetaorch.download.contracts.OKxModelInstallUseCase
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallFailure
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.domain.data.NO_DOWNLOAD_ID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * **Координирует подготовку, проверку и завершение установки модели.**
 *
 * Сериализует финализацию по целевому артефакту и предотвращает
 * завершение устаревших задач.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
internal class InstallCandidateFinalizer(
    private val installUseCase: OKxModelInstallUseCase,
) {

    /**
     * Выполняет финализацию с проверкой владельца задачи.
     *
     * Сообщает об этапах через [onEvent] и возвращает
     * итог установки, ошибки или замещения задачи.
     *
     * @since 0.3
     */
    suspend fun finalize(
        expectedDownloadId: Long? = null,
        onEvent: (InstallFinalizationEvent) -> Unit = {},
    ): InstallFinalizationOutcome {
        return try {
            InstallFinalizationGate.withTargetLock(
                installTarget = installUseCase.installTarget,
            ) {
                resolveSupersededOutcome(expectedDownloadId)?.let { outcome ->
                    return@withTargetLock outcome
                }

                onEvent(InstallFinalizationEvent.PreparationStarted)

                val isPrepared = if (expectedDownloadId == null) {
                    installUseCase.prepareInstallCandidate()
                } else {
                    installUseCase.prepareInstallCandidate(expectedDownloadId)
                }

                onEvent(
                    InstallFinalizationEvent.PreparationFinished(
                        isSuccessful = isPrepared,
                    )
                )

                resolveSupersededOutcome(expectedDownloadId)?.let { outcome ->
                    return@withTargetLock outcome
                }

                if (!isPrepared) {
                    return@withTargetLock clearInvalidCandidate(expectedDownloadId)
                }

                onEvent(InstallFinalizationEvent.ValidationStarted)

                val isValid = installUseCase.hasValidInstallation()

                onEvent(
                    InstallFinalizationEvent.ValidationFinished(
                        isSuccessful = isValid,
                    )
                )

                resolveSupersededOutcome(expectedDownloadId)?.let { outcome ->
                    return@withTargetLock outcome
                }

                if (isValid) {
                    completeValidInstallation(expectedDownloadId)
                } else {
                    clearInvalidCandidate(expectedDownloadId)
                }
            }
        } catch (_: InstallSupersededException) {
            InstallFinalizationOutcome.SUPERSEDED
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: IOException) {
            failIfOwned(expectedDownloadId, OKxInstallFailure.STORAGE)
        } catch (_: SecurityException) {
            failIfOwned(expectedDownloadId, OKxInstallFailure.STORAGE)
        }
    }

    /**
     * Фиксирует ошибку только для актуального владельца задачи.
     *
     * @since 0.3
     */
    private suspend fun failIfOwned(
        id: Long?,
        reason: OKxInstallFailure,
    ): InstallFinalizationOutcome = withContext(Dispatchers.IO) {
        if (
            installUseCase.failDownloadIfOwnedBy(
                id ?: NO_DOWNLOAD_ID,
                reason
            )
        ) {
            InstallFinalizationOutcome.INVALID
        } else {
            InstallFinalizationOutcome.SUPERSEDED
        }
    }

    /**
     * Подтверждает установку и освобождает сохранённый ID задачи.
     *
     * @since 0.3
     */
    private suspend fun completeValidInstallation(
        expectedDownloadId: Long?,
    ): InstallFinalizationOutcome {
        val ownerId = expectedDownloadId ?: NO_DOWNLOAD_ID

        if (
            withContext(Dispatchers.IO) {
                installUseCase.clearSavedDownloadIdIfOwnedBy(ownerId)
            }
        ) {
            return InstallFinalizationOutcome.INSTALLED
        }

        return resolveSupersededOutcome(expectedDownloadId)
            ?: InstallFinalizationOutcome.SUPERSEDED
    }

    /**
     * Очищает невалидный кандидат только при сохранении владения задачей.
     *
     * @since 0.3
     */
    private suspend fun clearInvalidCandidate(
        expectedDownloadId: Long?,
    ): InstallFinalizationOutcome {
        val ownerId = expectedDownloadId ?: NO_DOWNLOAD_ID

        if (
            withContext(Dispatchers.IO) {
                installUseCase.clearArtifactsIfOwnedBy(ownerId)
            }
        ) {
            return InstallFinalizationOutcome.INVALID
        }

        return resolveSupersededOutcome(expectedDownloadId)
            ?: InstallFinalizationOutcome.SUPERSEDED
    }

    /**
     * Определяет, была ли задача заменена или завершена параллельно.
     *
     * @since 0.3
     */
    private suspend fun resolveSupersededOutcome(
        expectedDownloadId: Long?,
    ): InstallFinalizationOutcome? {
        val ownerId = expectedDownloadId ?: NO_DOWNLOAD_ID
        val activeId = installUseCase.getSavedDownloadId()

        if (activeId == ownerId) {
            return null
        }

        if (activeId != NO_DOWNLOAD_ID) {
            return InstallFinalizationOutcome.SUPERSEDED
        }

        return if (
            installUseCase.persistedSnapshot()?.isInstalled == true &&
            installUseCase.hasValidInstallation() &&
            installUseCase.getSavedDownloadId() == NO_DOWNLOAD_ID
        ) {
            InstallFinalizationOutcome.INSTALLED
        } else {
            InstallFinalizationOutcome.SUPERSEDED
        }
    }
}

/**
 * **Результат финализации установки модели.**
 *
 * @since 0.3
 */
internal enum class InstallFinalizationOutcome {
    INSTALLED,
    INVALID,
    SUPERSEDED,
}

/**
 * **События подготовки и проверки устанавливаемой модели.**
 *
 * @since 0.3
 */
internal sealed interface InstallFinalizationEvent {

    data object PreparationStarted : InstallFinalizationEvent

    data class PreparationFinished(
        val isSuccessful: Boolean,
    ) : InstallFinalizationEvent

    data object ValidationStarted : InstallFinalizationEvent

    data class ValidationFinished(
        val isSuccessful: Boolean,
    ) : InstallFinalizationEvent
}

/**
 * **Сериализует финализацию в пределах одного процесса по целевой модели.**
 *
 * Разные цели могут финализироваться параллельно.
 *
 * @since 0.3
 */
private object InstallFinalizationGate {

    private val targetMutexes = ConcurrentHashMap<OKxInstallTarget, Mutex>()

    /**
     * Выполняет операцию под mutex выбранного артефакта.
     *
     * @since 0.3
     */
    suspend fun <T> withTargetLock(
        installTarget: OKxInstallTarget,
        action: suspend () -> T,
    ): T {
        val mutex = targetMutexes.computeIfAbsent(installTarget) {
            Mutex()
        }

        mutex.lock()

        return try {
            action()
        } finally {
            mutex.unlock()
        }
    }
}
