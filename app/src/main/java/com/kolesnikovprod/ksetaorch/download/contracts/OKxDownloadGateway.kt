
package com.kolesnikovprod.ksetaorch.download.contracts

import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTaskSnapshot

/**
 * **Контракт управления загрузкой и локальными файлами выбранной модели.**
 *
 * Реализация определяет артефакт, его пути и правила проверки.
 * Постановка загрузки в очередь не означает установку модели.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
interface OKxDownloadGateway {

    // NETWORK POLICY / СЕТЕВАЯ ПОЛИТИКА

    /**
     * Разрешает новые загрузки через тарифицируемые сети.
     *
     * @since 0.2
     */
    var allowOverMeteredNetwork: Boolean

    /**
     * Разрешает новые загрузки в роуминге.
     *
     * @since 0.2
     */
    var allowOverRoaming: Boolean

    // DOWNLOAD / ЗАГРУЗКА

    /**
     * Ставит выбранную модель в очередь загрузки.
     *
     * @return системный идентификатор задачи, не подтверждающий установку.
     * @since 0.2
     */
    fun enqueue(): Long

    /**
     * Находит ранее созданную системную задачу загрузки.
     *
     * @since 0.4
     */
    fun findExistingDownload(): Long? = null

    /**
     * Возвращает доменный снимок состояния загрузки.
     *
     * @return снимок задачи или `null`, если она не найдена.
     * @since 0.2
     */
    fun querySnapshotBy(
        downloadId: Long
    ): OKxDownloadTaskSnapshot?

    // STORAGE PATHS / ПУТИ ХРАНЕНИЯ

    /**
     * Возвращает относительный путь к файлу модели.
     *
     * @since 0.2
     */
    fun getModelFilePath(): String

    /**
     * Возвращает относительный путь к директории модели.
     *
     * @since 0.2
     */
    fun getModelDirectoryPath(): String

    /**
     * Возвращает ожидаемый файл модели без проверки его существования.
     *
     * @since 0.2
     */
    fun getModelFile(): java.io.File

    /**
     * Возвращает директорию выбранной модели.
     *
     * @since 0.2
     */
    fun getModelDirectory(): java.io.File

    /**
     * Возвращает staging-файл задачи, отдельно от установленной модели.
     *
     * @since 0.4
     */
    fun getDownloadFile(
        downloadId: Long
    ): java.io.File = getModelFile()

    /**
     * Возвращает подпапку внутри директории модели.
     *
     * @since 0.2
     */
    fun getModelSubdirectory(directoryName: String): java.io.File

    /**
     * Возвращает директорию runtime-кэша модели.
     *
     * @since 0.2
     */
    fun getRuntimeCacheDirectory(): java.io.File {
        return getModelSubdirectory(RUNTIME_CACHE_DIRECTORY_NAME)
    }

    /**
     * Возвращает директорию сохранённых голосовых команд.
     *
     * @since 0.2
     */
    fun getSavedVoicesDirectory(): java.io.File {
        return getModelSubdirectory(SAVED_VOICES_DIRECTORY_NAME)
    }

    // INSTALLATION / УСТАНОВКА

    /**
     * Проверяет наличие непустого файла-кандидата без проверки целостности.
     *
     * @since 0.2
     */
    fun hasModelCandidate(): Boolean

    /**
     * Проверяет и публикует загруженный файл модели.
     *
     * Commit допускается только при сохранении владения задачей.
     *
     * @since 0.4
     */
    fun installDownloadedFile(
        downloadId: Long,
        checkActive: () -> Unit,
        commit: (() -> Boolean) -> Boolean,
    ): Boolean = hasModelCandidate()

    // VALIDATION / ПРОВЕРКА ЦЕЛОСТНОСТИ

    /**
     * Выполняет глубокую проверку целостности локальной модели.
     *
     * @since 0.2
     */
    fun hasValidModel(): Boolean

    /**
     * Проверяет целостность модели с поддержкой кооперативной отмены.
     *
     * @since 0.4
     */
    fun hasValidModel(
        checkActive: () -> Unit
    ): Boolean {
        checkActive()
        return hasValidModel()
    }

    // CANCELLATION / ОТМЕНА ЗАГРУЗКИ

    /**
     * Отменяет системную задачу загрузки по идентификатору.
     *
     * @since 0.2
     */
    fun cancelBy(downloadId: Long)

    // REMOVAL AND CLEANSING / УДАЛЕНИЕ И ОЧИСТКА

    /**
     * Удаляет артефакты загрузки, не затрагивая установленную модель.
     *
     * @since 0.4
     */
    fun deleteDownloadArtifacts(
        downloadId: Long
    ): Boolean = true

    /**
     * Удаляет файл модели.
     *
     * @return `true`, если файл удалён или уже отсутствует.
     * @since 0.2
     */
    fun deleteModelFile(): Boolean

    /**
     * Удаляет подпапку модели.
     *
     * @return `true`, если папка удалена или уже отсутствует.
     * @since 0.2
     */
    fun deleteModelSubdirectory(directoryName: String): Boolean

    /**
     * Удаляет директорию runtime-кэша модели.
     *
     * @since 0.2
     */
    fun deleteRuntimeCacheDirectory(): Boolean {
        return deleteModelSubdirectory(RUNTIME_CACHE_DIRECTORY_NAME)
    }

    // CONSTANTS / КОНСТАНТЫ

    companion object {

        /**
         * Имя директории runtime-кэша.
         *
         * @since 0.2
         */
        const val RUNTIME_CACHE_DIRECTORY_NAME = "runtime-cache"

        /**
         * Имя директории сохранённых голосовых команд.
         *
         * @since 0.2
         */
        const val SAVED_VOICES_DIRECTORY_NAME = "saved-voices"
    }
}
