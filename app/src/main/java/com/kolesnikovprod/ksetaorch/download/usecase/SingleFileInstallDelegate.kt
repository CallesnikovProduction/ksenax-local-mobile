package com.kolesnikovprod.ksetaorch.download.usecase

import android.content.Context
import android.util.Log
import com.kolesnikovprod.ksetaorch.download.contracts.OKxDownloadGateway
import com.kolesnikovprod.ksetaorch.download.contracts.OKxModelInstallUseCase
import com.kolesnikovprod.ksetaorch.download.domain.data.NO_DOWNLOAD_ID
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadPolicy
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadState
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTaskSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallFailure
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallSnapshots
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallSupersededException
import com.kolesnikovprod.ksetaorch.download.infrastructure.persistence.DownloadIdPreferencesStore
import com.kolesnikovprod.ksetaorch.download.platform.BackgroundModelInstallScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS

/**
 * Универсальный use-case делегат установки single-file моделей.
 *
 * Реализует [OKxModelInstallUseCase], объединяя операции загрузки,
 * сохранения состояния, восстановления, отмены и установки модели.
 *
 * Конкретный артефакт определяется [downloadGateway], а логическая
 * цель установки — [installTarget].
 *
 * Делегат не выполняет сетевую загрузку или проверку SHA-256
 * самостоятельно: эти операции передаются [OKxDownloadGateway].
 *
 * Поддерживает Kotlin interface delegation для model-specific use case:
 *
 * ```
 * internal class GemmaInstallUseCase(
 *     delegate: SingleFileInstallDelegate,
 * ) : OKxModelInstallUseCase by delegate
 * ```
 *
 * @property installTarget целевая модель.
 * @property downloadGateway gateway загрузки и файловых операций.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
internal class SingleFileInstallDelegate(
    override val installTarget: OKxInstallTarget,
    private val downloadGateway: OKxDownloadGateway,
    private val downloadIdPreferencesStore: DownloadIdPreferencesStore,
    private val scheduler: () -> BackgroundModelInstallScheduler,
) : OKxModelInstallUseCase {

    constructor(
        context: Context,
        installTarget: OKxInstallTarget,
        downloadGateway: OKxDownloadGateway,
        legacyDownloadIdKey: String? = null,
    ) : this(
        installTarget,
        downloadGateway,
        DownloadIdPreferencesStore(context, installTarget, legacyDownloadIdKey),
        context.applicationContext.let { appContext -> { BackgroundModelInstallScheduler(appContext) } },
    )

    // DOWNLOAD / ЗАГРУЗКА

    /**
     * Создаёт или восстанавливает загрузку и сохраняет её ID.
     *
     * Сетевая политика применяется при создании новой задачи.
     * После получения ID планирует фоновую финализацию.
     *
     * @param policy ограничения на использование мобильной сети и роуминга.
     * @return системный идентификатор загрузки.
     * @since 0.2
     */
    override fun startDownloadAndSave(
        policy: OKxDownloadPolicy,
    ): Long {
        recoverPendingCleanup()
        val downloadId = downloadIdPreferencesStore.getOrCreate(
            createDownload = {
                downloadGateway.allowOverMeteredNetwork =
                    policy.allowOverMeteredNetwork

                downloadGateway.allowOverRoaming =
                    policy.allowOverRoaming

                downloadGateway.enqueue()
            },
            recoverDownload = downloadGateway::findExistingDownload,
        )

        scheduler()
            .enqueueFinalizationFor(installTarget, downloadId)

        return downloadId
    }

    /**
     * Возвращает сохранённый идентификатор активной загрузки.
     *
     * @since 0.2
     */
    override fun getSavedDownloadId(): Long {
        return downloadIdPreferencesStore.get()
    }

    /**
     * Возвращает сохранённый терминальный снимок установки.
     *
     * @since 0.4
     */
    override fun persistedSnapshot() =
        downloadIdPreferencesStore.terminalSnapshot()

    // RECOVERY / ВОССТАНОВЛЕНИЕ

    /**
     * Планирует восстановление установки через WorkManager.
     *
     * @since 0.3
     */
    override fun scheduleReconciliation() {
        scheduler()
            .enqueueRecoveryFor(installTarget)
    }

    /**
     * Восстанавливает ID загрузки, если он отсутствует в persistence.
     *
     * При найденной задаче планирует её фоновую финализацию.
     *
     * @return восстановленный ID или [NO_DOWNLOAD_ID].
     * @since 0.3
     */
    override fun reconcileDownload(): Long {
        recoverPendingCleanup()
        val id = downloadIdPreferencesStore.recoverIfMissing(
            downloadGateway::findExistingDownload,
        )

        if (id == NO_DOWNLOAD_ID) {
            return id
        }

        scheduler()
            .enqueueFinalizationFor(installTarget, id)

        return id
    }

    override fun recoverPendingCleanup() {
        downloadIdPreferencesStore.recoverPendingCleanup(::cleanup)
    }

    // CANCELLATION / ОТМЕНА

    /**
     * Отменяет принадлежащую модели задачу загрузки.
     *
     * При совпадении ID выполняет очистку загрузочных артефактов,
     * отменяет системную задачу и сохраняет состояние отмены.
     *
     * @since 0.2
     */
    override fun cancelDownload(downloadId: Long) {
        if (downloadId == NO_DOWNLOAD_ID) {
            return
        }

        downloadIdPreferencesStore.finishIfMatches(
            downloadId,
            InstallSnapshots.cancelled(),
        ) {
            cleanup(downloadId, cancelled = true)
        }
    }

    // FAILURE / ОБРАБОТКА ОШИБОК

    /**
     * Завершает текущую загрузку с ошибкой целостности.
     *
     * @since 0.3
     */
    override fun clearArtifacts() {
        clearArtifactsIfOwnedBy(getSavedDownloadId())
    }

    /**
     * Очищает артефакты принадлежащей задачи и фиксирует
     * ошибку целостности.
     *
     * @return `true`, если операция была применена к указанному ID.
     * @since 0.3
     */
    override fun clearArtifactsIfOwnedBy(
        downloadId: Long,
    ): Boolean {
        return failDownloadIfOwnedBy(
            downloadId,
            OKxInstallFailure.INTEGRITY,
        )
    }

    /**
     * Завершает принадлежащую задачу указанной ошибкой.
     *
     * При совпадении ID удаляет загрузочные артефакты
     * и сохраняет терминальное состояние.
     *
     * @since 0.4
     */
    override fun failDownloadIfOwnedBy(
        downloadId: Long,
        failure: OKxInstallFailure,
    ): Boolean {
        return downloadIdPreferencesStore.finishIfMatches(
            downloadId,
            InstallSnapshots.failed(failure),
        ) {
            cleanup(downloadId, cancelled = false)
        }
    }

    // INSTALLATION STATE / СОСТОЯНИЕ УСТАНОВКИ

    /**
     * Очищает сохранённый ID без проверки владельца.
     *
     * @since 0.2
     */
    override fun clearSavedDownloadId() {
        downloadIdPreferencesStore.clearIfMatches(getSavedDownloadId())
    }

    /**
     * Завершает принадлежащую задачу успешной установкой.
     *
     * Удаляет временные загрузочные артефакты и сохраняет
     * терминальное состояние установленной модели.
     *
     * @since 0.3
     */
    override fun clearSavedDownloadIdIfOwnedBy(
        downloadId: Long,
    ): Boolean {
        return downloadIdPreferencesStore.finishIfMatches(
            downloadId,
            InstallSnapshots.installed(),
        ) {
            cleanup(downloadId, cancelled = false)
        }
    }

    private fun cleanup(downloadId: Long, cancelled: Boolean) {
        if (downloadId == NO_DOWNLOAD_ID) return
        if (!downloadGateway.deleteDownloadArtifacts(downloadId)) {
            throw IOException("Cannot clear download staging")
        }
        if (cancelled) downloadGateway.cancelBy(downloadId)
    }

    /**
     * Отказывает в удалении локальной модели.
     *
     * Делегат не располагает подтверждением отсутствия
     * активных runtime-сессий и операций установки.
     *
     * Модель, runtime-cache и сохранённое состояние
     * остаются без изменений.
     *
     * @return всегда `false`.
     * @since 0.4
     */
    override fun deleteLocalArtifacts(): Boolean = false

    // CANDIDATE / КАНДИДАТ УСТАНОВКИ

    /**
     * Проверяет наличие кандидата установки через gateway.
     *
     * @since 0.2
     */
    override suspend fun hasInstallCandidate(): Boolean {
        return withContext(Dispatchers.IO) {
            val downloadId = getSavedDownloadId()
            if (downloadId == NO_DOWNLOAD_ID) {
                return@withContext downloadGateway.hasModelCandidate()
            }
            if (downloadGateway.querySnapshotBy(downloadId)?.state != OKxDownloadState.SUCCESSFUL) {
                return@withContext false
            }

            val candidate = try {
                downloadGateway.getDownloadFile(downloadId).toPath()
            } catch (_: FileNotFoundException) {
                return@withContext false
            }
            Files.isRegularFile(candidate, NOFOLLOW_LINKS) && getSavedDownloadId() == downloadId
        }
    }

    /**
     * Подготавливает кандидата текущей загрузки.
     *
     * Если активной загрузки нет, проверяет существующую установку.
     *
     * @since 0.3
     */
    override suspend fun prepareInstallCandidate(): Boolean {
        return prepareInstallCandidate(getSavedDownloadId())
    }

    /**
     * Проверяет и публикует скачанный файл модели.
     *
     * Контролирует актуальность корутины и владение downloadId.
     * Публикация выполняется только внутри
     * [DownloadIdPreferencesStore.runIfMatches].
     *
     * @param downloadId ожидаемый идентификатор загрузки.
     * @return `true`, если gateway подтвердил установку.
     * @since 0.3
     */
    override suspend fun prepareInstallCandidate(
        downloadId: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        val jobContext = currentCoroutineContext()

        val checkActive = {
            jobContext.ensureActive()

            if (getSavedDownloadId() != downloadId) {
                throw InstallSupersededException()
            }
        }

        checkActive()

        if (downloadId == NO_DOWNLOAD_ID) {
            val isValid = hasValidInstallation()
            checkActive()
            return@withContext isValid
        }

        downloadGateway.installDownloadedFile(
            downloadId,
            checkActive,
        ) { publish ->
            downloadIdPreferencesStore.runIfMatches(downloadId) {
                jobContext.ensureActive()
                publish()
            }
        }
    }

    // VALIDATION / ПРОВЕРКА УСТАНОВКИ

    /**
     * Проверяет целостность установленной модели.
     *
     * Выполняет файловую проверку на Dispatchers.IO.
     * Отмену корутины передаёт вызывающему коду,
     * остальные исключения преобразует в `false`.
     *
     * @since 0.2
     */
    override suspend fun hasValidInstallation(): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val jobContext = currentCoroutineContext()

                downloadGateway.hasValidModel {
                    jobContext.ensureActive()
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.w(
                    "ModelInstall",
                    "target=${installTarget.id} stage=validation error=${exception.javaClass.simpleName}",
                )
                false
            }
        }
    }

    /**
     * Возвращает снимок состояния системной загрузки.
     *
     * @since 0.2
     */
    override fun queryDownloadSnapshot(
        downloadId: Long,
    ): OKxDownloadTaskSnapshot? {
        return downloadGateway.querySnapshotBy(downloadId)
    }

    // FILE PATHS / ПУТИ К АРТЕФАКТАМ

    /**
     * Возвращает абсолютный путь к установленной модели.
     *
     * @since 0.2
     */
    override fun getInstalledPath(): String {
        return getModelPath()
    }

    /**
     * Возвращает абсолютный путь к основному файлу модели.
     *
     * @since 0.2
     */
    fun getModelPath(): String {
        return downloadGateway.getModelFile().absolutePath
    }

    /**
     * Возвращает абсолютный путь к runtime-cache модели.
     *
     * @since 0.2
     */
    fun getRuntimeCachePath(): String {
        return downloadGateway.getRuntimeCacheDirectory().absolutePath
    }

    /**
     * Возвращает абсолютный путь к директории сохранённых голосов.
     *
     * @since 0.2
     */
    fun getSavedVoicesPath(): String {
        return downloadGateway.getSavedVoicesDirectory().absolutePath
    }
}
