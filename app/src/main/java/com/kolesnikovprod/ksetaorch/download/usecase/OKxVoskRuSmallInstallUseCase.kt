package com.kolesnikovprod.ksetaorch.download.usecase

import com.kolesnikovprod.ksetaorch.download.contracts.OKxDownloadGateway
import com.kolesnikovprod.ksetaorch.download.contracts.OKxModelInstallUseCase
import com.kolesnikovprod.ksetaorch.download.domain.data.NO_DOWNLOAD_ID
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadPolicy
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadState
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTaskSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallFailure
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallSnapshots
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallSupersededException
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.FileIntegrityVerifier
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.FileTreeDeleter
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.SafeZipExtractor
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.VoskDirectoryInstaller
import com.kolesnikovprod.ksetaorch.download.infrastructure.persistence.DownloadIdPreferencesStore
import com.kolesnikovprod.ksetaorch.download.platform.BackgroundModelInstallScheduler
import com.kolesnikovprod.ksetaorch.download.platform.VoskRuSmallDownloadGateway
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Use case загрузки и установки Vosk Small RU.
 *
 * Устанавливает модель из закреплённого ZIP-архива в `models/vosk`.
 * Координирует загрузку, сохранение её идентификатора, проверку
 * целостности архива, распаковку и публикацию директории модели.
 *
 * Для распаковки используется отдельная временная директория,
 * привязанная к идентификатору загрузки. Публикация выполняется
 * только при сохранении владения соответствующей задачей.
 *
 * Предусматривает восстановление пригодной модели из backup.
 * Не удаляет существующую установленную модель при отказе
 * или отмене новой установки.
 *
 * @property downloadGateway gateway загрузки и доступа к файлам Vosk.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
