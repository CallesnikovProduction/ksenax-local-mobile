package com.kolesnikovprod.ksetaorch.addons.coordination

import com.kolesnikovprod.ksetaorch.addons.download.AddonArtifactFailure
import com.kolesnikovprod.ksetaorch.addons.download.AddonArtifactPreparationResult
import com.kolesnikovprod.ksetaorch.addons.download.AddonArtifactPreparer
import com.kolesnikovprod.ksetaorch.addons.download.VerifiedAddonApk
import com.kolesnikovprod.ksetaorch.addons.registry.AddonCatalogMetadata
import com.kolesnikovprod.ksetaorch.addons.registry.AddonCompatibility
import com.kolesnikovprod.ksetaorch.addons.registry.AddonInstallArtifact
import com.kolesnikovprod.ksetaorch.addons.registry.AddonInstallationState
import com.kolesnikovprod.ksetaorch.addons.registry.AddonManagementBlockReason
import com.kolesnikovprod.ksetaorch.addons.registry.AddonManagementEndpoint
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistry
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryRefreshMode
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistrySourceFailureKind
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistrySourceStatus
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryState
import com.kolesnikovprod.ksetaorch.addons.registry.AddonTrustState
import com.kolesnikovprod.ksetaorch.addons.registry.InstalledAddonMetadata
import com.kolesnikovprod.ksetaorch.addons.registry.RegisteredAddon
import dev.openksenax.addons.contract.AddonExecutionModel
import dev.openksenax.addons.contract.AddonId
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

class DefaultAddonCoordinatorTest {

    @Test
    fun mapsOfflineRegistryToNetworkUnavailableInstallFailure() =
        runBlocking {
            val coordinator = coordinatorFor(
                AddonRegistrySourceStatus.Stale(
                    errorMessage = "offline",
                    failureKind =
                        AddonRegistrySourceFailureKind.NETWORK_UNAVAILABLE,
                ),
            )

            val result = coordinator.requestInstall(
                AddonId("dev.openksenax.addon.example"),
            )

            assertEquals(
                AddonActionFailure.NETWORK_UNAVAILABLE,
                (result as AddonActionResult.Failed).reason,
            )
        }

    @Test
    fun doesNotMislabelRejectedRegistryResponseAsOffline() =
        runBlocking {
            val coordinator = coordinatorFor(
                AddonRegistrySourceStatus.Stale(
                    errorMessage = "HTTP 404",
                    failureKind =
                        AddonRegistrySourceFailureKind
                            .REMOTE_RESPONSE_REJECTED,
                ),
            )

            val result = coordinator.requestInstall(
                AddonId("dev.openksenax.addon.example"),
            )

            assertEquals(
                AddonActionFailure.REGISTRY_SOURCE_UNAVAILABLE,
                (result as AddonActionResult.Failed).reason,
            )
        }

    @Test
    fun repeatedInstallIsRejectedUntilCancellationCompletesThenRetryCanLaunch() = runTest {
        val registry = FakeRegistry(freshState())
        val started = CompletableDeferred<Unit>()
        val waitForCancellation = CompletableDeferred<Unit>()
        var attempts = 0
        var installerInvocations = 0
        val coordinator = coordinatorFor(
            registry = registry,
            artifactPreparer = AddonArtifactPreparer { _, _ ->
                attempts += 1
                if (attempts == 1) {
                    started.complete(Unit)
                    waitForCancellation.await()
                }
                verifiedApk()
            },
            launchInstaller = {
                installerInvocations += 1
                AddonInstallerResult.SystemUiOpened
            },
        )

        val first = launch { coordinator.requestInstall(ADDON_ID) }
        started.await()
        assertEquals(
            AddonActionFailure.OPERATION_IN_PROGRESS,
            coordinator.requestInstall(ADDON_ID).failureReason(),
        )
        first.cancelAndJoin()

        assertSame(
            AddonActionResult.InstallationUiOpened,
            coordinator.requestInstall(ADDON_ID),
        )
        assertEquals(2, attempts)
        assertEquals(1, installerInvocations)
    }

    @Test
    fun catalogRevokedDuringPreparationPreventsInstallerLaunch() = runTest {
        val registry = FakeRegistry(freshState())
        val coordinator = coordinatorFor(
            registry = registry,
            artifactPreparer = AddonArtifactPreparer { _, _ ->
                registry.update(freshState().copy(addons = emptyList()))
                verifiedApk()
            },
        )

        assertEquals(
            AddonActionFailure.VERIFIED_APK_MISMATCH,
            coordinator.requestInstall(ADDON_ID).failureReason(),
        )
    }

