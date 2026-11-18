package com.kolesnikovprod.ksetaorch.addons.modelprovider

import dev.openksenax.addons.contract.AddonId
import dev.openksenax.addons.contract.HostCapabilityId
import dev.openksenax.addons.contract.model.ModelFailureCode
import com.kolesnikovprod.ksetaorch.addons.registry.AddonManagementBlockReason
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistry
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryState
import com.kolesnikovprod.ksetaorch.addons.registry.InstalledAddonMetadata
import com.kolesnikovprod.ksetaorch.addons.registry.RegisteredAddon

/**
 * Сопоставляет Binder UID с registry-owned addon identity.
 *
 * Класс не считает trust, certificate и compatibility: он только
 * читает [com.kolesnikovprod.ksetaorch.addons.registry.RegisteredAddon.managementBlockReason]
 * и granted capabilities из [AddonRegistry].
 *
 * @since 0.3
 */
internal class ModelProviderCallerAuthorizer(
    private val registry: AddonRegistry,
    private val availableCapabilities: () -> Set<HostCapabilityId>,
    private val packageNamesForUid: (Int) -> Array<String>?,
) {

    fun authorize(
        callingUid: Int,
        claimedAddonId: AddonId,
        requestedCapability: HostCapabilityId,
        expectedInstallation: InstalledAddonMetadata? = null,
    ): ModelProviderAuthorization {
        val state = stateForCaller(callingUid)
            ?: return unauthorizedCaller()
        if (!state.isInitialized) {
            return ModelProviderAuthorization.Rejected(
                code = ModelFailureCode.PROVIDER_NOT_READY,
                message = "Addon registry is not ready",
                retryable = true,
            )
        }

        val addon = state.addons
            .firstOrNull { candidate ->
                candidate.addonId == claimedAddonId
            }
            ?: return unauthorizedCaller()

        val installation = addon.installedMetadata ?: return unauthorizedCaller()
        if (expectedInstallation != null && installation != expectedInstallation) {
            return unauthorizedCaller()
        }

        addon.managementBlockReason
            ?.toAuthorizationRejection()
            ?.let { rejection -> return rejection }

        if (!addon.canUseHostCapability(requestedCapability)) {
            return ModelProviderAuthorization.Rejected(
                code = ModelFailureCode.CAPABILITY_NOT_DECLARED,
                message = "Capability is not granted to this addon",
            )
        }

        if (requestedCapability !in availableCapabilities()) {
            return ModelProviderAuthorization.Rejected(
                code = ModelFailureCode.CAPABILITY_UNAVAILABLE,
                message = "Capability is unavailable in model runtime",
                retryable = true,
            )
        }

        return ModelProviderAuthorization.Authorized(installation)
    }

    fun enforceAuthorizedCaller(callingUid: Int) {
        authorizedAddons(callingUid)
    }

    fun capabilitiesForCaller(
        callingUid: Int,
    ): Set<HostCapabilityId> {
        val callerAddons = authorizedAddons(callingUid)
        return availableCapabilities()
            .filterTo(mutableSetOf()) { capability ->
                callerAddons.any { addon ->
                    addon.canUseHostCapability(capability)
                }
            }
    }

    private fun authorizedAddons(callingUid: Int): List<RegisteredAddon> {
        val state = stateForCaller(callingUid)
            ?: throw SecurityException("Caller is not an authorized addon")
        if (!state.isInitialized) throw SecurityException("Addon registry is not ready")
        return state.addons.filter(RegisteredAddon::canBeManaged).ifEmpty {
            throw SecurityException("Caller is not an authorized addon")
        }
    }

    private fun stateForCaller(callingUid: Int): AddonRegistryState? {
        val packageName = try {
            packageNamesForUid(callingUid)?.singleOrNull()
        } catch (_: RuntimeException) {
            null
        } ?: return null

        val state = registry.authorizationState(packageName)
        return state.copy(
            addons = state.addons.filter { addon ->
                addon.installedMetadata?.uid == callingUid &&
                    addon.managementEndpoint?.packageName == packageName
            },
        )
    }

    private fun unauthorizedCaller(): ModelProviderAuthorization.Rejected {
        return ModelProviderAuthorization.Rejected(
            code = ModelFailureCode.UNAUTHORIZED_CALLER,
            message = "Caller does not own claimed addonId",
        )
    }

    private fun AddonManagementBlockReason
            .toAuthorizationRejection():
            ModelProviderAuthorization.Rejected {
        return when (this) {
            AddonManagementBlockReason.SOURCE_UNAVAILABLE ->
                ModelProviderAuthorization.Rejected(
                    code = ModelFailureCode.ADDON_NOT_TRUSTED,
                    message = "Addon trust source is unavailable",
                    retryable = true,
                )

            AddonManagementBlockReason.ADDON_NOT_INSTALLED ->
                ModelProviderAuthorization.Rejected(
                    code = ModelFailureCode.UNAUTHORIZED_CALLER,
                    message = "Addon is not installed",
                )

            AddonManagementBlockReason.ADDON_NOT_TRUSTED ->
                ModelProviderAuthorization.Rejected(
                    code = ModelFailureCode.ADDON_NOT_TRUSTED,
                    message = "Addon is not trusted by registry",
                )

            AddonManagementBlockReason.ADDON_INCOMPATIBLE ->
                ModelProviderAuthorization.Rejected(
                    code = ModelFailureCode.ADDON_INCOMPATIBLE,
                    message = "Addon is incompatible with this host",
                )
        }
    }
}

/**
 * Результат проверки Binder caller и запрошенной host capability.
 *
 * @since 0.4
 */
internal sealed interface ModelProviderAuthorization {

    data class Authorized(
        val installation: InstalledAddonMetadata,
    ) : ModelProviderAuthorization

    data class Rejected(
        val code: ModelFailureCode,
        val message: String,
        val retryable: Boolean = false,
    ) : ModelProviderAuthorization
}
