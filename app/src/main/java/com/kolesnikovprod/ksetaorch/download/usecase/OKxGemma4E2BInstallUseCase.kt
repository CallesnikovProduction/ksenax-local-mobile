package com.kolesnikovprod.ksetaorch.download.usecase

import android.content.Context
import com.kolesnikovprod.ksetaorch.download.contracts.OKxDownloadGateway
import com.kolesnikovprod.ksetaorch.download.contracts.OKxModelInstallUseCase
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.platform.Gemma4E2BDownloadGateway

/**
 * Use case загрузки и установки основной модели Gemma 4 E2B.
 *
 * Предоставляет model-specific API для управления установкой,
 * получения путей к runtime-артефактам и очистки сохранённых голосов.
 *
 * Операции [OKxModelInstallUseCase] делегируются универсальному
 * [SingleFileInstallDelegate], настроенному для
 * [OKxInstallTarget.GEMMA_4_E2B].
 *
 * Поддерживает восстановление ранее сохранённого идентификатора
 * загрузки через legacy-ключ preferences.
 *
 * @property installer делегат установки single-file модели.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
class OKxGemma4E2BInstallUseCase private constructor(
    private val installer: SingleFileInstallDelegate,
) : OKxModelInstallUseCase by installer {

    // CONSTRUCTION / СОЗДАНИЕ USE CASE

    /**
     * Создаёт use case установки Gemma 4 E2B.
     *
     * По умолчанию использует [Gemma4E2BDownloadGateway].
     * Позволяет передать альтернативный gateway для тестирования.
     *
     * Сохраняет совместимость со старым ключом downloadId.
     *
     * @param context Android-контекст.
     * @param downloadGateway gateway загрузки модели.
     * @since 0.2
     */
    constructor(
        context: Context,
        downloadGateway: OKxDownloadGateway =
            Gemma4E2BDownloadGateway(context.applicationContext),
    ) : this(
        installer = SingleFileInstallDelegate(
            context             = context,
            installTarget       = OKxInstallTarget.GEMMA_4_E2B,
            downloadGateway     = downloadGateway,
            legacyDownloadIdKey = LEGACY_DOWNLOAD_ID_KEY,
        ),
    )

    // MODEL DELETION / УДАЛЕНИЕ МОДЕЛИ

    /**
     * Запрашивает удаление локальных артефактов Gemma 4 E2B.
     *
     * Делегирует операцию [deleteLocalArtifacts].
     * В текущей реализации делегат отказывает в удалении,
     * поскольку безопасность активных runtime-сессий
     * не подтверждена.
     *
     * @return `false` при текущей политике удаления.
     * @since 0.2
     */
    fun deleteGemma4E2BFile(): Boolean {
        return deleteLocalArtifacts()
    }

    // SAVED VOICES / СОХРАНЁННЫЕ ГОЛОСА

    /**
     * Запрашивает очистку сохранённых голосов Gemma.
     *
     * @throws IllegalStateException пока нельзя подтвердить отсутствие
     * активных обращений к сохранённым голосам.
     *
     * @since 0.2
     * @since 0.4 Отказ до предоставления эксклюзивного доступа к runtime.
     */
    fun clearGemma4E2BSavedVoices() {
        error("Saved voices cleanup requires exclusive runtime access")
    }

    // RUNTIME PATHS / ПУТИ К АРТЕФАКТАМ

    /**
     * Возвращает абсолютный путь к файлу модели Gemma 4 E2B.
     *
     * @since 0.2
     */
    fun getGemma4E2BModelPath(): String {
        return installer.getModelPath()
    }

    /**
     * Возвращает абсолютный путь к runtime-cache модели.
     *
     * @since 0.2
     */
    fun getGemma4E2BCacheDirPath(): String {
        return installer.getRuntimeCachePath()
    }

    /**
     * Возвращает абсолютный путь к сохранённым голосам.
     *
     * @since 0.2
     */
    fun getGemma4E2BSavedVoicesDirPath(): String {
        return installer.getSavedVoicesPath()
    }

    private companion object {

        // LEGACY PERSISTENCE / СОВМЕСТИМОСТЬ СО СТАРЫМИ ДАННЫМИ

        /**
         * Ключ downloadId из предыдущих версий приложения.
         *
         * Не изменять без отдельной миграции persistence.
         */
        const val LEGACY_DOWNLOAD_ID_KEY = "active_model_download_id"
    }
}