    @Test
    fun catalogExpiryDuringPreparationPreventsInstallerLaunch() = runTest {
        var now = 1L
        val coordinator = coordinatorFor(
            registry = FakeRegistry(freshState()),
            artifactPreparer = AddonArtifactPreparer { _, _ ->
                now = VALID_UNTIL_EPOCH_MILLIS + 1
                verifiedApk()
            },
            currentTimeMillis = { now },
        )

        assertEquals(
            AddonActionFailure.REGISTRY_SOURCE_UNAVAILABLE,
            coordinator.requestInstall(ADDON_ID).failureReason(),
        )
    }

    @Test
    fun expiredApprovalIsRejectedAtAndroidHandoff() = runTest {
        var now = 1L
        val coordinator = coordinatorFor(
            registry = FakeRegistry(freshState()),
            artifactPreparer = AddonArtifactPreparer { _, _ -> verifiedApk() },
            launchInstaller = { isStillApproved ->
                now = VALID_UNTIL_EPOCH_MILLIS + 1
                assertFalse(isStillApproved())
                AddonInstallerResult.RegistryApprovalChanged
            },
            currentTimeMillis = { now },
        )

        assertEquals(
            AddonActionFailure.REGISTRY_SOURCE_UNAVAILABLE,
            coordinator.requestInstall(ADDON_ID).failureReason(),
        )
    }

    @Test
    fun installedCurrentOrNewerVersionDoesNotNeedAnotherDownload() = runTest {
        val current = freshState()
        val publishedAddon = current.addons.single()
        for (installedVersion in listOf(2L, 3L)) {
            val installed = publishedAddon.copy(
                installedMetadata = InstalledAddonMetadata(
                    uid = 10_001,
                    packageName = PACKAGE_NAME,
                    versionCode = installedVersion,
                    versionName = null,
                    managementApiVersion = 1,
                    signingCertificateSha256 = setOf(SHA_256),
                ),
                installation = AddonInstallationState.Installed(installedVersion, null),
                trust = AddonTrustState.TrustedOfficial,
                managementBlockReason = null,
            )
            val coordinator = coordinatorFor(FakeRegistry(current.copy(addons = listOf(installed))))
            assertEquals(
                AddonActionFailure.ADDON_ALREADY_CURRENT,
                coordinator.requestInstall(ADDON_ID).failureReason(),
            )
        }
    }

    @Test
    fun presentationOnlyCatalogChangeKeepsCurrentVerifiedApkEligible() = runTest {
        val state = freshState()
        val addon = state.addons.single()
        val registry = FakeRegistry(state)
        val coordinator = coordinatorFor(
            registry = registry,
            artifactPreparer = AddonArtifactPreparer { _, _ ->
                registry.update(state.copy(addons = listOf(addon.copy(
                    catalogMetadata = requireNotNull(addon.catalogMetadata).copy(displayName = "New name"),
                ))))
                verifiedApk()
            },
            launchInstaller = { AddonInstallerResult.SystemUiOpened },
        )

        assertSame(AddonActionResult.InstallationUiOpened, coordinator.requestInstall(ADDON_ID))
    }

    @Test
    fun verificationAndInstallerFailuresRemainDistinct() = runTest {
        val registry = FakeRegistry(freshState())
        val incorrectArtifact = coordinatorFor(
            registry = registry,
            artifactPreparer = AddonArtifactPreparer { _, _ ->
                AddonArtifactPreparationResult.Failed(AddonArtifactFailure.SIGNATURE_MISMATCH, null)
            },
        )
        val installerFailure = coordinatorFor(
            registry = registry,
            artifactPreparer = AddonArtifactPreparer { _, _ -> verifiedApk() },
            launchInstaller = { AddonInstallerResult.Failed(null) },
        )

        assertEquals(
            AddonActionFailure.APK_VERIFICATION_FAILED,
            incorrectArtifact.requestInstall(ADDON_ID).failureReason(),
        )
        assertEquals(
            AddonActionFailure.INSTALLER_FAILED,
            installerFailure.requestInstall(ADDON_ID).failureReason(),
        )
    }

    private fun coordinatorFor(
        catalogStatus: AddonRegistrySourceStatus,
    ): DefaultAddonCoordinator = coordinatorFor(
        FakeRegistry(
            AddonRegistryState(
                catalogStatus = catalogStatus,
                discoveryStatus = AddonRegistrySourceStatus.Fresh,
                isInitialized = true,
            ),
        ),
    )

