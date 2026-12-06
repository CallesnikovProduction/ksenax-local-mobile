package com.kolesnikovprod.ksetaorch.download.platform

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import androidx.core.net.toUri
import com.kolesnikovprod.ksetaorch.download.domain.data.ModelArtifactSpec
import com.kolesnikovprod.ksetaorch.download.domain.data.isModelArtifactUrl
import com.kolesnikovprod.ksetaorch.download.domain.data.isModelPathSegment
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadState
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTaskSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadWaitReason
import com.kolesnikovprod.ksetaorch.download.domain.transfer.DownloadTransferMetricsEstimator
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.FileIntegrityVerifier
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.FileTreeDeleter
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.URI
import java.nio.file.Files

/**
 * Android-backend для системных загрузок и хранения моделей.
 *
 * Инкапсулирует [DownloadManager], app-specific external storage,
 * работу с путями, состояниями загрузок и локальными артефактами.
 * Не зависит от конкретной модели: её параметры передаются в методы.
 *
 * Вызывающий код должен передавать application context.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
internal class AndroidModelDownloadBackend(
    private val appContext: Context,
) {

    /** Системный сервис управления загрузками. */
    private val downloadManager =
        appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    /** Оценивает скорость загрузки и оставшееся время по byte-снапшотам. */
    private val transferMetricsEstimator = DownloadTransferMetricsEstimator()

    // DOWNLOAD / ЗАГРУЗКА

    /**
     * Создаёт задачу загрузки через [DownloadManager].
     *
     * Проверяет HTTPS-адрес, доступность директории и свободное место.
     * Не проверяет целостность скачанного артефакта.
     *
     * @param url HTTPS-адрес артефакта без учётных данных.
     * @param fileName локальное имя файла.
     * @param modelNameAsDirectory директория модели внутри `models/`.
     * @param allowOverMeteredNetwork разрешение на тарифицируемую сеть.
     * @param allowOverRoaming разрешение на роуминг.
     * @param expectedSizeBytes ожидаемый размер для проверки свободного места.
     * @param displayName заголовок системной загрузки.
     * @param staging размещение во временной директории.
     * @param extraRequiredBytes дополнительный резерв свободного места.
     * @return системный идентификатор загрузки.
     * @since 0.2
     */
    fun enqueueNew(
        url: String,
        fileName: String,
        modelNameAsDirectory: String,
        allowOverMeteredNetwork: Boolean,
        allowOverRoaming: Boolean,
        expectedSizeBytes: Long = 0L,
        displayName: String = fileName,
        staging: Boolean = false,
        extraRequiredBytes: Long = 0L,
    ): Long {
        require(isModelArtifactUrl(url)) {
            "Model-URL must be HTTPS without credentials"
        }
        require(expectedSizeBytes >= 0L && extraRequiredBytes >= 0L) {
            "Model storage requirements must be non-negative"
        }
        if (extraRequiredBytes > Long.MAX_VALUE - expectedSizeBytes) {
            throw InsufficientModelStorageException()
        }
        val requiredBytes = expectedSizeBytes + extraRequiredBytes

        val directory = if (staging) {
            stagingDirectory(modelNameAsDirectory)
        } else {
            getModelDirectory(modelNameAsDirectory)
        }

        if ((!directory.isDirectory && !directory.mkdirs()) || !directory.canWrite()) {
            throw IOException("Model destination is not writable")
        }

        if (directory.usableSpace < requiredBytes) {
            throw InsufficientModelStorageException()
        }

        val relativePath = if (staging) {
            "${modelDirectoryPath("$STAGING_DIRECTORY_NAME-$modelNameAsDirectory")}/" +
                    requireSafePathSegment(fileName, "fileName")
        } else {
            modelFilePath(modelNameAsDirectory, fileName)
        }

        val request = DownloadManager.Request(url.toUri())
            .setTitle(displayName)
            .setDescription("OpenKsenax: downloading model")
            .setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            .setAllowedOverMetered(allowOverMeteredNetwork)
            .setAllowedOverRoaming(allowOverRoaming)
            .setDestinationInExternalFilesDir(
                appContext,
                null,
                relativePath,
            )

        return downloadManager.enqueue(request)
    }

    /**
     * Возвращает файл, принадлежащий указанной задаче загрузки.
     *
     * Проверяет URL источника и расположение файла. Допускает
     * staging-директорию или legacy-путь установленной модели.
     *
     * @since 0.2
     */
    fun downloadFile(downloadId: Long, artifact: ModelArtifactSpec): File {
        queryById(downloadId).use { cursor ->
            if (!cursor.moveToFirst()) throw FileNotFoundException("Download task missing")
            return cursor.ownedDestination(artifact)
                ?: throw SecurityException("Download identity or destination changed")
        }
    }

    /**
     * Ищет существующую загрузку указанного артефакта.
     *
     * Пропускает неуспешные задачи и завершённые legacy-загрузки,
     * которые больше не должны использоваться как staging.
     *
     * @return ID подходящей задачи либо `null`.
     * @since 0.2
     */
    fun findExistingDownload(artifact: ModelArtifactSpec): Long? {
        val staging = stagingDirectory(artifact.storageDirectoryName)
        val rows = downloadManager.query(DownloadManager.Query())
            ?: throw IOException("Download provider unavailable")
        var newestId: Long? = null
        rows.use { cursor ->
            while (cursor.moveToNext()) {
                val state = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                if (state == DownloadManager.STATUS_FAILED) continue

                val candidate = cursor.ownedDestination(artifact) ?: continue
                if (state == DownloadManager.STATUS_SUCCESSFUL &&
                    (candidate.parentFile != staging || !candidate.isFile)
                ) {
                    continue
                }

                val id = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                if (id > (newestId ?: 0L)) newestId = id
            }
        }
        return newestId
    }

    /**
     * Удаляет временный файл указанной загрузки.
     *
     * Не удаляет артефакты за пределами staging-директории,
     * включая установленный файл legacy-задачи.
     *
     * @since 0.2
     */
    fun deleteDownloadArtifacts(downloadId: Long, artifact: ModelArtifactSpec): Boolean {
        queryById(downloadId).use { cursor ->
            if (!cursor.moveToFirst()) return true
            val file = cursor.ownedDestination(artifact) ?: return true
            if (file.parentFile != stagingDirectory(artifact.storageDirectoryName)) return true
            if (!FileTreeDeleter.deleteIfExists(file)) return false
        }
        removeDownload(downloadId)
        return true
    }

    // DOWNLOAD STATE / СОСТОЯНИЕ ЗАГРУЗКИ

    /**
     * Отменяет системную загрузку.
     *
     * Не удаляет завершённую legacy-задачу, если её destination
     * указывает на установленный runtime-файл.
     *
     * @since 0.2
     */
    fun cancelBy(downloadId: Long, artifact: ModelArtifactSpec) {
        queryById(downloadId).use { cursor ->
            if (!cursor.moveToFirst()) return
            val file = cursor.ownedDestination(artifact) ?: return
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            if (file.parentFile != stagingDirectory(artifact.storageDirectoryName) &&
                (status == DownloadManager.STATUS_SUCCESSFUL || file.length() == artifact.expectedSizeBytes)
            ) return
        }
        removeDownload(downloadId)
    }

    private fun removeDownload(downloadId: Long) {
        if (downloadManager.remove(downloadId) == 0) {
            queryById(downloadId).use { cursor ->
                if (cursor.moveToFirst()) throw IOException("Download provider did not remove the task")
            }
        }
    }

    private fun queryById(downloadId: Long): Cursor =
        downloadManager.query(DownloadManager.Query().setFilterById(downloadId))
            ?: throw IOException("Download provider unavailable")

    private fun Cursor.ownedDestination(artifact: ModelArtifactSpec): File? {
        if (getString(getColumnIndexOrThrow(DownloadManager.COLUMN_URI)) != artifact.url) return null
        val localUri = localDestinationUri() ?: return null
        val rawFile = try {
            File(URI(localUri))
        } catch (_: IllegalArgumentException) {
            return null
        } catch (_: java.net.URISyntaxException) {
            return null
        }
        if (Files.isSymbolicLink(rawFile.toPath())) return null

        val file = rawFile.canonicalFile
        val staging = stagingDirectory(artifact.storageDirectoryName)
        val legacy = getModelFile(artifact.storageDirectoryName, artifact.localFileName)
        return file.takeIf {
            it == legacy || (it.parentFile == staging && artifact.ownsStagingFileName(it.name))
        }
    }

    private fun Cursor.localDestinationUri(): String? =
        getString(getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
            // AOSP stores the request destination in the hint until a file is opened.
            ?: getColumnIndex("hint").takeIf { it >= 0 }?.let(::getString)

    /**
     * Получает состояние системной задачи и преобразует его
     * в доменный [OKxDownloadTaskSnapshot].
     *
     * Возвращает `null`, если задача отсутствует. Недоступность
     * провайдера и отсутствие обязательной status-колонки
     * приводят к [IOException].
     *
     * @since 0.2
     */
    fun querySnapshotBy(
        downloadId: Long,
        artifact: ModelArtifactSpec? = null,
    ): OKxDownloadTaskSnapshot? {
        queryById(downloadId).use {
            if (!it.moveToFirst()) return null

            val statusColumnIndex =
                it.getColumnIndex(DownloadManager.COLUMN_STATUS)

            if (statusColumnIndex < 0) {
                throw IOException("Download provider status unavailable")
            }

            val status = it.getInt(statusColumnIndex)

            if (artifact != null &&
                (it.getString(it.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)) != artifact.url ||
                    ((status == DownloadManager.STATUS_SUCCESSFUL || it.localDestinationUri() != null) &&
                        it.ownedDestination(artifact) == null))
            ) {
                return OKxDownloadTaskSnapshot(0f, OKxDownloadState.FAILED, reasonCode = -2)
            }

            val rawDownloadedBytes = it.getLongOrDefault(
                columnName = DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR,
                defaultValue = 0L,
            )

            val rawTotalBytes = it.getLongOrDefault(
                columnName = DownloadManager.COLUMN_TOTAL_SIZE_BYTES,
                defaultValue = -1L,
            )

            val reasonCode = it.getIntOrNull(DownloadManager.COLUMN_REASON)
            val currentState = status.toKsenaxDownloadState()

            val waitReason = if (currentState == OKxDownloadState.PAUSED) {
                reasonCode.toKsenaxDownloadWaitReason()
            } else {
                null
            }

            val totalBytes = when {
                rawTotalBytes > 0L -> rawTotalBytes

                currentState == OKxDownloadState.SUCCESSFUL &&
                        rawDownloadedBytes > 0L -> rawDownloadedBytes

                else -> null
            }

            val downloadedBytes = when {
                currentState == OKxDownloadState.SUCCESSFUL &&
                        totalBytes != null -> totalBytes

                else -> rawDownloadedBytes.coerceAtLeast(0L)
            }

            val progress = when {
                currentState == OKxDownloadState.SUCCESSFUL -> 1f

                totalBytes != null -> {
                    (downloadedBytes.toFloat() / totalBytes.toFloat())
                        .coerceIn(0f, 1f)
                }

                else -> 0f
            }

            val transferMetrics = transferMetricsEstimator.estimate(
                downloadId = downloadId,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
            )

            return OKxDownloadTaskSnapshot(
                progress = progress,
                state = currentState,
                reasonCode = reasonCode,
                waitReason = waitReason,
                transferMetrics = transferMetrics,
            )
        }
    }

    // FILE PATHS / ПУТИ К ФАЙЛАМ

    /**
     * Возвращает относительный путь к файлу внутри `models/`.
     *
     * @since 0.2
     */
    fun modelFilePath(
        modelNameAsDirectory: String,
        fileName: String,
    ): String {
        val safeFileName = requireSafePathSegment(fileName, "fileName")
        return "${modelDirectoryPath(modelNameAsDirectory)}/$safeFileName"
    }

    /**
     * Возвращает относительный путь к директории модели.
     *
     * @since 0.2
     */
    fun modelDirectoryPath(modelNameAsDirectory: String): String {
        val safeDirectoryName = requireSafePathSegment(
            value = modelNameAsDirectory,
            argumentName = "modelNameAsDirectory",
        )

        return "models/$safeDirectoryName"
    }

    /**
     * Возвращает главный runtime-файл модели без проверки его наличия.
     *
     * @since 0.2
     */
    fun getModelFile(
        modelNameAsDirectory: String,
        fileName: String,
    ): File {
        val safeFileName = requireSafePathSegment(fileName, "fileName")

        return resolveSafeChild(
            parent = getModelDirectory(modelNameAsDirectory),
            childName = safeFileName,
        )
    }

    /**
     * Возвращает директорию модели в app-specific external storage.
     *
     * Не создаёт директорию.
     *
     * @since 0.2
     */
    fun getModelDirectory(modelNameAsDirectory: String): File {
        val externalFilesDirectory =
            checkNotNull(appContext.getExternalFilesDir(null)) {
                "App-specific external storage is unavailable"
            }

        val modelsDirectory = resolveSafeChild(
            parent = externalFilesDirectory,
            childName = MODELS_DIRECTORY_NAME,
        )

        return resolveSafeChild(
            parent = modelsDirectory,
            childName = requireSafePathSegment(
                modelNameAsDirectory,
                "modelNameAsDirectory",
            ),
        )
    }

    /**
     * Возвращает поддиректорию модели без её создания.
     *
     * @since 0.2
     */
    fun getModelSubdirectory(
        modelNameAsDirectory: String,
        directoryName: String,
    ): File {
        val safeDirectoryName = requireSafePathSegment(
            value = directoryName,
            argumentName = "directoryName",
        )

        return resolveSafeChild(
            parent = getModelDirectory(modelNameAsDirectory),
            childName = safeDirectoryName,
        )
    }

    // VALIDATION / ПРОВЕРКА АРТЕФАКТОВ

    /**
     * Проверяет наличие непустого файла по финальному пути модели.
     *
     * Не проверяет размер и SHA-256.
     *
     * @since 0.2
     */
    fun hasModelCandidate(
        modelNameAsDirectory: String,
        fileName: String,
    ): Boolean {
        val modelFile = getModelFile(
            modelNameAsDirectory = modelNameAsDirectory,
            fileName = fileName,
        )

        return modelFile.exists() && modelFile.length() > 0L
    }

    /**
     * Проверяет размер и SHA-256 установленного файла.
     *
     * @param checkActive callback проверки актуальности операции.
     * @return `true`, если файл соответствует ожидаемому артефакту.
     * @since 0.2
     */
    fun hasValidModelFile(
        modelNameAsDirectory: String,
        fileName: String,
        expectedSizeBytes: Long,
        expectedSha256: String,
        checkActive: () -> Unit = {},
    ): Boolean {
        val modelFile = getModelFile(
            modelNameAsDirectory = modelNameAsDirectory,
            fileName = fileName,
        )

        return FileIntegrityVerifier.matches(
            file = modelFile,
            expectedSizeBytes = expectedSizeBytes,
            expectedSha256 = expectedSha256,
            checkActive = checkActive,
        )
    }

    // CLEANUP / ОЧИСТКА

    /**
     * Удаляет главный файл модели.
     *
     * Отсутствующий файл считается успешно удалённым.
     *
     * @since 0.2
     */
    fun deleteModelFile(
        modelNameAsDirectory: String,
        fileName: String,
    ): Boolean {
        val modelFile = getModelFile(
            modelNameAsDirectory = modelNameAsDirectory,
            fileName = fileName,
        )

        return !modelFile.exists() || modelFile.delete()
    }

    /**
     * Рекурсивно удаляет поддиректорию модели.
     *
     * Отсутствующая директория считается успешно удалённой.
     *
     * @since 0.2
     */
    fun deleteModelSubdirectory(
        modelNameAsDirectory: String,
        directoryName: String,
    ): Boolean {
        val subdirectory = getModelSubdirectory(
            modelNameAsDirectory = modelNameAsDirectory,
            directoryName = directoryName,
        )

        return !subdirectory.exists() || FileTreeDeleter.deleteIfExists(subdirectory)
    }

    // INTERNAL OPERATIONS / ВНУТРЕННИЕ ОПЕРАЦИИ

    /**
     * Возвращает staging-директорию указанной модели.
     */
    private fun stagingDirectory(directoryName: String): File {
        return getModelDirectory(
            "$STAGING_DIRECTORY_NAME-" +
                    requireSafePathSegment(directoryName, "directoryName")
        )
    }

    /**
     * Преобразует статус DownloadManager в доменное состояние.
     */
    private fun Int.toKsenaxDownloadState(): OKxDownloadState {
        return when (this) {
            DownloadManager.STATUS_PENDING -> OKxDownloadState.PENDING
            DownloadManager.STATUS_RUNNING -> OKxDownloadState.RUNNING
            DownloadManager.STATUS_PAUSED -> OKxDownloadState.PAUSED
            DownloadManager.STATUS_SUCCESSFUL -> OKxDownloadState.SUCCESSFUL
            DownloadManager.STATUS_FAILED -> OKxDownloadState.FAILED
            else -> OKxDownloadState.UNKNOWN
        }
    }

    /**
     * Преобразует системную причину паузы в доменную.
     */
    private fun Int?.toKsenaxDownloadWaitReason(): OKxDownloadWaitReason {
        return when (this) {
            DownloadManager.PAUSED_WAITING_TO_RETRY ->
                OKxDownloadWaitReason.WAITING_TO_RETRY

            DownloadManager.PAUSED_WAITING_FOR_NETWORK ->
                OKxDownloadWaitReason.WAITING_FOR_NETWORK

            DownloadManager.PAUSED_QUEUED_FOR_WIFI ->
                OKxDownloadWaitReason.WAITING_FOR_UNMETERED_NETWORK

            else ->
                OKxDownloadWaitReason.PAUSED_BY_SYSTEM
        }
    }

    /**
     * Читает Long из Cursor, подставляя значение по умолчанию
     * при отсутствии колонки или NULL.
     */
    private fun Cursor.getLongOrDefault(
        columnName: String,
        defaultValue: Long,
    ): Long {
        val columnIndex = getColumnIndex(columnName)

        return if (columnIndex >= 0 && !isNull(columnIndex)) {
            getLong(columnIndex)
        } else {
            defaultValue
        }
    }

    /**
     * Читает необязательное Int-значение из Cursor.
     */
    private fun Cursor.getIntOrNull(columnName: String): Int? {
        val columnIndex = getColumnIndex(columnName)

        return if (columnIndex >= 0 && !isNull(columnIndex)) {
            getInt(columnIndex)
        } else {
            null
        }
    }

    /**
     * Проверяет, что имя является одним безопасным сегментом пути.
     */
    private fun requireSafePathSegment(
        value: String,
        argumentName: String,
    ): String {
        require(isModelPathSegment(value)) {
            "$argumentName must be a single safe path segment"
        }

        return value
    }

    /**
     * Разрешает дочерний путь с проверкой символической ссылки
     * и выхода за пределы родительской директории.
     */
    private fun resolveSafeChild(
        parent: File,
        childName: String,
    ): File {
        val canonicalParent = parent.canonicalFile
        val child = File(canonicalParent, childName)

        require(!Files.isSymbolicLink(child.toPath())) {
            "Model path must not be a symbolic link"
        }

        val canonicalChild = child.canonicalFile
        val childPrefix = canonicalParent.path + File.separator

        require(canonicalChild.path.startsWith(childPrefix)) {
            "Resolved path must stay inside ${canonicalParent.path}"
        }

        return canonicalChild
    }

    private companion object {

        /** Общая директория хранения моделей. */
        const val MODELS_DIRECTORY_NAME = "models"

        /** Префикс временных директорий загрузки. */
        const val STAGING_DIRECTORY_NAME = ".downloads"
    }
}

/**
 * Ошибка предварительной проверки доступного места для модели.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal class InsufficientModelStorageException :
    IOException("Insufficient model storage")
