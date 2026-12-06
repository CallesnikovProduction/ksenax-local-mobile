package com.kolesnikovprod.ksetaorch.download.contracts

import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadPolicy
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTaskSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallFailure
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.domain.data.NO_DOWNLOAD_ID

/**
 * **Контракт жизненного цикла установки локальной модели.**
 *
 * Управляет загрузкой, восстановлением, очисткой и проверкой установки.
 * Используется UI и фоновыми процессами независимо от их жизненного цикла.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
interface OKxModelInstallUseCase {

    /**
     * Целевой артефакт установки.
     *
     * @since 0.2
     */
    val installTarget: OKxInstallTarget

    // DOWNLOAD / ЗАГРУЗКА

    /**
     * Запускает загрузку с заданной сетевой политикой и сохраняет её ID.
     *
     * @return идентификатор системной задачи загрузки.
     * @since 0.2
     */
    fun startDownloadAndSave(
        policy: OKxDownloadPolicy = OKxDownloadPolicy(),
    ): Long

    /**
     * Возвращает сохранённый ID загрузки или [NO_DOWNLOAD_ID].
     *
     * @since 0.2
     */
    fun getSavedDownloadId(): Long

    /**
     * Возвращает доменный снимок состояния системной загрузки.
     *
     * @since 0.2
     */
    fun queryDownloadSnapshot(
        downloadId: Long,
    ): OKxDownloadTaskSnapshot?

    // RECOVERY AND RECONCILIATION / ВОССТАНОВЛЕНИЕ И СВЕРКА

    /**
     * Восстанавливает сохранённое терминальное состояние установки.
     *
     * @since 0.4
     */
    fun persistedSnapshot(): OKxInstallSnapshot? = null

    /**
     * Сверяет сохранённую задачу с системной очередью и планирует проверку.
     *
     * @since 0.4
     */
    fun reconcileDownload(): Long = getSavedDownloadId()

    /**
     * Возобновляет очистку завершённой задачи перед обращением к очереди.
     * Выполняется вне главного потока.
     *
     * @since 0.4
     */
    fun recoverPendingCleanup() {}

    /**
     * Планирует фоновое восстановление без блокирующего provider IO.
     *
     * @since 0.4
     */
    fun scheduleReconciliation() {}

    // INSTALLATION / ПОДГОТОВКА И УСТАНОВКА

    /**
     * Проверяет наличие локального кандидата установки.
     *
     * Требует выполнения файловых операций вне главного потока.
     *
     * @since 0.2
     */
    suspend fun hasInstallCandidate(): Boolean

    /**
     * Подготавливает скачанный артефакт к использованию runtime.
     *
     * Может включать распаковку, перенос и очистку временных файлов.
     * Требует выполнения файловых операций вне главного потока.
     *
     * @since 0.2
     */
    suspend fun prepareInstallCandidate(): Boolean

    /**
     * Подготавливает кандидат с проверкой владельца задачи.
     *
     * Устаревшая задача не должна публиковать модель.
     *
     * @since 0.4
     */
    suspend fun prepareInstallCandidate(
        downloadId: Long,
    ): Boolean = prepareInstallCandidate()

    // VALIDATION AND RUNTIME / ПРОВЕРКА И ИСПОЛЬЗОВАНИЕ

    /**
     * Проверяет готовность установленной модели к работе.
     *
     * Отмена корутины пробрасывается; остальные ошибки означают
     * невалидную установку. Файловые операции выполняются вне главного потока.
     *
     * @since 0.2
     */
    suspend fun hasValidInstallation(): Boolean

    /**
     * Возвращает путь к установленной модели для runtime.
     *
     * @since 0.2
     */
    fun getInstalledPath(): String

    // CANCELLATION AND FAILURE / ОТМЕНА И ОШИБКИ

    /**
     * Отменяет загрузку по ID и очищает её артефакты.
     *
     * @since 0.2
     */
    fun cancelDownload(downloadId: Long)

    /**
     * Фиксирует ошибку и очищает staging только принадлежащей задачи.
     *
     * @since 0.4
     */
    fun failDownloadIfOwnedBy(
        downloadId: Long,
        failure: OKxInstallFailure,
    ): Boolean = clearArtifactsIfOwnedBy(downloadId)

    // REMOVAL AND CLEANSING / УДАЛЕНИЕ И ОЧИСТКА

    /**
     * Безусловно очищает сохранённый ID и локальные артефакты.
     *
     * Для асинхронных операций используйте [clearArtifactsIfOwnedBy].
     *
     * @since 0.2
     */
    fun clearArtifacts()

    /**
     * Очищает артефакты только при совпадении владельца задачи.
     *
     * Production-реализация должна выполнять проверку и очистку атомарно.
     *
     * @return `true`, если очистка принадлежала указанной задаче.
     * @since 0.4
     */
    fun clearArtifactsIfOwnedBy(downloadId: Long): Boolean {
        if (getSavedDownloadId() != downloadId) return false

        clearArtifacts()
        return true
    }

    /**
     * Безусловно удаляет сохранённый ID загрузки.
     *
     * Для асинхронных операций используйте [clearSavedDownloadIdIfOwnedBy].
     *
     * @since 0.2
     */
    fun clearSavedDownloadId()

    /**
     * Удаляет сохранённый ID только при совпадении владельца.
     *
     * Production-реализация должна выполнять проверку и удаление атомарно.
     *
     * @return `true`, если ID принадлежал указанной задаче.
     * @since 0.4
     */
    fun clearSavedDownloadIdIfOwnedBy(downloadId: Long): Boolean {
        if (getSavedDownloadId() != downloadId) return false

        clearSavedDownloadId()
        return true
    }

    /**
     * Запрашивает удаление локальной установки без изменения ID загрузки.
     *
     * В версии 0.4 удаление запрещено без подтверждения отсутствия
     * активных runtime- и install-операций.
     *
     * @return `false`, если безопасность удаления не подтверждена.
     * @since 0.2
     * @since 0.4 Ограничение удаления до подтверждения quiescence.
     */
    fun deleteLocalArtifacts(): Boolean
}
