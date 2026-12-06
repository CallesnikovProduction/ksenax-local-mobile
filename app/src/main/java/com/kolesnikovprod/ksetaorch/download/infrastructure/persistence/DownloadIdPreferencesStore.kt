package com.kolesnikovprod.ksetaorch.download.infrastructure.persistence

import android.content.SharedPreferences
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadState
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallCheckState
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.domain.data.NO_DOWNLOAD_ID
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallFailure
import androidx.core.content.edit

/**
 * **Хранит идентификатор активной загрузки и терминальное состояние установки.**
 *
 * Изолирует ключи SharedPreferences от вызывающих компонентов.
 * Обеспечивает синхронизацию операций для одного install target,
 * восстановление legacy ID и проверку владения задачей.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
internal class DownloadIdPreferencesStore internal constructor(
    private val preferences: SharedPreferences,
    installTarget: OKxInstallTarget,
    legacyDownloadIdKey: String? = null,
) {

    /**
     * Создаёт хранилище на основе SharedPreferences приложения.
     *
     * @since 0.2
     */
    constructor(
        context: android.content.Context,
        installTarget: OKxInstallTarget,
        legacyDownloadIdKey: String? = null,
    ) : this(
        context.applicationContext.getSharedPreferences(
            DOWNLOAD_PREFERENCES_NAME,
            android.content.Context.MODE_PRIVATE,
        ),
        installTarget,
        legacyDownloadIdKey,
    )

    private val downloadIdKey = "${installTarget.id}_active_download_id"
    private val operationLock = operationLocks.computeIfAbsent(downloadIdKey) { Any() }

    private val legacyDownloadIdKeys = buildSet {
        if (installTarget == OKxInstallTarget.GEMMA_4_E2B) {
            add("active_model_download_id")
        }

        legacyDownloadIdKey?.let(::add)
    }

    private val terminalKey = "${installTarget.id}_terminal_outcome"
    private val failureKey = "${installTarget.id}_terminal_failure"
    private val preparationKey = "${installTarget.id}_terminal_preparation"
    private val candidateKey = "${installTarget.id}_terminal_candidate"
    private val validationKey = "${installTarget.id}_terminal_validation"
    private val pendingCleanupKey = "${installTarget.id}_pending_cleanup_id"

    private val terminalKeys = listOf(
        terminalKey,
        failureKey,
        preparationKey,
        candidateKey,
        validationKey,
    )

    private val ownedKeys = listOf(downloadIdKey, pendingCleanupKey) + legacyDownloadIdKeys + terminalKeys

    // OWNERSHIP / ВЛАДЕНИЕ ЗАГРУЗКОЙ

    /**
     * Возвращает сохранённый ID загрузки с учётом legacy-ключей.
     *
     * @since 0.2
     */
    fun get(): Long {
        return synchronized(operationLock) {
            getLocked()
        }
    }

    /**
     * Восстанавливает потерянный ID загрузки, если активный ID отсутствует.
     *
     * Поиск и сохранение выполняются под общей блокировкой target.
     * Некорректные восстановленные ID игнорируются.
     *
     * @since 0.4
     */
    fun recoverIfMissing(
        recoverDownload: () -> Long?,
    ): Long = synchronized(operationLock) {
        val current = getLocked()

        if (current != NO_DOWNLOAD_ID) {
            return@synchronized current
        }

        check(pendingCleanupIdLocked() == null) { "Model download cleanup is pending" }
        val recovered = recoverDownload()
            ?.takeIf { it > 0L }
            ?: return@synchronized NO_DOWNLOAD_ID

        saveLocked(recovered)
        recovered
    }

    /**
     * Возвращает существующий ID или создаёт новую загрузку.
     *
     * @since 0.2
     */
    fun getOrCreate(
        createDownload: () -> Long,
    ): Long {
        return getOrCreate(
            createDownload,
            recoverDownload = { null },
        )
    }

    /**
     * Возвращает, восстанавливает или создаёт загрузку.
     *
     * Сначала использует сохранённый ID, затем ищет потерянную задачу.
     * Если восстановление невозможно, создаёт новую загрузку.
     * Ошибка сохранения не маскируется успешным результатом.
     *
     * @since 0.4
     */
    fun getOrCreate(
        createDownload: () -> Long,
        recoverDownload: () -> Long? = { null },
    ): Long {
        return synchronized(operationLock) {
            val existingDownloadId = getLocked()

            if (existingDownloadId > 0L) {
                return@synchronized existingDownloadId
            }

            check(pendingCleanupIdLocked() == null) { "Model download cleanup is pending" }
            val downloadId = recoverDownload()
                ?.takeIf { it > 0L }
                ?: createDownload()

            require(downloadId > 0L) {
                "DownloadManager returned a non-positive download ID"
            }

            saveLocked(downloadId)
            downloadId
        }
    }

    /**
     * Выполняет действие только при совпадении ожидаемого ID загрузки.
     *
     * Допускает [NO_DOWNLOAD_ID] для локального восстановления,
     * если активная загрузка не сохранена.
     *
     * @since 0.4
     */
    fun runIfMatches(
        expectedDownloadId: Long,
        action: () -> Boolean,
    ): Boolean {
        return synchronized(operationLock) {
            if (!matchesLocked(expectedDownloadId)) {
                return@synchronized false
            }

            action()
        }
    }

    // COMPLETION / ЗАВЕРШЕНИЕ

    /**
     * Сохраняет терминальный результат и снимает владение загрузкой.
     *
     * Записывает результат и намерение очистки до файловых операций.
     * При сбое очистка повторяется по сохранённому ID.
     *
     * @since 0.4
     */
    fun finishIfMatches(
        expectedDownloadId: Long,
        snapshot: OKxInstallSnapshot,
        cleanup: (() -> Unit)? = null,
    ): Boolean {
        return synchronized(operationLock) {
            if (!matchesLocked(expectedDownloadId) || pendingCleanupIdLocked() != null) {
                return@synchronized false
            }

            require(
                listOf(
                    snapshot.isInstalled,
                    snapshot.isInterrupted,
                    snapshot.isCancelled,
                ).count { it } == 1 &&
                        !snapshot.isDownloading &&
                        !snapshot.isValidating,
            ) {
                "A single terminal install outcome is required"
            }

            val outcome = when {
                snapshot.isInstalled -> "installed"
                snapshot.isCancelled -> "cancelled"
                else -> "failed"
            }

            commitLocked {
                remove(downloadIdKey)
                legacyDownloadIdKeys.forEach { remove(it) }

                putString(terminalKey, outcome)
                putString(failureKey, snapshot.failure?.name)
                putString(preparationKey, snapshot.preparationState.name)
                putString(candidateKey, snapshot.hasCandidate.name)
                putString(validationKey, snapshot.isValidInstallation.name)
                if (cleanup != null) {
                    putLong(pendingCleanupKey, expectedDownloadId)
                }
            }

            if (cleanup != null) {
                cleanup()
                commitLocked { remove(pendingCleanupKey) }
            }
            true
        }
    }

    /**
     * Повторяет идемпотентную очистку завершённой задачи после сбоя.
     *
     * @since 0.4
     */
    fun recoverPendingCleanup(
        cleanup: (downloadId: Long, cancelled: Boolean) -> Unit,
    ) {
        synchronized(operationLock) {
            val id = pendingCleanupIdLocked() ?: return
            cleanup(id, preferences.getString(terminalKey, null) == "cancelled")
            commitLocked { remove(pendingCleanupKey) }
        }
    }

    private fun pendingCleanupIdLocked(): Long? =
        preferences.getLong(pendingCleanupKey, 0L).takeUnless { it == 0L }

    /**
     * Восстанавливает последнее терминальное состояние установки.
     *
     * Промежуточный прогресс, скорость и другие временные поля
     * не восстанавливаются.
     *
     * @since 0.4
     */
    fun terminalSnapshot(): OKxInstallSnapshot? {
        return synchronized(operationLock) {
            val outcome = preferences.getString(terminalKey, null)

            if (outcome !in listOf("installed", "failed", "cancelled")) {
                return@synchronized null
            }

            val failureName = preferences.getString(failureKey, null)

            OKxInstallSnapshot(
                isInstalled = outcome == "installed",
                isInterrupted = outcome == "failed",
                isCancelled = outcome == "cancelled",
                preparationState = checkStateLocked(preparationKey),
                hasCandidate = checkStateLocked(candidateKey),
                isValidInstallation = checkStateLocked(validationKey),
                downloadProgress = if (outcome == "installed") 1f else 0f,
                downloadState = when (outcome) {
                    "installed" -> OKxDownloadState.SUCCESSFUL
                    "failed" -> OKxDownloadState.FAILED
                    else -> OKxDownloadState.UNKNOWN
                },
                failure = failureName?.let { name ->
                    OKxInstallFailure.entries.firstOrNull { it.name == name }
                        ?: OKxInstallFailure.UNKNOWN
                },
            )
        }
    }

    // CLEANUP / ОЧИСТКА

    /**
     * Выполняет очистку и удаляет сохранённое владение загрузкой.
     *
     * @since 0.2
     */
    fun clearWithCleanup(
        cleanup: () -> Unit,
    ) {
        synchronized(operationLock) {
            cleanup()
            clearLocked()
        }
    }

    /**
     * Очищает состояние только при совпадении ID загрузки.
     *
     * @since 0.4
     */
    fun clearWithCleanupIfMatches(
        expectedDownloadId: Long,
        cleanup: () -> Unit,
    ): Boolean {
        return synchronized(operationLock) {
            if (!matchesLocked(expectedDownloadId)) {
                return@synchronized false
            }

            cleanup()
            clearLocked()
            true
        }
    }

    /**
     * Удаляет сохранённое владение при совпадении ID загрузки.
     *
     * @since 0.4
     */
    fun clearIfMatches(
        expectedDownloadId: Long,
    ): Boolean {
        return synchronized(operationLock) {
            if (!matchesLocked(expectedDownloadId)) {
                return@synchronized false
            }

            clearLocked()
            true
        }
    }

    /**
     * Удаляет сохранённое владение загрузкой.
     *
     * @since 0.2
     */
    fun clear() {
        synchronized(operationLock) {
            clearLocked()
        }
    }

    // INTERNAL OPERATIONS / ВНУТРЕННИЕ ОПЕРАЦИИ

    /**
     * Читает ID загрузки с поддержкой legacy-ключей.
     */
    private fun getLocked(): Long {
        val targetDownloadId = preferences.getLong(
            downloadIdKey,
            NO_DOWNLOAD_ID,
        )

        if (targetDownloadId > 0L) {
            return targetDownloadId
        }

        return legacyDownloadIdKeys.asSequence()
            .map { preferences.getLong(it, NO_DOWNLOAD_ID) }
            .firstOrNull { it > 0L }
            ?: NO_DOWNLOAD_ID
    }

    /**
     * Проверяет владение загрузкой под блокировкой target.
     */
    private fun matchesLocked(
        expectedDownloadId: Long,
    ): Boolean {
        return (
                expectedDownloadId > 0L ||
                        expectedDownloadId == NO_DOWNLOAD_ID
                ) && getLocked() == expectedDownloadId
    }

    /**
     * Восстанавливает состояние проверки по сохранённому имени.
     */
    private fun checkStateLocked(
        key: String,
    ): OKxInstallCheckState {
        val name = preferences.getString(key, null)

        return OKxInstallCheckState.entries.firstOrNull {
            it.name == name
        } ?: OKxInstallCheckState.NON_CONFIRMED
    }

    /**
     * Сохраняет активный ID и очищает устаревшие состояния.
     */
    private fun saveLocked(
        downloadId: Long,
    ) {
        commitLocked {
            putLong(downloadIdKey, downloadId)
            legacyDownloadIdKeys.forEach { remove(it) }
            terminalKeys.forEach { remove(it) }
        }
    }

    /**
     * Удаляет текущий и legacy ID загрузки.
     */
    private fun clearLocked() {
        commitLocked {
            remove(downloadIdKey)
            legacyDownloadIdKeys.forEach { remove(it) }
        }
    }

    /**
     * Выполняет проверяемое сохранение с попыткой восстановления
     * прежних значений при ошибке.
     */
    private fun commitLocked(
        change: SharedPreferences.Editor.() -> Unit,
    ) {
        val previous = preferences.all.filterKeys { it in ownedKeys }

        if (!preferences.edit().apply(change).commit()) {
            // SharedPreferences обновляет память даже при ошибке записи на диск.
            // Откат ограничен ключами текущего target и остаётся best-effort.
            preferences.edit(commit = true) {

                ownedKeys.forEach { key ->
                    when (val value = previous[key]) {
                        is Long -> putLong(key, value)
                        is String -> putString(key, value)
                        else -> remove(key)
                    }
                }

            }

            error("Could not persist model download ownership or terminal outcome")
        }
    }

    private companion object {
        const val DOWNLOAD_PREFERENCES_NAME = "ksenax_download_preferences"

        val operationLocks = java.util.concurrent.ConcurrentHashMap<String, Any>()
    }
}
