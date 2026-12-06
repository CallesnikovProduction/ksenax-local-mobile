package com.kolesnikovprod.ksetaorch.communication.model

import com.kolesnikovprod.ksetaorch.communication.model.internal.litert.LiteRtModelSessionEngine

/**
 * **Предоставляет публичную реализацию модельной сессии на базе LiteRT-LM.**
 *
 * Делегирует контракт [OKxModelSession] внутреннему [LiteRtModelSessionEngine],
 * скрывая детали управления engine, conversation и inference.
 * Не содержит логики маршрутизации, обработки инструментов и Android UI.
 *
 * @param modelPath путь к файлу модели `.litertlm`.
 * @param cacheDirPath директория runtime-кэша LiteRT-LM.
 * @param audioBackend аудиобэкенд для мультимодального ввода;
 * `null` отключает поддержку аудио.
 * @param runtimeConfig начальная конфигурация модельного runtime.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
class LiteRtModelSession(
    modelPath: String,
    cacheDirPath: String,
    audioBackend: KsenaxLiteRtAudioBackend?,
    runtimeConfig: KsenaxModelRuntimeConfig = KsenaxModelRuntimeConfig.DEFAULT,
) : OKxModelSession by LiteRtModelSessionEngine(
    modelPath = modelPath,
    cacheDirPath = cacheDirPath,
    audioBackend = audioBackend,
    initialRuntimeConfig = runtimeConfig,
)
