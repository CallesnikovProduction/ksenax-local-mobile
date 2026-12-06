package com.kolesnikovprod.ksetaorch.download.platform

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.Operation
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import androidx.work.workDataOf
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.infrastructure.persistence.DownloadIdPreferencesStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/**
 * Планирует фоновую финализацию установки моделей через WorkManager.
 *
 * Связывает системный downloadId с сохранённым идентификатором
 * целевой модели. Неизвестные загрузки не передаются Worker.
 *
 * Поддерживает восстановление установки, первичную финализацию
 * и повторную проверку состояния активной загрузки.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
internal class BackgroundModelInstallScheduler(
    context: Context,
) {

    private val appContext = context.applicationContext

    /** Менеджер фоновых заданий приложения. */
    private val workManager = WorkManager.getInstance(appContext)

    // RECOVERY / ВОССТАНОВЛЕНИЕ

    /**
     * Планирует восстановление состояния установки указанной модели.
     *
     * Worker получает идентификатор модели и самостоятельно
     * восстанавливает актуальный downloadId.
     *
     * Уже существующее уникальное задание сохраняется.
     *
     * @since 0.3
     */
    fun enqueueRecoveryFor(target: OKxInstallTarget) {
        val request = OneTimeWorkRequestBuilder<ModelInstallFinalizationWorker>()
            .setInputData(
                workDataOf(
                    ModelInstallFinalizationWorker.KEY_INSTALL_TARGET_ID to target.id
                )
            )
            .build()

        workManager.enqueueUniqueWork(
            "model-install-recovery:${target.id}",
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    // FINALIZATION / ФИНАЛИЗАЦИЯ

    /**
     * Планирует первичную финализацию завершённой загрузки.
     *
     * @param downloadId идентификатор системной загрузки.
     * @param awaitPersistence ожидать подтверждения постановки задания.
     * @since 0.3
     */
    fun enqueueFinalizationFor(target: OKxInstallTarget, downloadId: Long) {
        if (findInstallTarget(downloadId) != target) return

        val operation = enqueue(target, downloadId, continuation = false)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                operation.await()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.w("ModelInstall", "target=${target.id} downloadId=$downloadId stage=schedule error=${exception.javaClass.simpleName}")
                try {
                    enqueueRecoveryFor(target)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    Log.w("ModelInstall", "target=${target.id} stage=recovery_schedule error=${exception.javaClass.simpleName}")
                }
            }
        }
    }

    /**
     * Планирует проверку после системного broadcast в пределах бюджета receiver.
     *
     * @since 0.4
     */
    suspend fun enqueueCompletionFor(downloadId: Long) {
        val target = findInstallTarget(downloadId)
        if (target == null) {
            // Процесс мог завершиться после системного enqueue до записи ID.
            OKxInstallTarget.entries.forEach(::enqueueRecoveryFor)
            return
        }
        val didSchedule = try {
            withTimeoutOrNull(8_000L) { awaitFinalizationFor(target, downloadId) } != null
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            enqueueRecoveryFor(target)
            throw exception
        }
        if (!didSchedule) {
            Log.w("ModelInstall", "target=${target.id} downloadId=$downloadId stage=completion_schedule timeout")
            enqueueRecoveryFor(target)
        }
    }

    /** @since 0.4 */
    suspend fun awaitFinalizationFor(target: OKxInstallTarget, downloadId: Long) {
        if (findInstallTarget(downloadId) != target) return
        enqueue(target, downloadId, continuation = false).await()
    }

    /**
     * Планирует следующую проверку активной загрузки через 30 секунд.
     *
     * Ожидает подтверждения постановки задания в очередь.
     *
     * @since 0.3
     */
    suspend fun enqueueNextCheck(target: OKxInstallTarget, downloadId: Long) {
        if (findInstallTarget(downloadId) != target) return
        enqueue(target, downloadId, continuation = true).await()
    }

    // WORK SCHEDULING / ПЛАНИРОВАНИЕ ЗАДАНИЙ

    /**
     * Создаёт уникальное задание финализации.
     *
     * Для продолжения использует APPEND_OR_REPLACE, для первичного
     * запуска — KEEP. При необходимости ожидает завершения
     * операции постановки задания в очередь.
     *
     * @since 0.3
     */
    private fun enqueue(
        installTarget: OKxInstallTarget,
        downloadId: Long,
        continuation: Boolean,
    ): Operation {
        val workRequest = OneTimeWorkRequestBuilder<ModelInstallFinalizationWorker>()
            .setInputData(
                workDataOf(
                    ModelInstallFinalizationWorker.KEY_DOWNLOAD_ID to downloadId,
                    ModelInstallFinalizationWorker.KEY_INSTALL_TARGET_ID to installTarget.id,
                )
            )
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                MINIMUM_RETRY_DELAY_SECONDS,
                TimeUnit.SECONDS,
            )
            .addTag(workTagFor(installTarget))
            .setInitialDelay(
                if (continuation) 30L else 0L,
                TimeUnit.SECONDS,
            )
            .build()

        return workManager.enqueueUniqueWork(
            uniqueWorkName(
                installTarget = installTarget,
                downloadId = downloadId,
            ),
            if (continuation) {
                ExistingWorkPolicy.APPEND_OR_REPLACE
            } else {
                ExistingWorkPolicy.KEEP
            },
            workRequest,
        )
    }

    // OWNERSHIP / ВЛАДЕНИЕ ЗАГРУЗКОЙ

    /**
     * Находит модель, которой принадлежит указанный downloadId.
     *
     * Сравнивает ID с сохранёнными идентификаторами всех
     * поддерживаемых целей установки.
     *
     * @return целевая модель либо `null`.
     */
    private fun findInstallTarget(downloadId: Long): OKxInstallTarget? {
        if (downloadId <= 0L) return null
        return OKxInstallTarget.entries.firstOrNull { installTarget ->
            DownloadIdPreferencesStore(
                context = appContext,
                installTarget = installTarget,
            ).get() == downloadId
        }
    }

    // WORK IDENTIFIERS / ИДЕНТИФИКАТОРЫ ЗАДАНИЙ

    /**
     * Формирует уникальное имя работы для модели и загрузки.
     */
    private fun uniqueWorkName(
        installTarget: OKxInstallTarget,
        downloadId: Long,
    ): String {
        return "model-install-finalization:${installTarget.id}:$downloadId"
    }

    /**
     * Формирует общий тег заданий финализации модели.
     */
    private fun workTagFor(installTarget: OKxInstallTarget): String {
        return "model-install-finalization:${installTarget.id}"
    }

    private companion object {

        /** Минимальная задержка повторной попытки WorkManager. */
        const val MINIMUM_RETRY_DELAY_SECONDS = 10L
    }
}
