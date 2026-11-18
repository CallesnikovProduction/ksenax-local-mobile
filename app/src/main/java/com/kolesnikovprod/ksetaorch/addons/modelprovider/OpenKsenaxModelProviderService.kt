package com.kolesnikovprod.ksetaorch.addons.modelprovider

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import dev.openksenax.addons.contract.AddonId
import dev.openksenax.addons.contract.HostCapabilityId
import dev.openksenax.addons.contract.model.IModelGenerationCallback
import dev.openksenax.addons.contract.model.IOpenKsenaxModelProvider
import dev.openksenax.addons.contract.model.ModelFailureCode
import dev.openksenax.addons.contract.model.ModelGenerationMetrics
import dev.openksenax.addons.contract.model.ModelGenerationRequest
import dev.openksenax.addons.contract.model.ModelGenerationResult
import dev.openksenax.addons.contract.model.ModelGenerationStatus
import dev.openksenax.addons.contract.model.ModelProviderContract
import dev.openksenax.addons.contract.model.ModelRequestValidationIssue
import dev.openksenax.addons.contract.model.ModelRequestValidationKind
import dev.openksenax.addons.contract.model.validationIssue
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistry
import com.kolesnikovprod.ksetaorch.addons.registry.InstalledAddonMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Application-owned зависимости Model Provider.
 *
 * Интерфейс внутренний: addon APK видит только AIDL-контракт,
 * а не host composition root и model-session.
 *
 * @since 0.3
 */
internal interface ModelProviderDependencies {

    val addonRegistry: AddonRegistry

    val modelGenerationEngine: ModelGenerationEngine
}

/**
 * Bound service, через который доверенные addon APK используют
 * общую локальную model-session OKx.
 *
 * Service сопоставляет Binder UID с registry-owned identity и не
 * пересчитывает trust, certificate и compatibility. Запросы
 * идентифицируются парой `(callingUid, requestId)`.
 *
 * @since 0.3
 */
class OpenKsenaxModelProviderService : Service() {

