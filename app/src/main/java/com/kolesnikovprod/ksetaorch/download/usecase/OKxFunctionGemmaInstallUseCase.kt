package com.kolesnikovprod.ksetaorch.download.usecase

import com.kolesnikovprod.ksetaorch.download.contracts.OKxDownloadGateway
import com.kolesnikovprod.ksetaorch.download.contracts.OKxModelInstallUseCase
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.platform.FunctionGemmaDownloadGateway

/**
 * Use case загрузки и установки FunctionGemma 270M Mobile Actions.
 *
 * Предоставляет model-specific интерфейс для установки готового
 * Q8-артефакта `.litertlm`, предназначенного для локального выбора
 * Android-действий.
 *
 * Делегирует операции [OKxModelInstallUseCase] универсальному
 * [SingleFileInstallDelegate], связывая его с целевой моделью
 * [OKxInstallTarget.FUNCTION_GEMMA_270M].
 *
 * Поддерживает подмену [OKxDownloadGateway] для тестирования
 * и альтернативных реализаций загрузки.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
class OKxFunctionGemmaInstallUseCase private constructor(
    private val installer: SingleFileInstallDelegate,
) : OKxModelInstallUseCase by installer {

    // CONSTRUCTION / СОЗДАНИЕ USE CASE

    /**
     * Создаёт use case установки FunctionGemma.
     *
     * По умолчанию использует [FunctionGemmaDownloadGateway].
     * Переданный gateway позволяет заменить платформенную
     * реализацию без изменения логики делегата.
     *
     * @param context Android-контекст приложения или компонента.
     * @param downloadGateway gateway загрузки FunctionGemma.
     * @since 0.3
     */
    constructor(
        context: android.content.Context,
        downloadGateway: OKxDownloadGateway =
            FunctionGemmaDownloadGateway(context.applicationContext),
    ) : this(
        installer = SingleFileInstallDelegate(
            context         = context,
            installTarget   = OKxInstallTarget.FUNCTION_GEMMA_270M,
            downloadGateway = downloadGateway,
        ),
    )

    // RUNTIME ARTIFACTS / АРТЕФАКТЫ RUNTIME

    /**
     * Возвращает абсолютный путь к runtime-cache FunctionGemma.
     *
     * Делегирует получение пути [SingleFileInstallDelegate].
     * Не создаёт директорию и не проверяет её существование.
     *
     * @return абсолютный путь к директории runtime-cache.
     * @since 0.3
     */
    fun getRuntimeCachePath(): String {
        return installer.getRuntimeCachePath()
    }
}