class OKxVoskRuSmallInstallUseCase internal constructor(
    private val downloadGateway: OKxDownloadGateway,
    private val store: DownloadIdPreferencesStore,
    private val scheduler: () -> BackgroundModelInstallScheduler,
) : OKxModelInstallUseCase {

    constructor(
        context: android.content.Context,
        downloadGateway: OKxDownloadGateway = VoskRuSmallDownloadGateway(context.applicationContext),
    ) : this(
        downloadGateway,
        DownloadIdPreferencesStore(context, OKxInstallTarget.VOSK_RU_SMALL),
        context.applicationContext.let { appContext -> { BackgroundModelInstallScheduler(appContext) } },
    )

    override val installTarget = OKxInstallTarget.VOSK_RU_SMALL

    // DOWNLOAD / ЗАГРУЗКА

    /**
     * Создаёт или восстанавливает системную загрузку Vosk.
     *
     * Применяет сетевую политику только при создании новой задачи,
     * сохраняет её ID и инициирует фоновую финализацию.
     *
     * @param policy ограничения тарифицируемой сети и роуминга.
     * @return системный идентификатор загрузки.
     * @since 0.4
     */
    override fun startDownloadAndSave(
        policy: OKxDownloadPolicy,
    ): Long {
        recoverPendingCleanup()
        val id = store.getOrCreate(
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
            .enqueueFinalizationFor(installTarget, id)

        return id
    }

    /**
     * Возвращает сохранённый идентификатор активной загрузки.
     *
     * @since 0.4
     */
    override fun getSavedDownloadId(): Long = store.get()

    /**
     * Возвращает сохранённый терминальный снимок установки.
     *
     * @since 0.4
     */
    override fun persistedSnapshot(): OKxInstallSnapshot? {
        return store.terminalSnapshot()
    }

    // RECOVERY / ВОССТАНОВЛЕНИЕ

    /**
     * Планирует фоновую сверку состояния установки.
     *
     * @since 0.4
     */
    override fun scheduleReconciliation() {
        scheduler()
            .enqueueRecoveryFor(installTarget)
    }

    /**
     * Восстанавливает ID загрузки из системных задач при необходимости.
     *
     * Если загрузка найдена, инициирует её фоновую финализацию.
     *
     * @return восстановленный ID либо [NO_DOWNLOAD_ID].
     * @since 0.4
     */
    override fun reconcileDownload(): Long {
        recoverPendingCleanup()
        val id = store.recoverIfMissing(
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
        store.recoverPendingCleanup(::cleanup)
    }

    // CANCELLATION / ОТМЕНА

    /**
     * Отменяет загрузку, если её ID совпадает с сохранённым.
     *
     * Очищает принадлежащие задаче временные артефакты,
     * отменяет системную загрузку и фиксирует отмену.
     *
     * @since 0.4
     */
    override fun cancelDownload(downloadId: Long) {
        if (downloadId == NO_DOWNLOAD_ID) {
            return
        }

        store.finishIfMatches(
            downloadId,
            InstallSnapshots.cancelled(),
        ) {
            cleanup(downloadId, cancelled = true)
        }
    }

    // TERMINAL STATE / ЗАВЕРШЕНИЕ ОПЕРАЦИИ

    /**
     * Завершает текущую загрузку ошибкой целостности.
     *
     * @since 0.4
     */
    override fun clearArtifacts() {
        clearArtifactsIfOwnedBy(store.get())
    }

    /**
     * Очищает сохранённый ID без проверки конкретного владельца.
     *
     * @since 0.4
     */
    override fun clearSavedDownloadId() {
        store.clearIfMatches(store.get())
    }

    /**
     * Завершает принадлежащую задачу ошибкой целостности.
     *
     * @return результат условного завершения задачи.
     * @since 0.4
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
     * Фиксирует ошибку установки и очищает временные артефакты.
     *
     * Операция выполняется только при совпадении downloadId.
     *
     * @since 0.4
     */
    override fun failDownloadIfOwnedBy(
        downloadId: Long,
        failure: OKxInstallFailure,
    ): Boolean {
        return store.finishIfMatches(
            downloadId,
            InstallSnapshots.failed(failure),
        ) {
            cleanup(downloadId, cancelled = false)
        }
    }

    /**
     * Фиксирует успешную установку и очищает временные артефакты.
     *
     * Операция выполняется только при совпадении downloadId.
     *
     * @since 0.4
     */
    override fun clearSavedDownloadIdIfOwnedBy(
        downloadId: Long,
    ): Boolean {
        return store.finishIfMatches(
            downloadId,
            InstallSnapshots.installed(),
        ) {
            cleanup(downloadId, cancelled = false)
        }
    }

    /**
     * Отказывает в удалении установленной модели.
     *
     * Текущий use case не может подтвердить отсутствие активных
     * runtime-сессий и операций загрузки или установки.
     *
     * Не изменяет модель, временные данные и сохранённый ID.
     *
     * @return всегда `false`.
     * @since 0.4
     */
    override fun deleteLocalArtifacts(): Boolean = false

    // CANDIDATE / КАНДИДАТ УСТАНОВКИ

    /**
     * Проверяет наличие кандидата установки или пригодного backup.
     *
     * Проверка выполняется на [Dispatchers.IO].
     *
     * @since 0.4
     */
    override suspend fun hasInstallCandidate(): Boolean {
        return withContext(Dispatchers.IO) {
            val downloadId = store.get()
            val hasCandidate = when {
                VoskRuSmallDownloadGateway.isValidVoskModelDirectory(backupDirectory()) -> true
                downloadId == NO_DOWNLOAD_ID -> downloadGateway.hasModelCandidate()
                downloadGateway.querySnapshotBy(downloadId)?.state != OKxDownloadState.SUCCESSFUL -> false
                else -> try {
                    Files.isRegularFile(downloadGateway.getDownloadFile(downloadId).toPath(), NOFOLLOW_LINKS)
                } catch (_: FileNotFoundException) {
                    false
                }
            }
            hasCandidate && store.get() == downloadId
        }
    }

    /**
     * Подготавливает установку для сохранённого downloadId.
     *
     * @since 0.4
     */
    override suspend fun prepareInstallCandidate(): Boolean {
        return prepareInstallCandidate(store.get())
    }

    /**
     * Проверяет и публикует кандидата установки Vosk.
     *
     * Последовательно:
     * 1. Проверяет актуальность операции и владение downloadId.
     * 2. При необходимости восстанавливает пригодный backup.
     * 3. Проверяет размер и SHA-256 исходного ZIP.
     * 4. Распаковывает архив во временную директорию.
     * 5. Проверяет структуру распакованной модели.
     * 6. Публикует модель при сохранении владения задачей.
     *
     * Существующая пригодная установка не заменяется.
     *
     * @param downloadId идентификатор ожидаемой загрузки.
     * @return результат подготовки и публикации модели.
     * @since 0.4
     */
    override suspend fun prepareInstallCandidate(
        downloadId: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        val jobContext = currentCoroutineContext()

        val checkActive = {
            jobContext.ensureActive()

            if (store.get() != downloadId) {
                throw InstallSupersededException()
            }
        }

        checkActive()

        // BACKUP RECOVERY / ВОССТАНОВЛЕНИЕ РЕЗЕРВНОЙ КОПИИ

        val finalDirectory = downloadGateway.getModelDirectory()
        val backup = backupDirectory()

        if (
            Files.notExists(finalDirectory.toPath(), NOFOLLOW_LINKS) &&
            VoskRuSmallDownloadGateway.isValidVoskModelDirectory(backup)
        ) {
            return@withContext store.runIfMatches(downloadId) {
                jobContext.ensureActive()
                if (!Files.notExists(finalDirectory.toPath(), NOFOLLOW_LINKS)) {
                    return@runIfMatches downloadGateway.hasValidModel()
                }

                Files.move(backup.toPath(), finalDirectory.toPath(), ATOMIC_MOVE)
                true
            }
        }

        // EXISTING INSTALLATION / СУЩЕСТВУЮЩАЯ МОДЕЛЬ

        if (
            downloadId == NO_DOWNLOAD_ID &&
            downloadGateway.hasValidModel()
        ) {
            return@withContext true
        }

        // ARCHIVE INTEGRITY / ЦЕЛОСТНОСТЬ АРХИВА

        val archive = try {
            if (downloadId == NO_DOWNLOAD_ID) downloadGateway.getModelFile()
            else downloadGateway.getDownloadFile(downloadId)
        } catch (_: FileNotFoundException) {
            return@withContext false
        }

        val identity = FileIntegrityVerifier.identityOf(archive) ?: return@withContext false
        if (
            !FileIntegrityVerifier.matches(
                archive,
                VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES,
                VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SHA256,
                checkActive,
            )
        ) {
            return@withContext false
        }

        // EXTRACTION / РАСПАКОВКА

        val temp = temporaryDirectory(downloadId)

        checkActive()
        if (!FileTreeDeleter.deleteIfExists(temp)) {
            throw IOException("Cannot clear extraction staging")
        }

        if (!SafeZipExtractor.extract(archive, temp, checkActive)) {
            return@withContext false
        }

        val root = File(
            temp,
            VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_ROOT_DIRECTORY_NAME,
        )

        if (!VoskRuSmallDownloadGateway.isValidVoskModelDirectory(root)) {
            return@withContext false
        }

        checkActive()

        // PUBLICATION / ПУБЛИКАЦИЯ МОДЕЛИ

        store.runIfMatches(downloadId) {
            jobContext.ensureActive()
            if (FileIntegrityVerifier.identityOf(archive) != identity) return@runIfMatches false
            // Существующую пригодную модель не заменяем.
            if (downloadGateway.hasValidModel()) {
                return@runIfMatches true
            }

            VoskDirectoryInstaller.publish(
                root,
                finalDirectory,
                backup,
            )
        }
    }

    // VALIDATION / ПРОВЕРКА УСТАНОВКИ

    /**
     * Проверяет пригодность установленной модели.
     *
     * Выполняет проверку gateway на [Dispatchers.IO].
     *
     * @since 0.4
     */
    override suspend fun hasValidInstallation(): Boolean {
        return withContext(Dispatchers.IO) {
            downloadGateway.hasValidModel()
        }
    }

    /**
     * Возвращает текущий снимок системной загрузки.
     *
     * @since 0.4
     */
    override fun queryDownloadSnapshot(
        downloadId: Long,
    ): OKxDownloadTaskSnapshot? {
        return downloadGateway.querySnapshotBy(downloadId)
    }

    // FILE PATHS / ПУТИ К АРТЕФАКТАМ

    /**
     * Возвращает абсолютный путь к директории установленной Vosk.
     *
     * @since 0.4
     */
    override fun getInstalledPath(): String {
        return downloadGateway.getModelDirectory().absolutePath
    }

    /**
     * Возвращает путь к сохранённым WAV-командам.
     *
     * Эти файлы сохраняются между неудачными попытками установки.
     *
     * @since 0.4
     */
    fun getVoskSavedVoicesDirPath(): String {
        return downloadGateway.getSavedVoicesDirectory().absolutePath
    }

    // STAGING PATHS / ВРЕМЕННЫЕ ДИРЕКТОРИИ

    /**
     * Возвращает директорию распаковки конкретной задачи.
     */
    private fun temporaryDirectory(id: Long): File {
        return File(
            downloadGateway.getModelDirectory().parentFile,
            ".vosk-installing-$id",
        )
    }

    /**
     * Возвращает путь к резервной директории модели.
     */
    private fun backupDirectory(): File {
        return File(
            downloadGateway.getModelDirectory().parentFile,
            ".vosk-backup",
        )
    }

    // CLEANUP / ОЧИСТКА

    /**
     * Удаляет временные артефакты указанной загрузки.
     *
     * Не удаляет установленную модель и backup.
     */
    private fun cleanup(id: Long, cancelled: Boolean) {
        if (!FileTreeDeleter.deleteIfExists(temporaryDirectory(id))) {
            throw IOException("Cannot clear extraction staging")
        }
        if (id != NO_DOWNLOAD_ID && !downloadGateway.deleteDownloadArtifacts(id)) {
            throw IOException("Cannot clear download staging")
        }
        if (cancelled && id != NO_DOWNLOAD_ID) downloadGateway.cancelBy(id)
    }
}