    private fun coordinatorFor(
        registry: FakeRegistry,
        artifactPreparer: AddonArtifactPreparer = AddonArtifactPreparer { _, _ ->
            error("Must not prepare an APK")
        },
        launchInstaller: suspend (() -> Boolean) -> AddonInstallerResult = {
            error("Must not launch the system installer")
        },
        currentTimeMillis: () -> Long = { 1L },
    ): DefaultAddonCoordinator {
        return DefaultAddonCoordinator(
            registry = registry,
            serviceConnector = object : AddonServiceConnector {
                override suspend fun connect(
                    endpoint: AddonManagementEndpoint,
                ): AddonServiceSession = error("Must not be called")
            },
            artifactPreparer = artifactPreparer,
            installer = object : AddonInstaller {
                override suspend fun requestInstall(
                    verifiedApk: VerifiedAddonApk,
                    isStillApproved: () -> Boolean,
                ): AddonInstallerResult = launchInstaller(isStillApproved)
            },
            packageUninstaller = object : AddonPackageUninstaller {
                override suspend fun createRequest(
                    addonId: AddonId,
                    packageName: String,
                ): AddonUninstallRequest = error("Must not be called")

                override suspend fun isPackageInstalled(
                    packageName: String,
                ): Boolean = error("Must not be called")
            },
            uiLauncher = object : AddonUiLauncher {
                override suspend fun launch(
                    packageName: String,
                ): AddonUiLaunchResult = error("Must not be called")
            },
            currentTimeMillis = currentTimeMillis,
        )
    }

    private fun freshState() = AddonRegistryState(
        addons = listOf(
            RegisteredAddon(
                addonId = ADDON_ID,
                catalogMetadata = AddonCatalogMetadata(
                    packageName = PACKAGE_NAME,
                    displayName = "Example",
                    shortDescription = "Example addon",
                    fullDescription = null,
                    executionModel = AddonExecutionModel.AUTONOMOUS_APPLICATION,
                    protocolVersion = 1,
                    managementApiVersion = 1,
                    minimumHostApi = 1,
                    minimumAndroidSdk = 28,
                    requiredHostCapabilities = emptySet(),
                    official = true,
                    installArtifact = AddonInstallArtifact(
                        versionCode = 2L,
                        versionName = "2.0",
                        apkUrl = "https://github.com/example/addon.apk",
                        apkSha256 = SHA_256,
                        sizeBytes = 10L,
                        signingCertificateSha256 = SHA_256,
                    ),
                    iconUrl = null,
                    repositoryUrl = null,
                ),
                installedMetadata = null,
                managementEndpoint = null,
                installation = AddonInstallationState.NotInstalled,
                compatibility = AddonCompatibility.Compatible,
                trust = AddonTrustState.NotInstalled,
                grantedHostCapabilities = emptySet(),
                managementBlockReason = AddonManagementBlockReason.ADDON_NOT_INSTALLED,
            ),
        ),
        catalogStatus = AddonRegistrySourceStatus.Fresh,
        discoveryStatus = AddonRegistrySourceStatus.Fresh,
        authorizationValidUntilEpochMillis = VALID_UNTIL_EPOCH_MILLIS,
        isInitialized = true,
    )

    private fun verifiedApk() = AddonArtifactPreparationResult.Ready(
        VerifiedAddonApk(
            addonId = ADDON_ID,
            packageName = PACKAGE_NAME,
            versionCode = 2L,
            sha256 = SHA_256,
            signingCertificateSha256 = SHA_256,
            sizeBytes = 10L,
            file = File("addon.apk"),
        ),
    )

    private fun AddonActionResult.failureReason(): AddonActionFailure =
        (this as AddonActionResult.Failed).reason

    private class FakeRegistry(
        initialState: AddonRegistryState,
    ) : AddonRegistry {

        private val mutableState = MutableStateFlow(initialState)

        override val state: StateFlow<AddonRegistryState> = mutableState

        fun update(state: AddonRegistryState) {
            mutableState.value = state
        }

        override suspend fun refresh(
            mode: AddonRegistryRefreshMode,
        ): AddonRegistryState = state.value

        override suspend fun ensureInitialized(): AddonRegistryState =
            state.value

        override fun authorizationState(packageName: String?): AddonRegistryState =
            state.value
    }

    private companion object {
        val ADDON_ID = AddonId("dev.openksenax.addon.example")
        const val PACKAGE_NAME = "dev.openksenax.example"
        val SHA_256 = "A".repeat(64)
        const val VALID_UNTIL_EPOCH_MILLIS = 100L
    }
}
