package com.kolesnikovprod.ksetaorch.download.platform

import android.util.Log
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadState
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallFailure
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallCandidateFinalizer
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallFinalizationOutcome
import com.kolesnikovprod.ksetaorch.download.infrastructure.DownloadFailureClassifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * **Выполняет фоновую финализацию загрузки и установки модели.**
 *
 * Запускается через WorkManager независимо от жизненного цикла UI.
 * Восстанавливает use case целевой модели и делегирует установку
 * [InstallCandidateFinalizer].
 *
 * Позволяет завершить подготовку артефакта после закрытия UI:
 * проверить `.litertlm` или распаковать Vosk ZIP.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
internal class ModelInstallFinalizationWorker(
    appContext: android.content.Context,
    workerParameters: androidx.work.WorkerParameters,
) : androidx.work.CoroutineWorker(appContext, workerParameters) {

    // WORKER LIFECYCLE / ЖИЗНЕННЫЙ ЦИКЛ

    /**
     * Выполняет фоновую обработку на [Dispatchers.IO].
     *
     * @return результат выполнения для WorkManager.
     * @since 0.3
     */
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        finalizeDownload()
    }

    // FINALIZATION / ФИНАЛИЗАЦИЯ

    /**
     * Восстанавливает задачу и обрабатывает её текущее состояние.
     *
     * Успешную загрузку передаёт финализатору, ошибку фиксирует
     * в use case, а для активной задачи планирует следующую проверку.
     */
    private suspend fun finalizeDownload(): Result {
        val downloadId = inputData.getLong(
            KEY_DOWNLOAD_ID,
            INVALID_DOWNLOAD_ID,
        )

        val installTargetId = inputData.getString(KEY_INSTALL_TARGET_ID)
            ?: return Result.failure()

        val installTarget = ModelInstallUseCaseFactory.targetById(installTargetId)
            ?: return Result.failure()

        val installUseCase = ModelInstallUseCaseFactory.create(
            context = applicationContext,
            installTarget = installTarget,
        )

        return try {
            if (downloadId == INVALID_DOWNLOAD_ID) {
                val recoveredId = installUseCase.reconcileDownload()
                BackgroundModelInstallScheduler(applicationContext)
                    .awaitFinalizationFor(installTarget, recoveredId)
                return Result.success()
            }
            installUseCase.recoverPendingCleanup()
            if (installUseCase.getSavedDownloadId() != downloadId) {
                return Result.success()
            }
            val downloadSnapshot = installUseCase.queryDownloadSnapshot(downloadId)

            when (downloadSnapshot?.state) {
                OKxDownloadState.SUCCESSFUL ->
                    InstallCandidateFinalizer(installUseCase).finalize(expectedDownloadId = downloadId)
                        .toWorkerResult()

                OKxDownloadState.FAILED -> {
                    installUseCase.failDownloadIfOwnedBy(
                        downloadId,
                        DownloadFailureClassifier.classify(
                            downloadSnapshot.reasonCode,
                        ),
                    )

                    Result.success()
                }

                OKxDownloadState.PENDING,
                OKxDownloadState.RUNNING,
                OKxDownloadState.PAUSED -> {
                    // Worker наблюдает за задачей, но не повторяет HTTP-загрузку.
                    BackgroundModelInstallScheduler(applicationContext)
                        .enqueueNextCheck(installTarget, downloadId)

                    Result.success()
                }

                OKxDownloadState.UNKNOWN -> retryOrFail()

                null -> {
                    // Запись DownloadManager могла исчезнуть при публикации файла,
                    // прежде чем use case успел очистить сохранённый ID.
                    if (installUseCase.hasValidInstallation()) {
                        installUseCase.clearSavedDownloadIdIfOwnedBy(downloadId)
                    } else if (installUseCase.hasInstallCandidate()) {
                        return InstallCandidateFinalizer(installUseCase).finalize(expectedDownloadId = downloadId)
                            .toWorkerResult()
                    } else {
                        installUseCase.failDownloadIfOwnedBy(
                            downloadId,
                            OKxInstallFailure.MISSING_TASK,
                        )
                    }

                    Result.success()
                }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Log.w(
                "ModelInstall",
                "target=${installTarget.id} downloadId=$downloadId stage=worker error=${exception.javaClass.simpleName}",
            )
            retryOrFail()
        }
    }

    // RETRY / ПОВТОРНЫЕ ПОПЫТКИ

    /**
     * Повторяет обработку при временной ошибке, пока не исчерпан лимит.
     *
     * Если владение загрузкой изменилось, завершает работу успешно.
     * После исчерпания попыток сохраняет ID и файлы загрузки:
     * ошибка обращения к провайдеру не доказывает гибель задачи.
     */
    private fun retryOrFail(): Result {
        if (runAttemptCount < MAX_TRANSIENT_RETRY_COUNT) {
            return Result.retry()
        }

        // Не удаляем файлы и ID: задача может оставаться активной.
        return Result.failure()
    }

    private fun InstallFinalizationOutcome.toWorkerResult(): Result = when (this) {
        InstallFinalizationOutcome.INSTALLED,
        InstallFinalizationOutcome.SUPERSEDED -> Result.success()
        InstallFinalizationOutcome.INVALID -> Result.failure()
    }

    companion object {

        // WORKER INPUT / ВХОДНЫЕ ДАННЫЕ

        /** Ключ идентификатора системной задачи загрузки. */
        const val KEY_DOWNLOAD_ID = "download_id"

        /** Ключ идентификатора целевой модели. */
        const val KEY_INSTALL_TARGET_ID = "install_target_id"

        private const val INVALID_DOWNLOAD_ID = -1L
        private const val MAX_TRANSIENT_RETRY_COUNT = 3
    }
}
