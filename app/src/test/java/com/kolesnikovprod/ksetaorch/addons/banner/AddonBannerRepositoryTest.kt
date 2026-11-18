package com.kolesnikovprod.ksetaorch.addons.banner

import com.kolesnikovprod.ksetaorch.addons.remote.AddonRemoteFileFailure
import com.kolesnikovprod.ksetaorch.addons.remote.AddonRemoteFileResult
import com.kolesnikovprod.ksetaorch.addons.storage.AddonFileLayout
import dev.openksenax.addons.contract.AddonId
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AddonBannerRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun invalidDownloadedBannerNeverReachesTheCanonicalCachePath() = runTest {
        val layout = AddonFileLayout(temporaryFolder.root)
        val canonical = layout.temporaryBanner(ADDON_ID, SHA256)
        val repository = KtorVerifiedAddonBannerRepository(
            downloadFile = { request ->
                request.destination.writeText("corrupt banner")
                assertFalse(canonical.exists())
                AddonRemoteFileResult.Downloaded(request.destination, request.destination.length())
            },
            fileLayout = layout,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        val result = repository.load(ADDON_ID, PACKAGE_NAME, false, URL, SHA256)

        assertEquals(AddonBannerLoadResult.Failed(AddonBannerFailure.VERIFICATION_FAILED), result)
        assertFalse(canonical.exists())
        assertTrue(layout.temporaryDirectory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun cancellingOneLoadLeavesTheOtherLoadsStagingFileIntact() = runTest {
        val layout = AddonFileLayout(temporaryFolder.root)
        val firstStarted = CompletableDeferred<File>()
        val secondStarted = CompletableDeferred<File>()
        val downloadResult = CompletableDeferred<AddonRemoteFileResult>()
        val repository = KtorVerifiedAddonBannerRepository(
            downloadFile = { request ->
                if (!firstStarted.complete(request.destination)) {
                    secondStarted.complete(request.destination)
                }
                downloadResult.await()
            },
            fileLayout = layout,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        val first = async { repository.load(ADDON_ID, PACKAGE_NAME, false, URL, SHA256) }
        val firstStaged = firstStarted.await()
        val second = async { repository.load(ADDON_ID, PACKAGE_NAME, false, URL, SHA256) }
        val secondStaged = secondStarted.await()
        first.cancelAndJoin()

        assertNotEquals(firstStaged, secondStaged)
        assertFalse(firstStaged.exists())
        assertTrue(secondStaged.exists())
        downloadResult.complete(AddonRemoteFileResult.Failed(AddonRemoteFileFailure.NETWORK_UNAVAILABLE, null))
        assertEquals(AddonBannerLoadResult.Failed(AddonBannerFailure.DOWNLOAD_FAILED), second.await())
        assertTrue(layout.temporaryDirectory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun offlineLoadRejectsAChangedCachedBannerWithoutStartingNetwork() = runTest {
        val layout = AddonFileLayout(temporaryFolder.root)
        layout.packageDirectory(PACKAGE_NAME).mkdirs()
        layout.installedBanner(PACKAGE_NAME, SHA256).writeText("corrupt banner")
        val repository = KtorVerifiedAddonBannerRepository(
            downloadFile = { error("An installed offline banner cannot trigger network IO") },
            fileLayout = layout,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        val result = repository.load(ADDON_ID, PACKAGE_NAME, true, null, SHA256)

        assertEquals(AddonBannerLoadResult.Failed(AddonBannerFailure.LOCAL_ASSET_UNAVAILABLE), result)
    }

    private companion object {
        val ADDON_ID = AddonId("example")
        val SHA256 = "A".repeat(64)
        const val PACKAGE_NAME = "dev.example.addon"
        const val URL = "https://example.org/banner.png"
    }
}