    private val serviceScope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.Default,
        )

    private val requestStore = ModelProviderRequestStore()

    private val dependencies: ModelProviderDependencies
        get() =
            application as? ModelProviderDependencies
                ?: error(
                    "Application must implement " +
                            "ModelProviderDependencies",
                )

    private val callerAuthorizer by lazy {
        ModelProviderCallerAuthorizer(
            registry = dependencies.addonRegistry,
            availableCapabilities = {
                dependencies.modelGenerationEngine
                    .availableCapabilities
            },
            packageNamesForUid = packageManager::getPackagesForUid,
        )
    }

    override fun onBind(intent: Intent?): IBinder? {
        return binder.takeIf {
            intent?.action ==
                    ModelProviderContract.SERVICE_ACTION
        }
    }

    override fun onDestroy() {
        requestStore.close().forEach { request ->
            request.unlinkDeathRecipient()
            request.job.cancel(
                CancellationException(
                    "Model Provider service was destroyed",
                ),
            )
        }

        serviceScope.cancel()
        super.onDestroy()
    }

    private val binder =
        object : IOpenKsenaxModelProvider.Stub() {

            override fun getProviderApiVersion(): Int {
                callerAuthorizer.enforceAuthorizedCaller(
                    callingUid = Binder.getCallingUid(),
                )

                return ModelProviderContract
                    .CURRENT_PROVIDER_API
            }

            override fun getAvailableCapabilities():
                    Array<String> {
                return callerAuthorizer
                    .capabilitiesForCaller(
                        callingUid = Binder.getCallingUid(),
                    )
                    .map(HostCapabilityId::value)
                    .sorted()
                    .toTypedArray()
            }

            override fun generate(
                request: ModelGenerationRequest?,
                callback: IModelGenerationCallback?,
            ) {
                if (callback == null) return
                val callingUid = Binder.getCallingUid()
                val validationIssue = request?.validationIssue()

                if (request == null || validationIssue != null) {
                    callback.safeComplete(
                        ModelGenerationResult.failure(
                            requestId = request?.requestId.orEmpty()
                                .take(ModelProviderContract.MAX_REQUEST_ID_CHARACTERS),
                            code = validationIssue?.toFailureCode()
                                ?: ModelFailureCode.INVALID_REQUEST,
                            message = validationIssue?.message ?: "Missing generation request",
                        ),
                    )
                    return
                }

                val addonId = AddonId(request.addonId)
                val capabilityId =
                    HostCapabilityId(request.capabilityId)
                val authorization = callerAuthorizer.authorize(
                    callingUid = callingUid,
                    claimedAddonId = addonId,
                    requestedCapability = capabilityId,
                )
                when (authorization) {
                    is ModelProviderAuthorization.Rejected -> callback.safeComplete(
                        authorization.toIpcResult(request.requestId),
                    )

                    is ModelProviderAuthorization.Authorized -> startGeneration(
                        callingUid = callingUid,
                        command = request.toAuthorizedCommand(
                            addonId = addonId,
                            capabilityId = capabilityId,
                        ),
                        expectedInstallation = authorization.installation,
                        callback = callback,
                    )
                }
            }

            override fun cancel(requestId: String?) {
                if (requestId.isNullOrBlank() ||
                    requestId.length > ModelProviderContract.MAX_REQUEST_ID_CHARACTERS
                ) return

                val callingUid = Binder.getCallingUid()
                try {
                    callerAuthorizer.enforceAuthorizedCaller(callingUid)
                } catch (_: SecurityException) {
                    return
                }

                requestStore.jobFor(
                    ModelProviderRequestKey(
                        callingUid = callingUid,
                        requestId = requestId,
                    ),
                )?.cancel(
                    CancellationException(
                        "Cancelled by addon",
                    ),
                )
            }
        }

    private fun startGeneration(
        callingUid: Int,
        command: AuthorizedModelGenerationCommand,
        expectedInstallation: InstalledAddonMetadata,
        callback: IModelGenerationCallback,
    ) {
        val key = ModelProviderRequestKey(
            callingUid = callingUid,
            requestId = command.requestId,
        )
        val acceptedAtNanos = System.nanoTime()
        val callbackBinder = callback.asBinder()
        val resultReported = AtomicBoolean(false)

        fun report(result: ModelGenerationResult) {
            if (resultReported.compareAndSet(false, true)) {
                callback.safeComplete(result)
            }
        }

        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            report(generationResult(callingUid, command, expectedInstallation, acceptedAtNanos))
        }

        val deathRecipient = IBinder.DeathRecipient {
            job.cancel(CancellationException("Addon callback process died"))
        }
        val trackedRequest = TrackedModelRequest(
            job = job,
            callbackBinder = callbackBinder,
            deathRecipient = deathRecipient,
        )

        // После регистрации только store владеет связью со смертью callback.
        try {
            callbackBinder.linkToDeath(deathRecipient, 0)
        } catch (_: RemoteException) {
            job.cancel()
            return
        }

        val registrationFailure = requestStore.register(key, trackedRequest)
        if (registrationFailure != null) {
            trackedRequest.unlinkDeathRecipient()
            job.cancel()
            report(
                ModelGenerationResult.failure(
                    requestId = command.requestId,
                    code = registrationFailure.code,
                    message = registrationFailure.message,
                    retryable = registrationFailure.retryable,
                ),
            )
            return
        }

        job.invokeOnCompletion { cause ->
            requestStore.complete(key, trackedRequest)
            if (cause is CancellationException) {
                report(
                    ModelGenerationResult.failure(
                        requestId = command.requestId,
                        code = ModelFailureCode.CANCELLED,
                        message = "Model generation was cancelled",
                        retryable = true,
                    ),
                )
            }
        }
        job.start()
    }

    private suspend fun generationResult(
        callingUid: Int,
        command: AuthorizedModelGenerationCommand,
        expectedInstallation: InstalledAddonMetadata,
        acceptedAtNanos: Long,
    ): ModelGenerationResult {
        val requestId = command.requestId
        return try {
            withTimeout(command.timeoutMillis) {
                val initialRejection = authorizeCommand(callingUid, command, expectedInstallation)
                if (initialRejection != null) return@withTimeout initialRejection.toIpcResult(requestId)

                val outcome = dependencies.modelGenerationEngine.generate(command)
                val finalRejection = authorizeCommand(callingUid, command, expectedInstallation)
                finalRejection?.toIpcResult(requestId)
                    ?: outcome.toIpcResult(requestId, elapsedMillisSince(acceptedAtNanos))
            }
        } catch (_: TimeoutCancellationException) {
            ModelGenerationResult.failure(
                requestId = requestId,
                code = ModelFailureCode.TIMEOUT,
                message = "Model generation timed out",
                retryable = true,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: ModelGenerationEngineNotReadyException) {
            ModelGenerationResult.failure(
                requestId = requestId,
                code = ModelFailureCode.PROVIDER_NOT_READY,
                message = "OpenKsenax text-generation model is not ready",
                retryable = true,
            )
        } catch (error: Exception) {
            Log.e(LOG_TAG, "Model generation failed for a trusted addon request", error)
            ModelGenerationResult.failure(
                requestId = requestId,
                code = ModelFailureCode.ENGINE_FAILURE,
                message = "Model generation failed",
                retryable = true,
            )
        }
    }

    private suspend fun authorizeCommand(
        callingUid: Int,
        command: AuthorizedModelGenerationCommand,
        expectedInstallation: InstalledAddonMetadata,
    ): ModelProviderAuthorization.Rejected? = withContext(Dispatchers.IO) {
        callerAuthorizer.authorize(
            callingUid,
            command.addonId,
            command.capabilityId,
            expectedInstallation,
        ) as? ModelProviderAuthorization.Rejected
    }

    private fun ModelProviderAuthorization.Rejected.toIpcResult(
        requestId: String,
    ): ModelGenerationResult = ModelGenerationResult.failure(
        requestId = requestId,
        code = code,
        message = message,
        retryable = retryable,
    )

    private fun ModelGenerationEngineResult.toIpcResult(
        requestId: String,
        elapsedMillis: Long,
    ): ModelGenerationResult {
        return ModelGenerationResult(
            requestId = requestId,
            status = ModelGenerationStatus.SUCCESS,
            text = text,
            modelId = modelId,
            metrics = ModelGenerationMetrics(
                queueTimeMillis =
                    (elapsedMillis - inferenceTimeMillis).coerceAtLeast(0L),
                inferenceTimeMillis = inferenceTimeMillis,
                inputTokenCount = inputTokenCount,
                outputTokenCount = outputTokenCount,
            ),
        ).normalizedForIpc(
            requestId = requestId,
            elapsedMillis = elapsedMillis,
        )
    }

    private fun ModelRequestValidationIssue.toFailureCode():
            ModelFailureCode {
        return when (kind) {
            ModelRequestValidationKind.INVALID ->
                ModelFailureCode.INVALID_REQUEST

            ModelRequestValidationKind.UNSUPPORTED ->
                ModelFailureCode.UNSUPPORTED_REQUEST_FEATURE
        }
    }

    private fun IModelGenerationCallback.safeComplete(
        result: ModelGenerationResult,
    ) {
        try {
            onCompleted(result)
        } catch (_: RemoteException) {
            // Callback process disappeared; DeathRecipient cancels the job.
        } catch (_: RuntimeException) {
            // A local/malformed callback must not crash the host service.
        }
    }

    private fun elapsedMillisSince(startedAtNanos: Long): Long {
        return (System.nanoTime() - startedAtNanos) /
                NANOSECONDS_PER_MILLISECOND
    }

    private companion object {
        const val NANOSECONDS_PER_MILLISECOND = 1_000_000L
        const val LOG_TAG = "OpenKsenaxModelProvider"
    }
}
