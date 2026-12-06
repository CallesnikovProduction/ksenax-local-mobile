package com.kolesnikovprod.ksetaorch.communication.model

import com.kolesnikovprod.ksetaorch.communication.model.internal.transcription.RussianVoiceTranscriptionPrompt
import com.kolesnikovprod.ksetaorch.communication.model.transcription.KsenaxVoiceTranscriptionPrompt
import kotlinx.coroutines.flow.Flow

/**
 * **Определяет контракт runtime-сессии локальной модели.**
 *
 * Управляет жизненным циклом модели, выполнением запросов, потоковой генерацией
 * и мультимодальным inference. Поддерживает независимые и постоянные диалоги.
 *
 * Не отвечает за обработку tool-call, применение политик, исполнение
 * инструментов и управление Android UI.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
interface OKxModelSession {

    /**
     * **Выполняет нативный вызов функций без их автоматического исполнения.**
     *
     * Создаёт независимый диалог с доступными функциями.
     * Неподдерживаемые реализации завершают вызов исключением.
     *
     * @param request запрос с определениями функций и параметрами генерации.
     * @return результат обработки функций моделью.
     * @throws UnsupportedOperationException если function calling не поддерживается.
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    suspend fun askFunctions(
        request: KsenaxModelFunctionRequest
    ): KsenaxModelFunctionResponse =
        throw UnsupportedOperationException(
            "This session does not support native function calls."
        )

    /**
     * **Предоставляет текущую конфигурацию модельного runtime.**
     *
     * Реализации с поддержкой [configureRuntime] должны возвращать
     * актуальную конфигурацию. По умолчанию используется [KsenaxModelRuntimeConfig.DEFAULT].
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    val runtimeConfig: KsenaxModelRuntimeConfig
        get() = KsenaxModelRuntimeConfig.DEFAULT

    /**
     * **Описывает поддерживаемые возможности модельной сессии.**
     *
     * Используется для проверки доступности операций, включая аудиовход.
     * Неподдерживаемые операции должны отклоняться до начала inference.
     *
     * Значение [KsenaxModelSessionCapabilities.UNKNOWN] сохраняет совместимость
     * с существующими fake-сессиями.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    val capabilities: KsenaxModelSessionCapabilities
        get() = KsenaxModelSessionCapabilities.UNKNOWN

    /**
     * **Инициализирует модельный runtime и необходимые ресурсы.**
     *
     * Подготавливает engine к выполнению запросов. Повторная инициализация
     * не должна пересоздавать уже активный engine без необходимости.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    suspend fun initializeEngine()

    /**
     * **Применяет новую конфигурацию модельного runtime.**
     *
     * Если параметры engine неизменяемы после создания, реализация должна
     * безопасно завершить текущий inference и пересоздать ресурсы при
     * следующей инициализации. Повторная конфигурация без изменений
     * не должна приводить к пересозданию engine.
     *
     * @param config новая конфигурация runtime.
     * @throws UnsupportedOperationException если настройка не поддерживается.
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    suspend fun configureRuntime(
        config: KsenaxModelRuntimeConfig
    ) {
        throw UnsupportedOperationException(
            "This model session does not support runtime configuration."
        )
    }

    /**
     * **Выполняет независимый запрос без сохранения истории диалога.**
     *
     * Использует одноразовую conversation с актуальными инструкциями
     * и параметрами запроса. Предназначен для агентной маршрутизации
     * и технических задач, требующих изоляции контекста.
     *
     * @param request параметры модельного запроса.
     * @return полный ответ модели.
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    suspend fun askStateless(
        request: KsenaxModelRequest
    ): KsenaxModelResponse

    /**
     * **Выполняет запрос с сохранением истории диалога.**
     *
     * Использует persistent conversation, сохраняющую контекст между
     * запросами до [resetPersistentConversation] или [close].
     * Предназначен для обычной переписки с моделью.
     *
     * @param request параметры модельного запроса.
     * @return полный ответ модели.
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    suspend fun askPersistent(
        request: KsenaxModelRequest
    ): KsenaxModelResponse

    /**
     * **Потоково генерирует ответ с сохранением истории диалога.**
     *
     * Возвращает холодный [Flow], запускающий генерацию при сборе.
     * Передаёт [KsenaxModelStreamEvent.TextDelta] и завершает успешную
     * генерацию событием [KsenaxModelStreamEvent.Completed].
     *
     * Отмена сборщика должна остановить генерацию. При необходимости
     * реализация сбрасывает неконсистентный контекст. Параметр
     * [KsenaxModelRequest.replacePersistentContext] требует замены
     * прежнего контекста перед новым запросом.
     *
     * @param request параметры потоковой генерации.
     * @return поток событий генерации.
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    fun streamPersistent(
        request: KsenaxModelRequest
    ): Flow<KsenaxModelStreamEvent>

    /**
     * **Потоково выполняет изолированный запрос без системной инструкции.**
     *
     * Каждый сбор [Flow] создаёт новую одноразовую conversation без
     * наследования истории. Используется для тестирования модели
     * в режиме TEMPORARIC_PATTERN.
     *
     * @param userText исходный текст запроса.
     * @return поток событий генерации.
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    fun streamEphemeral(
        userText: String
    ): Flow<KsenaxModelStreamEvent>

    /**
     * **Расшифровывает голосовое сообщение средствами локальной модели.**
     *
     * Выполняет мультимодальный inference с заданной инструкцией.
     * По умолчанию используется русскоязычный промпт.
     *
     * Доступность операции определяется [capabilities].
     * Запись аудио и управление микрофоном остаются вне ответственности сессии.
     *
     * @param voiceMessage аудиоданные для транскрипции.
     * @param prompt инструкция транскрипции.
     * @return результат обработки аудио моделью.
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    suspend fun transcribe(
        voiceMessage: KsenaxVoiceMessage,
        prompt: KsenaxVoiceTranscriptionPrompt = RussianVoiceTranscriptionPrompt,
    ): KsenaxModelResponse

    /**
     * **Сбрасывает историю постоянного диалога.**
     *
     * Очищает persistent conversation без выгрузки модельного engine,
     * позволяя начать новый диалог с уже загруженной моделью.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    suspend fun resetPersistentConversation()

    /**
     * **Завершает сессию и освобождает ресурсы модельного runtime.**
     *
     * Закрывает engine и связанные conversation, освобождая нативные
     * ресурсы. Повторное использование требует [initializeEngine].
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    suspend fun close()
}
