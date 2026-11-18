package com.kolesnikovprod.ksetaorch.addons.storage

import com.kolesnikovprod.ksetaorch.addons.identity.AddonIdentityPolicy
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistrySourceStatus
import com.kolesnikovprod.ksetaorch.addons.registry.AddonRegistryState
import com.kolesnikovprod.ksetaorch.addons.registry.RegisteredAddon
import com.kolesnikovprod.ksetaorch.addons.storage.contract.AddonLocalStore
import com.kolesnikovprod.ksetaorch.addons.storage.contract.InstalledAddonRecord
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Материализует metadata и баннеры из registry в приватном хранилище хоста.
 * APK остаётся в download cache до истечения срока хранения, поскольку
 * системный установщик может обращаться к нему после передачи URI.
 *
 * @since 0.4
 */
internal class FileAddonLocalStore(
    private val layout: AddonFileLayout,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    },
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AddonLocalStore {

    private val mutex = Mutex()

    override suspend fun reconcile(
        registryState: AddonRegistryState,
    ): List<InstalledAddonRecord> = withContext(ioDispatcher) {
        mutex.withLock {
            val installedAddons = registryState.addons.filter(RegisteredAddon::isInstalled)
            if (registryState.discoveryStatus != AddonRegistrySourceStatus.Fresh) {
                return@withLock installedAddons.mapNotNull { addon ->
                    readProjection(requireNotNull(addon.installedMetadata).packageName)
                        ?.takeIf { it.addonId == addon.addonId.value }
                }
            }

            val records = installedAddons.map(::reconcileInstalled)
            val visiblePackages = records.mapTo(mutableSetOf(), InstalledAddonRecord::packageName)
            // Rejected management metadata does not prove that Android removed the APK.
            registryState.discoveryIssues.mapNotNullTo(visiblePackages) { it.packageName }
            clearRemovedProjections(visiblePackages)
            clearExpiredTransfers()
            if (registryState.catalogStatus == AddonRegistrySourceStatus.Fresh) {
                clearExpiredCatalogBanners(registryState.addons)
            }
            records
        }
    }

    override suspend fun read(packageName: String): InstalledAddonRecord? =
        withContext(ioDispatcher) {
            mutex.withLock {
                readProjection(packageName)
            }
        }

    private fun readProjection(packageName: String): InstalledAddonRecord? {
        return readRecord(layout.installedMetadata(packageName))
            ?.takeIf { it.packageName == packageName }
            ?: readRecord(legacyMetadata(packageName))?.takeIf { it.packageName == packageName }
    }

    private fun reconcileInstalled(addon: RegisteredAddon): InstalledAddonRecord {
        val installed = requireNotNull(addon.installedMetadata)
        val packageName = installed.packageName
        val published = addon.catalogMetadata
        val directory = layout.packageDirectory(packageName)
        require(layout.isOwnedPath(directory))
        Files.createDirectories(directory.toPath())
        migrateLegacyProjection(packageName)

        val metadataFile = layout.installedMetadata(packageName)
        val pendingMetadata = metadataFile.resolveSibling(metadataFile.name + PENDING_SUFFIX)
        Files.deleteIfExists(pendingMetadata.toPath())
        val stored = readRecord(metadataFile)
        val previous = stored?.takeIf {
            it.addonId == addon.addonId.value && it.packageName == packageName
        }
        val expectedBannerSha256 = if (published != null) {
            published.bannerArtifact?.sha256
        } else {
            previous?.expectedBannerSha256
        }
        val bannerSha256 = reconcileBanner(addon, packageName, previous)
        val installedAt = installed.firstInstallTimeEpochMillis.takeIf { it > 0L }
            ?: previous?.installedAtEpochMillis
            ?: currentTimeMillis().coerceAtLeast(0L)
        val updatedAt = installed.lastUpdateTimeEpochMillis.takeIf { it > 0L }
            ?: previous?.lastUpdatedAtEpochMillis
            ?: installedAt

        val record = InstalledAddonRecord(
            addonId = addon.addonId.value,
            packageName = packageName,
            displayName = published?.displayName ?: previous?.displayName ?: addon.displayName,
            shortDescription = published?.shortDescription ?: previous?.shortDescription.orEmpty(),
            fullDescription = if (published != null) published.fullDescription else previous?.fullDescription,
            versionCode = installed.versionCode,
            versionName = installed.versionName,
            installedAtEpochMillis = installedAt,
            lastUpdatedAtEpochMillis = updatedAt,
            repositoryUrl = if (published != null) published.repositoryUrl else previous?.repositoryUrl,
            requiredHostCapabilities = if (published != null) {
                (published.requiredHostCapabilities + addon.grantedHostCapabilities)
                    .map { it.value }.sorted()
            } else {
                previous?.requiredHostCapabilities ?: addon.grantedHostCapabilities
                    .map { it.value }.sorted()
            },
            apkSha256 = published?.installArtifact
                ?.takeIf { it.versionCode == installed.versionCode }
                ?.apkSha256
                ?: previous?.takeIf { published == null && it.versionCode == installed.versionCode }
                    ?.apkSha256,
            bannerSha256 = bannerSha256,
            expectedBannerSha256 = expectedBannerSha256,
        )
        if (stored != record) {
            writeRecord(metadataFile, pendingMetadata, record)
        }
        return record
    }

    private fun reconcileBanner(
        addon: RegisteredAddon,
        packageName: String,
        previous: InstalledAddonRecord?,
    ): String? {
        val fallback = previous?.bannerSha256
            ?.takeIf { layout.installedBanner(packageName, it).isFile }
        val published = addon.catalogMetadata
        if (published == null) {
            return previous?.expectedBannerSha256
                ?.takeIf { layout.installedBanner(packageName, it).isFile }
                ?: fallback
        }
        val sha256 = published.bannerArtifact?.sha256
        if (sha256 == null) {
            clearObsoleteInstalledBanners(packageName, keep = null)
            return null
        }

        val installedBanner = layout.installedBanner(packageName, sha256)
        val cachedBanner = layout.temporaryBanner(addon.addonId, sha256)
        if (!installedBanner.isFile && cachedBanner.isFile) {
            moveAtomically(cachedBanner, installedBanner)
        }
        if (!installedBanner.isFile) return fallback

        clearObsoleteInstalledBanners(packageName, keep = installedBanner)
        return sha256
    }

    private fun clearObsoleteInstalledBanners(packageName: String, keep: File?) {
        layout.packageDirectory(packageName).listFiles().orEmpty()
            .filter { it != keep && BANNER_FILE_NAME.matches(it.name) }
            .forEach { it.delete() }
    }

    private fun migrateLegacyProjection(packageName: String) {
        val legacyMetadata = legacyMetadata(packageName)
        val legacy = readRecord(legacyMetadata)
            ?.takeIf { it.packageName == packageName }
            ?: return
        val metadata = layout.installedMetadata(packageName)
        if (!metadata.isFile) {
            legacy.bannerSha256?.let { sha256 ->
                val banner = layout.installedBanner(packageName, sha256)
                val previousBanner = legacyMetadata.resolveSibling(banner.name)
                if (!banner.isFile && previousBanner.isFile) {
                    moveAtomically(previousBanner, banner)
                }
            }
            moveAtomically(legacyMetadata, metadata)
        }
        clearLegacyProjection(requireNotNull(legacyMetadata.parentFile))
    }

    private fun legacyMetadata(packageName: String): File =
        layout.legacyPackageDirectory(packageName).resolve(AddonFileLayout.METADATA_FILE_NAME)

    private fun clearRemovedProjections(visiblePackages: Set<String>) {
        layout.packagesDirectory.listFiles().orEmpty()
            .filter { it.isDirectory && it.name !in visiblePackages }
            .forEach(::deleteOwnedDirectory)

        layout.rootDirectory.listFiles().orEmpty()
            .filter { it.isDirectory && it != layout.packagesDirectory }
            .forEach { directory ->
                val record = readRecord(directory.resolve(AddonFileLayout.METADATA_FILE_NAME))
                if (record != null &&
                    record.packageName !in visiblePackages &&
                    AddonIdentityPolicy.isSupportedPackageName(record.packageName) &&
                    layout.legacyPackageDirectory(record.packageName) == directory
                ) {
                    clearLegacyProjection(directory)
                }
            }
    }

    private fun clearLegacyProjection(directory: File) {
        if (directory == layout.temporaryDirectory) {
            // The old layout allowed a package with leaf "temp".
            directory.listFiles().orEmpty().filter {
                it.name == AddonFileLayout.METADATA_FILE_NAME ||
                    it.name == LEGACY_INSTALLED_APK ||
                    BANNER_FILE_NAME.matches(it.name)
            }.forEach { it.delete() }
        } else {
            deleteOwnedDirectory(directory)
        }
    }

    private fun clearExpiredTransfers() {
        val oldestAllowed = currentTimeMillis() - TEMPORARY_TRANSFER_RETENTION_MILLIS
        layout.temporaryDirectory.listFiles().orEmpty()
            .filter {
                it.isFile && STAGED_TRANSFER_NAME.matches(it.name) &&
                    it.lastModified() in 1L until oldestAllowed
            }
            .forEach { it.delete() }
        layout.rootDirectory.listFiles().orEmpty()
            .filter {
                it.isFile && LEGACY_APK_FILE_NAME.matches(it.name) &&
                    it.lastModified() in 1L until oldestAllowed
            }
            .forEach { it.delete() }
    }

    private fun clearExpiredCatalogBanners(addons: List<RegisteredAddon>) {
        val oldestAllowed = currentTimeMillis() - CATALOG_BANNER_RETENTION_MILLIS
        val expectedNames = addons.mapNotNullTo(mutableSetOf()) { addon ->
            val sha256 = addon.catalogMetadata?.bannerArtifact?.sha256 ?: return@mapNotNullTo null
            layout.temporaryBanner(addon.addonId, sha256).name
        }
        layout.temporaryDirectory.listFiles().orEmpty().filter {
            it.isFile && CATALOG_BANNER_NAME.matches(it.name) &&
                it.name !in expectedNames && it.lastModified() in 1L until oldestAllowed
        }.forEach { it.delete() }
    }

    private fun writeRecord(
        destination: File,
        pending: File,
        record: InstalledAddonRecord,
    ) {
        try {
            FileOutputStream(pending).use { output ->
                output.write(json.encodeToString(record).toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            moveAtomically(pending, destination)
        } finally {
            pending.delete()
        }
    }

    private fun readRecord(file: File): InstalledAddonRecord? {
        if (!file.isFile || !layout.isOwnedPath(file)) return null
        return try {
            val record = json.decodeFromString<InstalledAddonRecord>(file.readText())
            val bannerSha256 = record.bannerSha256?.fileSha256OrNull()
            val expectedSha256 = record.expectedBannerSha256?.fileSha256OrNull()
            if (bannerSha256 == record.bannerSha256 && expectedSha256 == record.expectedBannerSha256) {
                record
            } else {
                record.copy(bannerSha256 = bannerSha256, expectedBannerSha256 = expectedSha256)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }
    }

    private fun moveAtomically(source: File, destination: File) {
        require(layout.isOwnedPath(source) && layout.isOwnedPath(destination))
        Files.move(source.toPath(), destination.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun deleteOwnedDirectory(directory: File) {
        require(layout.isOwnedPath(directory))
        require(directory.canonicalFile != layout.rootDirectory.canonicalFile)
        if (!directory.deleteRecursively() && directory.exists()) {
            throw IOException("Cannot delete ${directory.name}")
        }
    }

    private companion object {
        const val LEGACY_INSTALLED_APK = "addon.apk"
        const val PENDING_SUFFIX = ".pending"
        const val TEMPORARY_TRANSFER_RETENTION_MILLIS = 24L * 60 * 60 * 1_000
        const val CATALOG_BANNER_RETENTION_MILLIS = 30 * TEMPORARY_TRANSFER_RETENTION_MILLIS
        val BANNER_FILE_NAME = Regex("banner-[A-F0-9]{64}\\.asset")
        val CATALOG_BANNER_NAME = Regex("[a-z0-9][a-z0-9._-]*-[A-F0-9]{64}\\.banner")
        val LEGACY_APK_FILE_NAME = Regex("[a-z0-9][a-z0-9._-]*-[1-9][0-9]{0,18}\\.apk")
        val STAGED_TRANSFER_NAME = Regex(
            "(?:[a-z0-9][a-z0-9._-]*-[1-9][0-9]{0,18}(?:-[A-F0-9]{64})?\\.apk|" +
                "banner-download-[a-zA-Z0-9_-]+\\.tmp)(?:\\.part)?",
        )
    }
}
