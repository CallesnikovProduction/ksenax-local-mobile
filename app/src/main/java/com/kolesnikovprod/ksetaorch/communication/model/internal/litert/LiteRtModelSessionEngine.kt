package com.kolesnikovprod.ksetaorch.communication.model.internal.litert

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.tool
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelFunctionRequest
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelFunctionResponse
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelFunctionCall
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxLiteRtAudioBackend
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelRequest
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelContextBudget
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelResponse
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelAudioInputCapability
import com.kolesnikovprod.ksetaorch.communication.model.OKxModelSession
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelSessionCapabilities
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelRuntimeConfig
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelStreamEvent
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxModelTaskProfile
import com.kolesnikovprod.ksetaorch.communication.model.KsenaxVoiceMessage
import com.kolesnikovprod.ksetaorch.communication.model.transcription.KsenaxVoiceTranscriptionPrompt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File

/**
 * **Задаёт коэффициент перевода наносекунд в миллисекунды.**
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
private const val NANOSECONDS_PER_MILLISECOND = 1_000_000L

/**
 * **Реализует модельную сессию на базе LiteRT-LM.**
 *
 * Управляет Engine, persistent conversation и изолированными запросами.
 * Сериализует inference и не исполняет инструменты или UI-действия.
 *
 * @param modelPath путь к файлу модели `.litertlm`.
 * @param cacheDirPath директория кэша runtime.
 * @param audioBackend необязательный бэкенд аудиовхода.
 * @param initialRuntimeConfig исходная конфигурация runtime.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
internal class LiteRtModelSessionEngine(
    private val modelPath:    String,
    private val cacheDirPath: String,
    private val audioBackend: KsenaxLiteRtAudioBackend?,
    initialRuntimeConfig: KsenaxModelRuntimeConfig,
) : OKxModelSession {

    /**
     * **Хранит принятую конфигурацию runtime.**
     *
     * Обновляется при [configureRuntime] после освобождения прежнего Engine.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    @Volatile
    private var configuredRuntime: KsenaxModelRuntimeConfig = initialRuntimeConfig

    /**
     * **Возвращает текущую конфигурацию runtime.**
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override val runtimeConfig: KsenaxModelRuntimeConfig
        get() = configuredRuntime

    /**
     * **Объявляет поддержку аудиовхода в зависимости от бэкенда.**
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override val capabilities: KsenaxModelSessionCapabilities =
        KsenaxModelSessionCapabilities(
            audioInput = if (audioBackend == null) {
                KsenaxModelAudioInputCapability.UNSUPPORTED
            } else {
                KsenaxModelAudioInputCapability.SUPPORTED
            },
        )

    init {
        require(modelPath.isNotBlank()) {
            "modelPath must not be blank."
        }
        require(cacheDirPath.isNotBlank()) {
            "cacheDirPath must not be blank."
        }
    }

    /**
     * **Хранит загруженный экземпляр LiteRT-LM Engine.**
     *
     * Создаётся лениво и переиспользуется между запросами.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private var engine: Engine? = null

    /**
     * **Хранит conversation обычного чата с историей.**
     *
     * Технические one-shot запросы используют отдельные conversation.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private var activeConversation: Conversation? = null

    /**
     * **Запоминает системную инструкцию активного диалога.**
     *
     * Изменение инструкции требует новой persistent conversation.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private var activeConversationSystemInstruction: String? = null

    /**
     * **Сериализует доступ к persistent conversation.**
     *
     * Предотвращает одновременное изменение истории диалога.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private val convMutex = Mutex()

    /**
     * **Сериализует inference на одном Engine.**
     *
     * Исключает одновременную генерацию и модельную транскрипцию.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    private val inferenceMutex = Mutex()

    /**
     * **Защищает создание и закрытие Engine.**
     *
     * Предотвращает параллельную инициализацию модели.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private val engineMutex = Mutex()

    /**
     * **Подготавливает Engine к выполнению запросов.**
     *
     * Повторный вызов переиспользует уже загруженную модель.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override suspend fun initializeEngine() {
        // Публичный lifecycle-метод оставляет всю защиту от гонок в одном месте.
        initEngineIfNeeded()
    }

    /**
     * **Применяет конфигурацию после завершения текущих операций.**
     *
     * Сбрасывает conversation и Engine; повторная загрузка выполняется лениво.
     *
     * @param config новая конфигурация runtime.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override suspend fun configureRuntime(config: KsenaxModelRuntimeConfig) {
        if (configuredRuntime == config) return

        convMutex.withLock {
            inferenceMutex.withLock {
                engineMutex.withLock {
                    if (configuredRuntime == config) return

                    clearActiveConversation()
                    runCatching { engine?.close() }
                    engine = null
                    configuredRuntime = config
                }
            }
        }
    }

    /**
     * **Лениво создаёт и инициализирует LiteRT-LM Engine.**
     *
     * Проверяет пути и защищает загрузку [engineMutex].
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private suspend fun initEngineIfNeeded() {
        engineMutex.withLock {
            if (engine != null) return

            // LiteRT загружает модель и нативные ресурсы, поэтому уводим работу с caller thread.
            withContext(Dispatchers.Default) {
                if (engine != null) return@withContext

                validateEnginePaths()

                val newEngine = Engine(
                    EngineConfig(
                        modelPath = modelPath,
                        backend = Backend.CPU(),
                        audioBackend = audioBackend?.toLiteRtBackend(),
                        maxNumTokens = configuredRuntime.maxContextTokens,
                        cacheDir = cacheDirPath,
                    )
                )

                try {
                    newEngine.initialize()
                    engine = newEngine
                } catch (error: Throwable) {
                    runCatching { newEngine.close() }
                    throw error
                }
            }
        }
    }

    /**
     * **Выполняет изолированный запрос без истории.**
     *
     * Проверяет профиль и бюджет, затем создаёт одноразовую conversation.
     *
     * @param request запрос маршрутизатора, генерации текста или транскрипции.
     * @return полный ответ модели с задержкой.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override suspend fun askStateless(
        request: KsenaxModelRequest,
    ): KsenaxModelResponse {
        // Fail fast: CHAT не должен случайно попасть в one-shot conversation.
        validateStateless(request)
        requireInputMemoryBudget(request.systemInstruction, request.prompt)

        return inferenceMutex.withLock {
            requireInputMemoryBudget(request.systemInstruction, request.prompt)
            initEngineIfNeeded()
            withContext(Dispatchers.Default) {
                currentCoroutineContext().ensureActive()
                val startedAtNanos = System.nanoTime()
                val conversation = if (request.profile == KsenaxModelTaskProfile.ROUTER) {
                    NativeConversationFactory.create(requireNotNullEngine(), ConversationConfig(
                        systemInstruction = Contents.of(request.systemInstruction),
                        samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                        extraContext = mapOf("enable_thinking" to false),
                    ))
                } else createConversation(request.systemInstruction)
                val text = conversation.use { oneShotConversation ->
                    try {
                        currentCoroutineContext().ensureActive()
                        when (request.profile) {
                            KsenaxModelTaskProfile.ROUTER,
                            KsenaxModelTaskProfile.TEXT_GENERATION     -> {
                                val responseText = StringBuilder()
                                val responseGuard = ResponseSizeGuard(contextBudget())
                                oneShotConversation.sendMessageAsync(request.prompt)
                                    .collect { message ->
                                        val delta = message.toString()
                                        responseGuard.add(delta)
                                        message.channels.values.forEach(responseGuard::checkUnbuffered)
                                        responseText.append(delta)
                                    }
                                responseText.toString()
                            }

                            KsenaxModelTaskProfile.VOICE_TRANSCRIPTION -> {
                                val voiceMessage = requireNotNull(request.voiceMessage) {
                                    "VOICE_TRANSCRIPTION request must contain voiceMessage."
                                }
                                oneShotConversation.sendMessage(
                                    Contents.of(
                                        Content.AudioFile(voiceMessage.file.absolutePath),
                                        Content.Text(request.prompt),
                                    )
                                ).toString()
                            }

                            KsenaxModelTaskProfile.CHAT                -> {
                                error("CHAT profile must use askPersistent(), not askStateless().")
                            }
                        }
                    } catch (error: Throwable) {
                        runCatching { oneShotConversation.cancelProcess() }
                        throw error
                    }
                }
                val latencyMs = (System.nanoTime() - startedAtNanos) /
                        NANOSECONDS_PER_MILLISECOND

                KsenaxModelResponse(
                    text      = text.trim(),
                    latencyMs = latencyMs,
                    profile   = request.profile,
                )
            }
        }
    }

    /**
     * **Возвращает полный ответ из потокового persistent-запроса.**
     *
     * Собирает [streamPersistent] до завершающего события.
     *
     * @param request запрос обычного чата.
     * @return итоговый ответ модели.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override suspend fun askPersistent(
        request: KsenaxModelRequest,
    ): KsenaxModelResponse {
        var completedResponse: KsenaxModelResponse? = null

        streamPersistent(request).collect { event ->
            if (event is KsenaxModelStreamEvent.Completed) {
                completedResponse = event.response
            }
        }

        return checkNotNull(completedResponse) {
            "Persistent model stream completed without a final response."
        }
    }

    /**
     * **Потоково генерирует ответ с сохранением истории.**
     *
     * Изолирует доступ к conversation; при ошибке сбрасывает её состояние.
     *
     * @param request запрос обычного чата.
     * @return холодный поток текстовых фрагментов и итогового ответа.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override fun streamPersistent(
        request: KsenaxModelRequest,
    ): Flow<KsenaxModelStreamEvent> = flow {
        // Проверка и запуск engine происходят при collect, потому что Flow холодный.
        validatePersistent(request)
        requireInputMemoryBudget(request.systemInstruction, request.prompt)

        convMutex.withLock {
            inferenceMutex.withLock {
                // Flow мог быть собран до смены runtime config. Snapshot проверяется
                // на актуальном окне под тем же lock, что и configureRuntime.
                requireInputMemoryBudget(request.systemInstruction, request.prompt)
                if (request.replacePersistentContext) {
                    contextBudget().requireConservativeInput(
                        request.systemInstruction.toByteArray(Charsets.UTF_8).size.toLong() +
                                request.prompt.toByteArray(Charsets.UTF_8).size,
                    )
                }
                initEngineIfNeeded()
                currentCoroutineContext().ensureActive()
                val conversation = getOrCreateActiveConversation(request)
                val responseText = StringBuilder()
                val responseGuard = ResponseSizeGuard(contextBudget())
                val startedAtNanos = System.nanoTime()

                try {
                    currentCoroutineContext().ensureActive()
                    conversation.sendMessageAsync(request.prompt).collect { message ->
                        val textDelta = message.toString()
                        message.channels.values.forEach(responseGuard::checkUnbuffered)
                        if (textDelta.isNotEmpty()) {
                            responseGuard.add(textDelta)
                            responseText.append(textDelta)
                            emit(KsenaxModelStreamEvent.TextDelta(textDelta))
                        }
                    }
                } catch (error: Throwable) {
                    runCatching { conversation.cancelProcess() }
                    // LiteRT-LM 0.13.1 не гарантирует rollback незавершённого turn-а.
                    clearActiveConversation()
                    throw error
                }

                emit(
                    KsenaxModelStreamEvent.Completed(
                        response = KsenaxModelResponse(
                            text = responseText.toString().trim(),
                            latencyMs = (System.nanoTime() - startedAtNanos) /
                                    NANOSECONDS_PER_MILLISECOND,
                            profile = request.profile,
                        ),
                    )
                )
            }
        }
    }.flowOn(Dispatchers.Default)

    /**
     * **Выполняет нативный function calling без исполнения инструментов.**
     *
     * Создаёт отдельную conversation с ограниченной декодировкой и собирает tool calls.
     *
     * @param request инструкции и объявления функций.
     * @return обнаруженные вызовы и задержка обработки.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override suspend fun askFunctions(
        request: KsenaxModelFunctionRequest,
    ): KsenaxModelFunctionResponse = withContext(Dispatchers.Default) {
        val rawBytes = request.systemInstruction.toByteArray(Charsets.UTF_8).size.toLong() +
                request.userMessage.toByteArray(Charsets.UTF_8).size +
                request.functions.sumOf { declaration ->
                    declaration.name.toByteArray(Charsets.UTF_8).size.toLong() +
                            declaration.description.toByteArray(Charsets.UTF_8).size +
                            (declaration.parametersJson?.toByteArray(Charsets.UTF_8)?.size ?: 0)
                }
        contextBudget().requireInputPayload(rawBytes)
        inferenceMutex.withLock {
            contextBudget().requireInputPayload(rawBytes)
            initEngineIfNeeded()
            currentCoroutineContext().ensureActive()
            NativeConversationFactory.create(requireNotNullEngine(),
                ConversationConfig(
                    systemInstruction = Contents.of(request.systemInstruction),
                    tools = request.functions.map {
                        tool(FunctionCallAdapter(it))
                    },
                    automaticToolCalling = false,
                    samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                ),
                constrainedFunctions = true,
            ).use { conversation ->
                val started = System.nanoTime()
                val calls = mutableListOf<KsenaxModelFunctionCall>()
                val responseGuard = ResponseSizeGuard(contextBudget())
                try {
                    currentCoroutineContext().ensureActive()
                    conversation.sendMessageAsync(request.userMessage).collect { message ->
                        responseGuard.add(message.toString())
                        message.channels.values.forEach(responseGuard::checkUnbuffered)
                        calls += message.toolCalls.map { call ->
                            val arguments = call.arguments.toFunctionJson().toString()
                            responseGuard.add(call.name)
                            responseGuard.add(arguments)
                            KsenaxModelFunctionCall(call.name, arguments)
                        }
                    }
                    KsenaxModelFunctionResponse(calls, (System.nanoTime() - started) / NANOSECONDS_PER_MILLISECOND)
                } catch (error: Throwable) {
                    runCatching { conversation.cancelProcess() }
                    throw error
                }
            }
        }
    }

    /**
     * **Потоково обрабатывает текст без системной инструкции и истории.**
     *
     * Каждый сбор Flow создаёт и закрывает отдельную conversation.
     *
     * @param userText исходный пользовательский запрос.
     * @return поток событий генерации.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override fun streamEphemeral(
        userText: String,
    ): Flow<KsenaxModelStreamEvent> = flow {
        val normalizedText = userText.trim()
        require(normalizedText.isNotEmpty()) {
            "Ephemeral user text must not be blank."
        }
        requireInputMemoryBudget(normalizedText)
        inferenceMutex.withLock {
            requireInputMemoryBudget(normalizedText)
            initEngineIfNeeded()
            currentCoroutineContext().ensureActive()
            val conversation = NativeConversationFactory.create(requireNotNullEngine(),
                ConversationConfig(),
            )
            val responseText = StringBuilder()
            val responseGuard = ResponseSizeGuard(contextBudget())
            val startedAtNanos = System.nanoTime()

            try {
                currentCoroutineContext().ensureActive()
                conversation.sendMessageAsync(normalizedText).collect { message ->
                    val textDelta = message.toString()
                    message.channels.values.forEach(responseGuard::checkUnbuffered)
                    if (textDelta.isNotEmpty()) {
                        responseGuard.add(textDelta)
                        responseText.append(textDelta)
                        emit(KsenaxModelStreamEvent.TextDelta(textDelta))
                    }
                }
            } catch (error: Throwable) {
                runCatching { conversation.cancelProcess() }
                throw error
            } finally {
                runCatching { conversation.close() }
            }

            emit(
                KsenaxModelStreamEvent.Completed(
                    response = KsenaxModelResponse(
                        text = responseText.toString().trim(),
                        latencyMs = (System.nanoTime() - startedAtNanos) /
                                NANOSECONDS_PER_MILLISECOND,
                        profile = KsenaxModelTaskProfile.CHAT,
                    ),
                ),
            )
        }
    }.flowOn(Dispatchers.Default)

    /**
     * **Транскрибирует аудио через stateless inference.**
     *
     * Проверяет поддержку аудиовхода и формирует запрос транскрипции.
     *
     * @param voiceMessage аудиосообщение для распознавания.
     * @param prompt инструкции транскрипции.
     * @return текстовый результат модели.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override suspend fun transcribe(
        voiceMessage: KsenaxVoiceMessage,
        prompt      : KsenaxVoiceTranscriptionPrompt,
    ): KsenaxModelResponse {
        check(capabilities.supportsAudioInput) {
            "This model session has no audio backend and cannot transcribe voice messages."
        }
        // Транскрибация остаётся stateless: история чата не должна влиять на распознанный текст.
        return askStateless(
            KsenaxModelRequest(
                prompt            = prompt.userPrompt(),
                systemInstruction = prompt.systemInstruction(),
                profile           = KsenaxModelTaskProfile.VOICE_TRANSCRIPTION,
                voiceMessage      = voiceMessage,
            )
        )
    }

    /**
     * **Сбрасывает историю чата, сохраняя загруженный Engine.**
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override suspend fun resetPersistentConversation() {
        // Engine остаётся прогретым, очищается только chat history.
        convMutex.withLock {
            clearActiveConversation()
        }
    }

    /**
     * **Закрывает conversation и освобождает Engine.**
     *
     * Синхронизирует завершение с текущими запросами.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    override suspend fun close() {
        convMutex.withLock {
            inferenceMutex.withLock {
                engineMutex.withLock {
                    clearActiveConversation()
                    runCatching { engine?.close() }
                    engine = null
                }
            }
        }
    }

    /**
     * **Возвращает инициализированный Engine.**
     *
     * Отклоняет обращение, если модель ещё не загружена.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun requireNotNullEngine(): Engine = requireNotNull(engine) {
        "LiteRT-LM Engine is not initialized"
    }

    /**
     * **Создаёт бюджет контекста из текущей конфигурации.**
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    private fun contextBudget(): KsenaxModelContextBudget =
        KsenaxModelContextBudget.fromRuntime(configuredRuntime)

    /**
     * **Проверяет суммарный размер текстового ввода.**
     *
     * Использует консервативную оценку по UTF-8.
     *
     * @param parts текстовые части запроса.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    private fun requireInputMemoryBudget(vararg parts: String) {
        contextBudget().requireInputPayload(parts.sumOf {
            it.toByteArray(Charsets.UTF_8).size.toLong()
        })
    }

    /**
     * **Проверяет файл модели и доступность каталога кэша.**
     *
     * При необходимости создаёт каталог перед инициализацией Engine.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun validateEnginePaths() {
        val modelFile = File(modelPath)
        require(modelFile.isFile) {
            "LiteRT-LM model file must exist: ${modelFile.absolutePath}"
        }
        require(modelFile.canRead()) {
            "LiteRT-LM model file must be readable: ${modelFile.absolutePath}"
        }
        require(modelFile.length() > 0L) {
            "LiteRT-LM model file must not be empty: ${modelFile.absolutePath}"
        }

        val cacheDir = File(cacheDirPath)
        require(!cacheDir.exists() || cacheDir.isDirectory) {
            "LiteRT-LM cache path must be a directory: ${cacheDir.absolutePath}"
        }
        require(cacheDir.exists() || cacheDir.mkdirs()) {
            "LiteRT-LM cache directory could not be created: ${cacheDir.absolutePath}"
        }
        require(cacheDir.canWrite()) {
            "LiteRT-LM cache directory must be writable: ${cacheDir.absolutePath}"
        }
    }

    /**
     * **Создаёт conversation с заданной системной инструкцией.**
     *
     * Использует общую фабрику для безопасной настройки SDK.
     *
     * @param systemInstruction инструкция модели.
     * @return новая conversation.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun createConversation(systemInstruction: String): Conversation =
        NativeConversationFactory.create(requireNotNullEngine(),
            ConversationConfig(
                systemInstruction = Contents.of(systemInstruction),
            )
        )

    /**
     * **Возвращает подходящую persistent conversation.**
     *
     * Переиспользует историю только при совместимом запросе; иначе пересоздаёт её.
     *
     * @param request текущий запрос чата.
     * @return активная conversation.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun getOrCreateActiveConversation(request: KsenaxModelRequest): Conversation {
        val existingConversation = activeConversation
        if (
            PersistentConversationReusePolicy.canReuse(existingConversation != null,
                activeConversationSystemInstruction, request)
        ) {
            return requireNotNull(existingConversation)
        }

        clearActiveConversation()

        return createConversation(request.systemInstruction).also { conversation ->
            activeConversation                  = conversation
            activeConversationSystemInstruction = request.systemInstruction
        }
    }

    /**
     * **Закрывает conversation и сбрасывает её системную инструкцию.**
     *
     * Вызывается при удержании [convMutex].
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun clearActiveConversation() {
        val conversation = activeConversation
        activeConversation = null
        activeConversationSystemInstruction = null
        runCatching { conversation?.close() }
    }

    /**
     * **Проверяет допустимость запроса для one-shot режима.**
     *
     * Отклоняет CHAT и несовместимые поля запроса.
     *
     * @param request проверяемый запрос.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun validateStateless(request: KsenaxModelRequest) {
        require(!request.replacePersistentContext) { "replacePersistentContext is only valid for CHAT requests." }
        requireSystemInstruction(request)

        when (request.profile) {
            KsenaxModelTaskProfile.ROUTER -> {
                requirePrompt(request)
                requireNoVoiceMessage(request)
            }

            KsenaxModelTaskProfile.TEXT_GENERATION -> {
                requirePrompt(request)
                requireNoVoiceMessage(request)
            }

            KsenaxModelTaskProfile.VOICE_TRANSCRIPTION -> {
                requirePrompt(request)
                requireVoiceMessage(request)
            }

            KsenaxModelTaskProfile.CHAT -> {
                error("CHAT profile must use askPersistent(), not askStateless().")
            }
        }
    }

    /**
     * **Проверяет запрос постоянного диалога.**
     *
     * Допускает только CHAT с текстом и системной инструкцией.
     *
     * @param request проверяемый запрос.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun validatePersistent(request: KsenaxModelRequest) {
        require(request.profile == KsenaxModelTaskProfile.CHAT) {
            "Only CHAT profile can use askPersistent(). Actual profile: ${request.profile}."
        }
        requireSystemInstruction(request)
        requirePrompt(request)
        requireNoVoiceMessage(request)
    }

    /**
     * **Требует непустую системную инструкцию.**
     *
     * @param request проверяемый запрос.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun requireSystemInstruction(request: KsenaxModelRequest) {
        require(request.systemInstruction.isNotBlank()) {
            "${request.profile} request systemInstruction must not be blank."
        }
    }

    /**
     * **Требует непустой текст запроса.**
     *
     * @param request проверяемый запрос.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun requirePrompt(request: KsenaxModelRequest) {
        require(request.prompt.isNotBlank()) {
            "${request.profile} request prompt must not be blank."
        }
    }

    /**
     * **Запрещает аудиоданные в текстовых запросах.**
     *
     * @param request проверяемый запрос.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun requireNoVoiceMessage(request: KsenaxModelRequest) {
        require(request.voiceMessage == null) {
            "${request.profile} request must not contain voiceMessage."
        }
    }

    /**
     * **Проверяет аудиовход и метаданные транскрипции.**
     *
     * Проверяет поддержку аудио, файл и положительные значения метаданных.
     *
     * @param request запрос с аудиосообщением.
     *
     * @since 0.2
     * @author Stephan Kolesnikov
     */
    private fun requireVoiceMessage(
        request: KsenaxModelRequest
    ) {
        check(capabilities.supportsAudioInput) {
            "VOICE_TRANSCRIPTION requires an enabled audio backend."
        }
        val voiceMessage = requireNotNull(request.voiceMessage) {
            "VOICE_TRANSCRIPTION request must contain voiceMessage."
        }
        require(voiceMessage.file.isFile) {
            "VOICE_TRANSCRIPTION voiceMessage file must exist: ${voiceMessage.file.absolutePath}"
        }
        require(voiceMessage.file.canRead()) {
            "VOICE_TRANSCRIPTION voiceMessage file must be readable: ${voiceMessage.file.absolutePath}"
        }
        require(voiceMessage.file.length() > 0L) {
            "VOICE_TRANSCRIPTION voiceMessage file must not be empty: ${voiceMessage.file.absolutePath}"
        }
        voiceMessage.sampleRateHz?.let { sampleRateHz ->
            require(sampleRateHz > 0) {
                "VOICE_TRANSCRIPTION sampleRateHz must be positive."
            }
        }
        voiceMessage.channelCount?.let { channelCount ->
            require(channelCount > 0) {
                "VOICE_TRANSCRIPTION channelCount must be positive."
            }
        }
        voiceMessage.durationMillis?.let { durationMillis ->
            require(durationMillis > 0L) {
                "VOICE_TRANSCRIPTION durationMillis must be positive."
            }
        }
    }

    /**
     * **Преобразует конфигурацию аудиобэкенда в тип LiteRT.**
     *
     * @return соответствующий бэкенд SDK.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    private fun KsenaxLiteRtAudioBackend.toLiteRtBackend(): Backend =
        when (this) {
            KsenaxLiteRtAudioBackend.CPU -> Backend.CPU()
        }
}

/**
 * **Сериализует создание conversation с экспериментальным флагом SDK.**
 *
 * Временно устанавливает режим constrained decoding и восстанавливает прежнее значение.
 * Не блокирует inference после создания conversation.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
@OptIn(ExperimentalApi::class)
private object NativeConversationFactory {
    /**
     * **Защищает глобальный флаг SDK при создании conversation.**
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    private val creationLock = Any()

    /**
     * **Создаёт conversation с нужным режимом constrained decoding.**
     *
     * @param engine загруженный Engine.
     * @param config конфигурация conversation.
     * @param constrainedFunctions включает ограниченное декодирование функций.
     * @return новая conversation.
     *
     * @since 0.4
     * @author Stephan Kolesnikov
     */
    fun create(
        engine: Engine,
        config: ConversationConfig,
        constrainedFunctions: Boolean = false
    ): Conversation =
        synchronized(creationLock) {
            val previous = ExperimentalFlags.enableConversationConstrainedDecoding
            ExperimentalFlags.enableConversationConstrainedDecoding = constrainedFunctions
            try { engine.createConversation(config) }
            finally { ExperimentalFlags.enableConversationConstrainedDecoding = previous }
        }
}
