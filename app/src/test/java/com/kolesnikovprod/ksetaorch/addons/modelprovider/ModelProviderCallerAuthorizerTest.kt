package com.kolesnikovprod.ksetaorch.addons.modelprovider

import com.kolesnikovprod.ksetaorch.addons.registry.AddonCompatibility
import com.kolesnikovprod.ksetaorch.addons.registry.AddonInstallationState
import com.kolesnikovprod.ksetaorch.addons.registry.AddonManagementBlockReason
import com.kolesnikovprod.ksetaorch.addons.registry.AddonManagementEndpoint
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistry
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryRefreshMode
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryState
import com.kolesnikovprod.ksetaorch.addons.registry.AddonTrustState
import com.kolesnikovprod.ksetaorch.addons.registry.InstalledAddonMetadata
import com.kolesnikovprod.ksetaorch.addons.registry.RegisteredAddon
import dev.openksenax.addons.contract.AddonId
import dev.openksenax.addons.contract.HostCapabilities
import dev.openksenax.addons.contract.HostCapabilityId
import dev.openksenax.addons.contract.model.ModelFailureCode
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelProviderCallerAuthorizerTest {
    private val registry = Registry()
    private var runtimeCapabilities = setOf(HostCapabilities.TextGeneration)
    private val authorizer = ModelProviderCallerAuthorizer(
        registry = registry,
        availableCapabilities = { runtimeCapabilities },
        packageNamesForUid = { uid -> arrayOf(PACKAGE_NAME).takeIf { uid == UID } },
    )

    @Test
    fun authorizesAndReportsOnlyExactGrantForBoundUidAndPackage() {
        runtimeCapabilities += HostCapabilityId("model.embeddings")

        assertTrue(authorize() is ModelProviderAuthorization.Authorized)
        assertEquals(setOf(HostCapabilities.TextGeneration), authorizer.capabilitiesForCaller(UID))
        assertEquals(PACKAGE_NAME, registry.checkedPackage)
        authorizer.enforceAuthorizedCaller(UID)
    }

    @Test
    fun requiresMatchingInstalledUidAndClaimedAddon() {
        assertRejected(ModelFailureCode.UNAUTHORIZED_CALLER, authorize(AddonId("test.another")))

        val addon = registry.state.value.addons.single()
        registry.publish(addon.copy(installedMetadata = addon.installedMetadata?.copy(uid = UID + 1)))

        assertRejected(ModelFailureCode.UNAUTHORIZED_CALLER, authorize())
        assertThrows(SecurityException::class.java) { authorizer.capabilitiesForCaller(UID) }
    }

    @Test
    fun failsClosedWhenCallerHasNoUniquePackageIdentity() {
        for (packages in listOf(
            emptyArray(),
            arrayOf("dev.openksenax.other"),
            arrayOf(PACKAGE_NAME, "dev.openksenax.shared"),
        )) {
            val authorizer = ModelProviderCallerAuthorizer(
                registry = registry,
                availableCapabilities = { runtimeCapabilities },
                packageNamesForUid = { packages },
            )
            val result = authorizer.authorize(UID, ADDON_ID, HostCapabilities.TextGeneration)

            assertRejected(ModelFailureCode.UNAUTHORIZED_CALLER, result)
            assertThrows(SecurityException::class.java) { authorizer.enforceAuthorizedCaller(UID) }
        }
    }

    @Test
    fun consultsCurrentRegistryVerdictForEveryCall() {
        val addon = registry.state.value.addons.single()
        assertTrue(authorize() is ModelProviderAuthorization.Authorized)

        registry.publish(
            addon.copy(
                grantedHostCapabilities = emptySet(),
                managementBlockReason = AddonManagementBlockReason.ADDON_NOT_TRUSTED,
            ),
        )
        assertRejected(ModelFailureCode.ADDON_NOT_TRUSTED, authorize())
        assertThrows(SecurityException::class.java) { authorizer.capabilitiesForCaller(UID) }

        registry.publish(addon.copy(grantedHostCapabilities = emptySet()))
        assertRejected(ModelFailureCode.CAPABILITY_NOT_DECLARED, authorize())
        assertEquals(emptySet<HostCapabilityId>(), authorizer.capabilitiesForCaller(UID))
    }

    @Test
    fun reportsMissingGrantBeforeRuntimeReadiness() {
        runtimeCapabilities = emptySet()

        assertRejected(ModelFailureCode.CAPABILITY_UNAVAILABLE, authorize())
        assertRejected(
            ModelFailureCode.CAPABILITY_NOT_DECLARED,
            authorizer.authorize(UID, ADDON_ID, HostCapabilityId("model.embeddings")),
        )
    }

    @Test
    fun activeRequestDoesNotInheritTrustFromNewInstallation() {
        val accepted = authorize() as ModelProviderAuthorization.Authorized
        val addon = registry.state.value.addons.single()
        registry.publish(
            addon.copy(installedMetadata = accepted.installation.copy(lastUpdateTimeEpochMillis = 50L)),
        )

        assertTrue(authorize() is ModelProviderAuthorization.Authorized)
        val rechecked = authorizer.authorize(
            UID,
            ADDON_ID,
            HostCapabilities.TextGeneration,
            expectedInstallation = accepted.installation,
        )
        assertRejected(ModelFailureCode.UNAUTHORIZED_CALLER, rechecked)
    }

    private fun authorize(addonId: AddonId = ADDON_ID): ModelProviderAuthorization =
        authorizer.authorize(UID, addonId, HostCapabilities.TextGeneration)

    private fun assertRejected(expected: ModelFailureCode, result: ModelProviderAuthorization) {
        assertEquals(expected, (result as? ModelProviderAuthorization.Rejected)?.code)
    }

    private class Registry : AddonRegistry {
        override val state = MutableStateFlow(
            AddonRegistryState(
                isInitialized = true,
                addons = listOf(
                    RegisteredAddon(
                        addonId = ADDON_ID,
                        catalogMetadata = null,
                        installedMetadata = InstalledAddonMetadata(
                            uid = UID,
                            packageName = PACKAGE_NAME,
                            versionCode = 1L,
                            versionName = null,
                            managementApiVersion = 1,
                            signingCertificateSha256 = setOf("A".repeat(64)),
                        ),
                        managementEndpoint = AddonManagementEndpoint(UID, PACKAGE_NAME, ".Addon", 1),
                        installation = AddonInstallationState.Installed(1L, null),
                        compatibility = AddonCompatibility.Compatible,
                        trust = AddonTrustState.TrustedOfficial,
                        grantedHostCapabilities = setOf(HostCapabilities.TextGeneration),
                        managementBlockReason = null,
                    ),
                ),
            ),
        )
        var checkedPackage: String? = null
            private set

        override suspend fun refresh(mode: AddonRegistryRefreshMode) = state.value
        override suspend fun ensureInitialized() = state.value
        override fun authorizationState(packageName: String?): AddonRegistryState {
            checkedPackage = packageName
            val current = state.value
            return current.copy(
                addons = current.addons.filter { it.installedMetadata?.packageName == packageName },
            )
        }

        fun publish(addon: RegisteredAddon) {
            state.value = state.value.copy(addons = listOf(addon))
        }
    }

    private companion object {
        const val UID = 10_001
        const val PACKAGE_NAME = "dev.openksenax.test.addon"
        val ADDON_ID = AddonId("test.addon")
    }
}
