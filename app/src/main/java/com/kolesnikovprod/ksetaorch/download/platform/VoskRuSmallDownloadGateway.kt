package com.kolesnikovprod.ksetaorch.download.platform

import com.kolesnikovprod.ksetaorch.download.contracts.OKxDownloadGateway
import com.kolesnikovprod.ksetaorch.download.domain.data.ModelArtifactSpec
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTaskSnapshot
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.zip.ZipFile

/**
 * **Android-реализация [OKxDownloadGateway] для русской Vosk SMALL-модели.**
 *
 * Управляет загрузкой ZIP-архива, получением состояния DownloadManager
 * и проверкой наличия артефактов.
 *
 * Распаковку архива и публикацию установленной модели выполняет
 * соответствующий use case.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
internal class VoskRuSmallDownloadGateway(
    context: android.content.Context,
    override var allowOverMeteredNetwork: Boolean = false,
    override var allowOverRoaming: Boolean = false,
) : OKxDownloadGateway {

    private val backend = AndroidModelDownloadBackend(
        appContext = context.applicationContext,
    )

    private val artifact = ModelArtifactSpec(
        url = VOSK_RU_SMALL_URL,
        localFileName = VOSK_RU_SMALL_ARCHIVE_FILE_NAME,
        storageDirectoryName = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
        expectedSizeBytes = VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES,
        expectedSha256 = VOSK_RU_SMALL_ARCHIVE_SHA256,
    )

    // DOWNLOAD / ЗАГРУЗКА

    /**
     * Создаёт задачу загрузки Vosk ZIP-архива во временный файл.
     *
     * @return ID новой системной задачи загрузки.
     * @since 0.2
     */
    override fun enqueue(): Long {
        return backend.enqueueNew(
            url                     = VOSK_RU_SMALL_URL,
            fileName                = artifact.stagingFileName(),
            modelNameAsDirectory    = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
            allowOverMeteredNetwork = allowOverMeteredNetwork,
            allowOverRoaming        = allowOverRoaming,
            expectedSizeBytes       = VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES,
            extraRequiredBytes      = 256L * 1024L * 1024L,
            displayName             = "Vosk Russian Small",
            staging                 = true,
        )
    }

    /**
     * Ищет существующую системную задачу загрузки Vosk.
     *
     * @since 0.2
     */
    override fun findExistingDownload(): Long? {
        return backend.findExistingDownload(artifact)
    }

    /**
     * Возвращает файл, связанный с указанной задачей загрузки.
     *
     * @since 0.2
     */
    override fun getDownloadFile(downloadId: Long): File {
        return backend.downloadFile(downloadId, artifact)
    }

    /**
     * Отменяет системную задачу загрузки.
     *
     * @since 0.2
     */
    override fun cancelBy(downloadId: Long) {
        backend.cancelBy(downloadId, artifact)
    }

    // SNAPSHOT / СОСТОЯНИЕ ЗАГРУЗКИ

    override fun querySnapshotBy(downloadId: Long): OKxDownloadTaskSnapshot? {
        return backend.querySnapshotBy(downloadId, artifact)
    }

    // FILE PATHS / ПУТИ К ФАЙЛАМ

    /**
     * Возвращает путь к основному ZIP-артефакту модели.
     *
     * @since 0.2
     */
    override fun getModelFilePath(): String {
        return backend.modelFilePath(
            modelNameAsDirectory = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
            fileName = VOSK_RU_SMALL_ARCHIVE_FILE_NAME,
        )
    }

    /**
     * Возвращает путь к директории хранения Vosk.
     *
     * @since 0.2
     */
    override fun getModelDirectoryPath(): String {
        return backend.modelDirectoryPath(
            modelNameAsDirectory = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
        )
    }

    /**
     * Возвращает основной ZIP-файл модели.
     *
     * @since 0.2
     */
    override fun getModelFile(): File {
        return backend.getModelFile(
            modelNameAsDirectory = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
            fileName = VOSK_RU_SMALL_ARCHIVE_FILE_NAME,
        )
    }

    /**
     * Возвращает директорию хранения модели.
     *
     * @since 0.2
     */
    override fun getModelDirectory(): File {
        return backend.getModelDirectory(
            modelNameAsDirectory = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
        )
    }

    /**
     * Возвращает поддиректорию внутри хранилища модели.
     *
     * @since 0.2
     */
    override fun getModelSubdirectory(
        directoryName: String,
    ): File {
        return backend.getModelSubdirectory(
            modelNameAsDirectory = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
            directoryName = directoryName,
        )
    }

    // VALIDATION / ПРОВЕРКА АРТЕФАКТОВ

    /**
     * Проверяет наличие пригодного ZIP-архива или установленной модели.
     *
     * @since 0.2
     */
    override fun hasModelCandidate(): Boolean {
        val archiveFile = getModelFile()

        return isCompleteVoskArchive(archiveFile) || hasValidModel()
    }

    /**
     * Проверяет структуру установленной директории Vosk.
     *
     * @since 0.2
     */
    override fun hasValidModel(): Boolean {
        return isValidVoskModelDirectory(getModelDirectory())
    }

    // CLEANUP / ОЧИСТКА

    /**
     * Удаляет файлы, связанные с указанной задачей загрузки.
     *
     * @since 0.2
     */
    override fun deleteDownloadArtifacts(
        downloadId: Long,
    ): Boolean {
        return backend.deleteDownloadArtifacts(downloadId, artifact)
    }

    /**
     * Удаляет основной ZIP-артефакт модели.
     *
     * @since 0.2
     */
    override fun deleteModelFile(): Boolean {
        return backend.deleteModelFile(
            modelNameAsDirectory = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
            fileName = VOSK_RU_SMALL_ARCHIVE_FILE_NAME,
        )
    }

    /**
     * Удаляет указанную поддиректорию модели.
     *
     * @since 0.2
     */
    override fun deleteModelSubdirectory(
        directoryName: String,
    ): Boolean {
        return backend.deleteModelSubdirectory(
            modelNameAsDirectory = VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY,
            directoryName = directoryName,
        )
    }

    companion object {

        // ARTIFACT SPECIFICATION / СПЕЦИФИКАЦИЯ АРТЕФАКТА

        /**
         * Директория хранения Vosk внутри `models/`.
         *
         * @since 0.2
         */
        const val VOSK_RU_SMALL_MODEL_NAME_IN_DIRECTORY = "vosk"

        /**
         * URL закреплённой версии Vosk SMALL на Hugging Face.
         *
         * @since 0.2
         */
        const val VOSK_RU_SMALL_URL =
            "https://huggingface.co/rhasspy/vosk-models/resolve/" +
                    "e7ac2109d134b5f2404ba95389b2fb51916d4cab/ru/" +
                    "vosk-model-small-ru-0.22.zip"

        /**
         * Локальное имя скачиваемого ZIP-архива.
         *
         * @since 0.2
         */
        const val VOSK_RU_SMALL_ARCHIVE_FILE_NAME =
            "openksenax_vosk-model-small-ru-0.22.zip"

        /** Ожидаемый размер ZIP-архива в байтах. */
        const val VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES = 46_236_750L

        /** Ожидаемый SHA-256 ZIP-архива. */
        const val VOSK_RU_SMALL_ARCHIVE_SHA256 =
            "961d5ff98a17f4aa6de69864d0aa71fa5bac682301d2b5d17a3f24c5c99a46d4"

        /**
         * Корневая директория внутри ZIP-архива.
         *
         * @since 0.2
         */
        const val VOSK_RU_SMALL_ARCHIVE_ROOT_DIRECTORY_NAME =
            "vosk-model-small-ru-0.22"

        // MODEL VALIDATION / ПРОВЕРКА МОДЕЛИ

        /**
         * Проверяет минимально необходимую структуру установленной модели.
         *
         * Проверка не создаёт runtime-экземпляр `org.vosk.Model`.
         *
         * @since 0.2
         */
        fun isValidVoskModelDirectory(
            directory: File,
        ): Boolean {
            if (!Files.isDirectory(directory.toPath(), NOFOLLOW_LINKS)) {
                return false
            }

            val root = directory.canonicalFile.toPath()

            return VOSK_REQUIRED_MODEL_FILES.all { relativePath ->
                File(directory, relativePath).let { file ->
                    Files.isRegularFile(
                        file.toPath(),
                        NOFOLLOW_LINKS
                    ) &&
                            file.canonicalFile.toPath().startsWith(root) &&
                            file.length() > 0L
                }
            }
        }

        /**
         * Проверяет размер и обязательные записи ZIP-архива.
         *
         * Неполный архив без корректной ZIP-структуры не проходит проверку.
         */
        private fun isCompleteVoskArchive(
            archiveFile: File,
        ): Boolean {
            return !(!archiveFile.isFile ||
                    archiveFile.length() != VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES) && try {
                ZipFile(archiveFile).use { zipFile ->
                    VOSK_REQUIRED_MODEL_FILES.all { relativePath ->
                        val entry = zipFile.getEntry(
                            "$VOSK_RU_SMALL_ARCHIVE_ROOT_DIRECTORY_NAME/$relativePath"
                        )

                        entry != null && !entry.isDirectory
                    }
                }
            } catch (_: Exception) {
                false
            }
        }

        private val VOSK_REQUIRED_MODEL_FILES = listOf(
            "am/final.mdl",
            "conf/model.conf",
            "conf/mfcc.conf",
            "graph/HCLr.fst",
            "graph/Gr.fst",
            "ivector/final.dubm",
            "ivector/final.ie",
            "ivector/final.mat",
            "ivector/global_cmvn.stats",
            "ivector/online_cmvn.conf",
            "ivector/splice.conf",
        )
    }
}
