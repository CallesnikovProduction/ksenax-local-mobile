package com.kolesnikovprod.ksetaorch.addons.modelprovider

import android.os.IBinder
import dev.openksenax.addons.contract.model.ModelFailureCode
import dev.openksenax.addons.contract.model.ModelProviderContract
import kotlinx.coroutines.Job

/**
 * Ограниченная книга активных Model Provider запросов.
 *
 * Ключ включает UID, поэтому addon-ы могут независимо
 * использовать одинаковые requestId. Все check-and-register операции
 * атомарны относительно global/per-UID limits.
 *
 * @since 0.3
 */
internal class ModelProviderRequestStore {

    private val requests = mutableMapOf<ModelProviderRequestKey, TrackedModelRequest>()
    private val lock = Any()
    private var closed = false

    fun register(
        key: ModelProviderRequestKey,
        request: TrackedModelRequest,
    ): ModelProviderRegistrationFailure? {
        return synchronized(lock) {
            when {
                closed ->
                    ModelProviderRegistrationFailure(
                        code = ModelFailureCode.PROVIDER_NOT_READY,
                        message = "Model Provider service is stopping",
                        retryable = true,
                    )

                requests.containsKey(key) ->
                    ModelProviderRegistrationFailure(
                        code = ModelFailureCode.DUPLICATE_REQUEST_ID,
                        message =
                            "requestId is already running for this addon UID",
                        retryable = false,
                    )

                requests.size >=
                        ModelProviderContract.MAX_CONCURRENT_REQUESTS ->
                    ModelProviderRegistrationFailure(
                        code = ModelFailureCode.TOO_MANY_REQUESTS,
                        message = "Model Provider queue is full",
                        retryable = true,
                    )

                requests.keys.count { running ->
                    running.callingUid == key.callingUid
                } >= ModelProviderContract
                    .MAX_CONCURRENT_REQUESTS_PER_UID ->
                    ModelProviderRegistrationFailure(
                        code = ModelFailureCode.TOO_MANY_REQUESTS,
                        message =
                            "Addon has too many active requests",
                        retryable = true,
                    )

                else -> {
                    requests[key] = request
                    null
                }
            }
        }
    }

    fun jobFor(key: ModelProviderRequestKey): Job? {
        return synchronized(lock) { requests[key]?.job }
    }

    fun complete(
        key: ModelProviderRequestKey,
        request: TrackedModelRequest,
    ) {
        val removed = synchronized(lock) {
            if (requests[key] === request) requests.remove(key) else null
        }
        removed?.unlinkDeathRecipient()
    }

    fun close(): List<TrackedModelRequest> {
        return synchronized(lock) {
            closed = true
            requests.values.toList().also {
                requests.clear()
            }
        }
    }
}

/**
 * Типизированная причина отказа зарегистрировать параллельный IPC-запрос.
 *
 * @since 0.4
 */
internal data class ModelProviderRegistrationFailure(
    val code: ModelFailureCode,
    val message: String,
    val retryable: Boolean,
)

/**
 * Уникальный в пределах Binder UID ключ активного запроса.
 *
 * @since 0.4
 */
internal data class ModelProviderRequestKey(
    val callingUid: Int,
    val requestId: String,
)

/**
 * Ресурсы активного model-provider запроса и связь со смертью callback.
 *
 * @since 0.4
 */
internal data class TrackedModelRequest(
    val job: Job,
    val callbackBinder: IBinder,
    val deathRecipient: IBinder.DeathRecipient,
) {
    fun unlinkDeathRecipient() {
        try {
            callbackBinder.unlinkToDeath(
                deathRecipient,
                0,
            )
        } catch (_: NoSuchElementException) {
            // Callback died before linkToDeath completed.
        }
    }
}
