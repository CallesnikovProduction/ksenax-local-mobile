package com.kolesnikovprod.ksetaorch.download

import com.kolesnikovprod.ksetaorch.download.contracts.OKxModelInstallUseCase
import com.kolesnikovprod.ksetaorch.download.domain.data.*
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallCandidateFinalizer
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallFinalizationEvent
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallFinalizationOutcome
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallSnapshots
import com.kolesnikovprod.ksetaorch.download.infrastructure.DownloadFailureClassifier
import com.kolesnikovprod.ksetaorch.download.platform.InsufficientModelStorageException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

/**
 * **Координирует загрузку, отмену и установку локальной модели.**
 *
 * Управляет снимками состояния, наблюдением за DownloadManager и финализацией.
 * Фоновая сверка не зависит от наблюдателя; его отмена не отменяет загрузку.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
class OKxModelInstallCoordinator(
    private val installUseCase: OKxModelInstallUseCase,
) {
    private val finalizer = InstallCandidateFinalizer(installUseCase)

    /**
     * **Возвращает начальное состояние установки и планирует сверку.**
     *
     * При наличии сохранённой задачи приоритет отдаётся её идентификатору.
     *
     * @since 0.4
     */
    fun initialSnapshot(): OKxInstallSnapshot = try {
        installUseCase.scheduleReconciliation()

        val id = installUseCase.getSavedDownloadId()

        if (id != NO_DOWNLOAD_ID) {
            InstallSnapshots.queued(id)
        } else {
            installUseCase.persistedSnapshot() ?: OKxInstallSnapshot()
        }
    } catch (_: Exception) {
        // Сохраняем идентификатор задачи при временной недоступности провайдера.
        val id = installUseCase.getSavedDownloadId()

        if (id != NO_DOWNLOAD_ID) {
            InstallSnapshots.queued(id)
        } else {
            InstallSnapshots.failed(OKxInstallFailure.STORAGE)
        }
    }

    /**
     * **Запускает загрузку модели и возвращает её актуальное состояние.**
     *
     * Сохраняет существующую задачу при повторном запуске и классифицирует
     * ошибки хранилища. Успешно созданная задача остаётся наблюдаемой.
     *
     * @since 0.4
     */
    fun startDownload(
        currentSnapshot: OKxInstallSnapshot,
        policy: OKxDownloadPolicy = OKxDownloadPolicy(),
    ): OKxInstallSnapshot = try {
        val id = installUseCase.startDownloadAndSave(policy)

        when {
            id <= 0L -> {
                InstallSnapshots.failed(OKxInstallFailure.UNKNOWN)
            }

            currentSnapshot.currentDownloadId == id && currentSnapshot.isDownloading -> {
                currentSnapshot
            }

            else -> {
                InstallSnapshots.queued(id)
            }
        }
    } catch (exception: Exception) {
        val reason = when (exception) {
            is InsufficientModelStorageException ->
                OKxInstallFailure.INSUFFICIENT_STORAGE

            is IOException ->
                OKxInstallFailure.STORAGE

            else ->
                OKxInstallFailure.UNKNOWN
        }

        // Задача могла быть создана до ошибки планирования.
        val id = installUseCase.getSavedDownloadId()

        if (id != NO_DOWNLOAD_ID) {
            InstallSnapshots.queued(id)
        } else {
            runCatching {
                installUseCase.failDownloadIfOwnedBy(NO_DOWNLOAD_ID, reason)
            }

            InstallSnapshots.failed(reason)
        }
    }

    /**
     * **Отменяет загрузку, если она соответствует текущей системной задаче.**
     *
     * При несовпадении идентификаторов возвращает актуальное состояние,
     * не затрагивая другую загрузку.
     *
     * @since 0.4
     */
    fun cancelDownload(
        currentSnapshot: OKxInstallSnapshot,
    ): OKxInstallSnapshot {
        val id = installUseCase.getSavedDownloadId()

        if (id != currentSnapshot.currentDownloadId) {
            return if (id != NO_DOWNLOAD_ID) {
                InstallSnapshots.queued(id)
            } else {
                installUseCase.persistedSnapshot() ?: currentSnapshot
            }
        }

        return try {
            installUseCase.cancelDownload(id)
            installUseCase.persistedSnapshot() ?: InstallSnapshots.cancelled()
        } catch (_: Exception) {
            installUseCase.persistedSnapshot()?.takeIf { it.isCancelled }
                ?: InstallSnapshots.failed(OKxInstallFailure.STORAGE).copy(currentDownloadId = id)
        }
    }

    /**
     * **Наблюдает за загрузкой и публикует изменения состояния установки.**
     *
     * Выполняет сверку, опрашивает DownloadManager каждые 500 мс и запускает
     * финализацию. Callback вызывается в контексте наблюдателя.
     * Отмена корутины прекращает наблюдение, но не системную загрузку.
     *
     * @since 0.4
     */
    suspend fun observeInstallState(
        initialSnapshot: OKxInstallSnapshot,
        onSnapshotChanged: (OKxInstallSnapshot) -> Unit,
    ) {
        var snapshot = initialSnapshot

        suspend fun publish(next: OKxInstallSnapshot) {
            currentCoroutineContext().ensureActive()
            snapshot = next
            onSnapshotChanged(next)
        }

        var queryFailures = 0

        try {
            withContext(Dispatchers.IO) {
                installUseCase.reconcileDownload()
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            // Отдельный recovery worker повторит сверку при сбое провайдера.
            publish(
                InstallSnapshots.failed(OKxInstallFailure.STORAGE).copy(
                    currentDownloadId = installUseCase.getSavedDownloadId(),
                ),
            )
            return
        }

        while (true) {
            currentCoroutineContext().ensureActive()

            val id = installUseCase.getSavedDownloadId()

            if (id == NO_DOWNLOAD_ID) {
                val terminal = installUseCase.persistedSnapshot()

                if (terminal?.isCancelled == true || terminal?.isInterrupted == true) {
                    publish(
                        if (installUseCase.hasValidInstallation()) {
                            InstallSnapshots.installed().copy(
                                failure = terminal.failure,
                            )
                        } else {
                            terminal
                        },
                    )
                    return
                }

                publish(
                    OKxInstallSnapshot(
                        isValidating        = true,
                        hasCandidate        = OKxInstallCheckState.LOADING,
                        isValidInstallation = OKxInstallCheckState.LOADING,
                    ),
                )

                if (!installUseCase.hasInstallCandidate()) {
                    publish(OKxInstallSnapshot())
                    return
                }

                val outcome = finalize(null) { event ->
                    snapshot = snapshot.withEvent(event)
                    onSnapshotChanged(snapshot)
                }

                if (outcome == InstallFinalizationOutcome.SUPERSEDED) {
                    continue
                }

                publish(
                    if (outcome == InstallFinalizationOutcome.INSTALLED) {
                        InstallSnapshots.installed()
                    } else {
                        installUseCase.persistedSnapshot()
                            ?: InstallSnapshots.failed(OKxInstallFailure.INTEGRITY)
                    },
                )
                return
            }

            val task = try {
                withContext(Dispatchers.IO) {
                    installUseCase.queryDownloadSnapshot(id)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                queryFailures++

                if (queryFailures >= 3) {
                    publish(
                        InstallSnapshots.failed(OKxInstallFailure.STORAGE).copy(
                            currentDownloadId = id,
                        ),
                    )
                    return
                }

                delay(500L.milliseconds)
                continue
            }

            queryFailures = 0

            if (installUseCase.getSavedDownloadId() != id) {
                continue
            }

            if (task == null) {
                if (installUseCase.hasValidInstallation()) {
                    withContext(Dispatchers.IO) {
                        installUseCase.clearSavedDownloadIdIfOwnedBy(id)
                    }
                } else {
                    withContext(Dispatchers.IO) {
                        installUseCase.failDownloadIfOwnedBy(
                            id,
                            OKxInstallFailure.MISSING_TASK,
                        )
                    }
                }
                continue
            }

            when (task.state) {
                OKxDownloadState.FAILED -> {
                    withContext(Dispatchers.IO) {
                        installUseCase.failDownloadIfOwnedBy(
                            id,
                            DownloadFailureClassifier.classify(task.reasonCode),
                        )
                    }
                }

                OKxDownloadState.SUCCESSFUL -> {
                    publish(
                        InstallSnapshots.transfer(id, task).copy(
                            isDownloading    = false,
                            isValidating     = true,
                            preparationState = OKxInstallCheckState.LOADING,
                            hasCandidate     = OKxInstallCheckState.SUCCESS,
                        ),
                    )

                    val outcome = finalize(id) { event ->
                        snapshot = snapshot.withEvent(event)
                        onSnapshotChanged(snapshot)
                    }

                    if (outcome == InstallFinalizationOutcome.SUPERSEDED) {
                        continue
                    }

                    publish(
                        if (outcome == InstallFinalizationOutcome.INSTALLED) {
                            InstallSnapshots.installed(task.transferMetrics)
                        } else {
                            installUseCase.persistedSnapshot()
                                ?: InstallSnapshots.failed(OKxInstallFailure.INTEGRITY)
                        },
                    )
                    return
                }

                else -> {
                    publish(InstallSnapshots.transfer(id, task))
                    delay(500L.milliseconds)
                }
            }
        }
    }

    /**
     * **Делегирует финализацию кандидата установки.**
     *
     * Передаёт события подготовки и проверки вызывающему наблюдателю.
     *
     * @since 0.4
     */
    private suspend fun finalize(
        id: Long?,
        onEvent: (InstallFinalizationEvent) -> Unit,
    ): InstallFinalizationOutcome = finalizer.finalize(id, onEvent)

    /**
     * **Преобразует событие финализации в новое состояние установки.**
     *
     * Обновляет только поля, относящиеся к соответствующему этапу.
     *
     * @since 0.4
     */
    private fun OKxInstallSnapshot.withEvent(
        event: InstallFinalizationEvent,
    ): OKxInstallSnapshot = when (event) {
        InstallFinalizationEvent.PreparationStarted -> {
            copy(
                isDownloading = false,
                isValidating = true,
                preparationState = OKxInstallCheckState.LOADING,
            )
        }

        is InstallFinalizationEvent.PreparationFinished -> {
            copy(
                preparationState = if (event.isSuccessful) {
                    OKxInstallCheckState.SUCCESS
                } else {
                    OKxInstallCheckState.FAILURE
                },
            )
        }

        InstallFinalizationEvent.ValidationStarted -> {
            copy(
                isValidating = true,
                isValidInstallation = OKxInstallCheckState.LOADING,
            )
        }

        is InstallFinalizationEvent.ValidationFinished -> {
            copy(
                isValidating = false,
                isValidInstallation = if (event.isSuccessful) {
                    OKxInstallCheckState.SUCCESS
                } else {
                    OKxInstallCheckState.FAILURE
                },
            )
        }
    }
}
