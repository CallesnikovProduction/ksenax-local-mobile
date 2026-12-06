package com.kolesnikovprod.ksetaorch.download.platform

import com.kolesnikovprod.ksetaorch.download.contracts.OKxDownloadGateway
import com.kolesnikovprod.ksetaorch.download.domain.data.ModelArtifactSpec
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTaskSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.ArtifactFileInstaller
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.FileIntegrityVerifier
import java.io.File

/**
 * **Базовый gateway для моделей, распространяемых одним runtime-файлом.**
 *
 * Реализует общий [OKxDownloadGateway] для артефактов, которые не требуют
 * распаковки или дополнительной обработки после загрузки.
 *
 * Конкретный наследник передаёт [ModelArtifactSpec], определяющую
 * источник загрузки, локальное имя, директорию, размер и SHA-256.
 *
 * Платформенные операции делегируются [AndroidModelDownloadBackend].
 * Проверка целостности выполняется перед публикацией файла.
 *
 * Все методы контракта объявлены `final`, чтобы наследники
 * не изменяли общий алгоритм загрузки и установки.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
internal abstract class SingleFileModelDownloadGateway(
    context: android.content.Context,
    private val artifact: ModelArtifactSpec,
    final override var allowOverMeteredNetwork: Boolean = false,
    final override var allowOverRoaming: Boolean = false,
) : OKxDownloadGateway {

    /**
     * Платформенный backend для операций загрузки и работы с файлами.
     *
     * @since 0.2
     */
    private val backend = AndroidModelDownloadBackend(
        context.applicationContext,
    )

    // DOWNLOAD / ЗАГРУЗКА

    /**
     * Создаёт задачу загрузки артефакта во временный staging-файл.
     *
     * @return идентификатор системной задачи загрузки.
     * @since 0.2
     */
    final override fun enqueue(): Long {
        return backend.enqueueNew(
            url = artifact.url,
            fileName = artifact.stagingFileName(),
            modelNameAsDirectory = artifact.storageDirectoryName,
            allowOverMeteredNetwork = allowOverMeteredNetwork,
            allowOverRoaming = allowOverRoaming,
            expectedSizeBytes = artifact.expectedSizeBytes,
            displayName = OKxInstallTarget.entries.firstOrNull {
                it.storageDirectoryName == artifact.storageDirectoryName
            }?.displayName ?: artifact.storageDirectoryName,
            staging = true,
        )
    }

    /**
     * Ищет существующую задачу загрузки указанного артефакта.
     *
     * @since 0.2
     */
    final override fun findExistingDownload(): Long? {
        return backend.findExistingDownload(artifact)
    }

    /**
     * Возвращает файл, связанный с системной задачей загрузки.
     *
     * @since 0.2
     */
    final override fun getDownloadFile(downloadId: Long): File {
        return backend.downloadFile(downloadId, artifact)
    }

    /**
     * Отменяет системную задачу загрузки.
     *
     * @since 0.2
     */
    final override fun cancelBy(downloadId: Long) {
        backend.cancelBy(downloadId, artifact)
    }

    // SNAPSHOT / СОСТОЯНИЕ ЗАГРУЗКИ

    /**
     * Получает актуальный снимок состояния задачи загрузки.
     *
     * @since 0.2
     */
    final override fun querySnapshotBy(
        downloadId: Long,
    ): OKxDownloadTaskSnapshot? {
        return backend.querySnapshotBy(
            downloadId,
            artifact,
        )
    }

    // INSTALLATION / УСТАНОВКА

    /**
     * Проверяет загруженный файл и публикует его как установленную модель.
     *
     * Проверяет размер и SHA-256 кандидата, затем вызывает [commit]
     * для контролируемого переноса файла в финальное расположение.
     *
     * Если кандидат отсутствует, но установленная модель уже валидна,
     * возвращает успешный результат.
     *
     * @param downloadId идентификатор задачи загрузки.
     * @param checkActive проверка актуальности операции.
     * @param commit выполняет публикацию с учётом владения установкой.
     * @return `true`, если модель установлена или уже валидна.
     *
     * @since 0.2
     */
    final override fun installDownloadedFile(
        downloadId: Long,
        checkActive: () -> Unit,
        commit: (() -> Boolean) -> Boolean,
    ): Boolean {
        val candidate = getDownloadFile(downloadId)

        if (!candidate.exists() && hasValidModel(checkActive)) {
            return true
        }

        val identity = FileIntegrityVerifier.identityOf(candidate) ?: return false
        if (
            !FileIntegrityVerifier.matches(
                candidate,
                artifact.expectedSizeBytes,
                artifact.expectedSha256,
                checkActive,
            )
        ) {
            return false
        }

        checkActive()

        return commit {
            if (FileIntegrityVerifier.identityOf(candidate) != identity) return@commit false
            val installed = getModelFile()
            val parent = installed.parentFile ?: return@commit false

            if (!parent.isDirectory && !parent.mkdirs()) {
                throw java.io.IOException(
                    "Cannot create model installation directory"
                )
            }

            if (candidate == installed) {
                true // Совместимость с существующей legacy-задачей.
            } else {
                ArtifactFileInstaller.promote(candidate, installed)
            }
        }
    }

    // FILE PATHS / ПУТИ К ФАЙЛАМ

    /**
     * Возвращает путь к финальному файлу модели.
     *
     * @since 0.2
     */
    final override fun getModelFilePath(): String {
        return backend.modelFilePath(
            modelNameAsDirectory = artifact.storageDirectoryName,
            fileName = artifact.localFileName,
        )
    }

    /**
     * Возвращает путь к директории хранения модели.
     *
     * @since 0.2
     */
    final override fun getModelDirectoryPath(): String {
        return backend.modelDirectoryPath(
            artifact.storageDirectoryName,
        )
    }

    /**
     * Возвращает финальный файл модели.
     *
     * @since 0.2
     */
    final override fun getModelFile(): File {
        return backend.getModelFile(
            modelNameAsDirectory = artifact.storageDirectoryName,
            fileName = artifact.localFileName,
        )
    }

    /**
     * Возвращает директорию хранения модели.
     *
     * @since 0.2
     */
    final override fun getModelDirectory(): File {
        return backend.getModelDirectory(
            artifact.storageDirectoryName,
        )
    }

    /**
     * Возвращает поддиректорию внутри хранилища модели.
     *
     * @since 0.2
     */
    final override fun getModelSubdirectory(
        directoryName: String,
    ): File {
        return backend.getModelSubdirectory(
            modelNameAsDirectory = artifact.storageDirectoryName,
            directoryName        = directoryName,
        )
    }

    // VALIDATION / ПРОВЕРКА АРТЕФАКТОВ

    /**
     * Проверяет наличие кандидата установки.
     *
     * @since 0.2
     */
    final override fun hasModelCandidate(): Boolean {
        return backend.hasModelCandidate(
            modelNameAsDirectory = artifact.storageDirectoryName,
            fileName             = artifact.localFileName,
        )
    }

    /**
     * Проверяет целостность установленного файла модели.
     *
     * @since 0.2
     */
    final override fun hasValidModel(): Boolean {
        return hasValidModel {}
    }

    /**
     * Проверяет целостность модели с контролем актуальности операции.
     *
     * @param checkActive проверка актуальности или отмены операции.
     * @since 0.2
     */
    final override fun hasValidModel(
        checkActive: () -> Unit,
    ): Boolean {
        return backend.hasValidModelFile(
            modelNameAsDirectory = artifact.storageDirectoryName,
            fileName             = artifact.localFileName,
            expectedSizeBytes    = artifact.expectedSizeBytes,
            expectedSha256       = artifact.expectedSha256,
            checkActive          = checkActive,
        )
    }

    // CLEANUP / ОЧИСТКА

    /**
     * Удаляет артефакты указанной задачи загрузки.
     *
     * @since 0.2
     */
    final override fun deleteDownloadArtifacts(
        downloadId: Long,
    ): Boolean {
        return backend.deleteDownloadArtifacts(downloadId, artifact)
    }

    /**
     * Удаляет финальный файл модели.
     *
     * @since 0.2
     */
    final override fun deleteModelFile(): Boolean {
        return backend.deleteModelFile(
            modelNameAsDirectory = artifact.storageDirectoryName,
            fileName             = artifact.localFileName,
        )
    }

    /**
     * Удаляет указанную поддиректорию модели.
     *
     * @since 0.2
     */
    final override fun deleteModelSubdirectory(
        directoryName: String,
    ): Boolean {
        return backend.deleteModelSubdirectory(
            modelNameAsDirectory = artifact.storageDirectoryName,
            directoryName        = directoryName,
        )
    }
}
