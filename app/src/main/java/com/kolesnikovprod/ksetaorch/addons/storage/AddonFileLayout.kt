package com.kolesnikovprod.ksetaorch.addons.storage

import com.kolesnikovprod.ksetaorch.addons.identity.AddonIdentityPolicy
import dev.openksenax.addons.contract.AddonId
import java.io.File
import java.util.Locale

/**
 * Централизованно определяет on-disk layout addon-артефактов OpenKsenax.
 *
 * Класс отвечает только за построение и проверку host-owned filesystem
 * путей. Он не выполняет download, installation, serialization или
 * reconciliation самостоятельно.
 *
 * Временные артефакты размещаются в `addons/temp`, а подтверждённо
 * установленные Android packages получают отдельный каталог
 * `addons/.packages/<package-name>/`.
 *
 * Все имена файлов, зависящие от внешних идентификаторов или hashes,
 * нормализуются и валидируются перед использованием в пути.
 *
 * @property rootDirectory корневая директория addon storage.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
internal class AddonFileLayout(val rootDirectory: File) {

    /**
     * Директория временных addon-артефактов, ещё не переведённых
     * в installed projection.
     *
     * @since 0.3
     */
    val temporaryDirectory: File
        get() = rootDirectory.resolve(TEMPORARY_DIRECTORY_NAME)

    val packagesDirectory: File
        get() = rootDirectory.resolve(".packages")

    /**
     * Возвращает путь временного APK конкретного релиза аддона.
     *
     * Digest отделяет разные опубликованные APK с одинаковым versionCode,
     * в том числе когда прежний файл ещё открыт системным установщиком.
     *
     * @param addonId логический идентификатор аддона.
     * @param versionCode ожидаемый Android version code.
     * @param sha256 ожидаемый digest опубликованного APK.
     * @return путь внутри temporary storage.
     *
     * @since 0.4
     */
    fun temporaryApk(
        addonId: AddonId,
        versionCode: Long,
        sha256: String,
    ): File {
        require(versionCode > 0L)
        return temporaryDirectory.resolve(
            "${addonId.safeFileSegment()}-$versionCode-${sha256.fileSha256()}.apk",
        )
    }

    /**
     * Возвращает путь временного banner-артефакта аддона.
     *
     * SHA-256 нормализуется и валидируется до включения в имя файла.
     *
     * @since 0.3
     */
    fun temporaryBanner(
        addonId: AddonId,
        sha256: String,
    ): File {
        return temporaryDirectory.resolve(
            "${addonId.safeFileSegment()}-${sha256.fileSha256()}.banner",
        )
    }

    /**
     * Использует полный проверенный package name. APK с одинаковым
     * последним сегментом не разделяют файлы проекции.
     *
     * @since 0.4
     */
    fun packageDirectory(packageName: String): File {
        require(AddonIdentityPolicy.isSupportedPackageName(packageName))
        return packagesDirectory.resolve(packageName)
    }

    fun legacyPackageDirectory(packageName: String): File {
        return rootDirectory.resolve(
            requireNotNull(AddonIdentityPolicy.storagePackageLeafOrNull(packageName)),
        )
    }

    /**
     * Возвращает путь локального файла с баннером, имея SHA-256 внутри названия.
     *
     * ```
     * addons/.packages/<package-name>/banner-<SHA256>.asset
     * ```
     *
     * @since 0.3
     */
    fun installedBanner(
        packageName: String,
        sha256: String,
    ): File {
        return packageDirectory(packageName).resolve(
            "banner-${sha256.fileSha256()}.asset",
        )
    }

    /**
     * Возвращает путь локального файла с метаданными.
     *
     * ```
     * addons/.packages/<package-name>/metadata.json
     * ```
     *
     * @since 0.3
     */
    fun installedMetadata(packageName: String): File {
        return packageDirectory(packageName).resolve(METADATA_FILE_NAME)
    }

    /**
     * Проверяет, находится ли файл внутри корневого addon storage
     * или является самой корневой директорией.
     *
     * Сравнение выполняется по canonical path, чтобы избежать ложных
     * совпадений из-за `..` и других path-normalization особенностей.
     *
     * @since 0.3
     */
    fun isOwnedPath(file: File): Boolean {
        val root = rootDirectory.canonicalFile
        val candidate = file.canonicalFile
        return candidate == root ||
            candidate.path.startsWith(root.path + File.separator)
    }

    private fun AddonId.safeFileSegment(): String {
        require(AddonIdentityPolicy.isSupportedAddonId(this)) {
            "AddonId exceeds the host identity length limit"
        }
        return value
    }

    internal companion object {
        private const val TEMPORARY_DIRECTORY_NAME = "temp"
        const val METADATA_FILE_NAME = "metadata.json"
    }
}

private val SHA_256_FILE_PATTERN = Regex("[A-F0-9]{64}")

internal fun String.fileSha256OrNull(): String? =
    replace(":", "").trim().uppercase(Locale.ROOT)
        .takeIf(SHA_256_FILE_PATTERN::matches)

private fun String.fileSha256(): String =
    requireNotNull(fileSha256OrNull()) { "Invalid SHA-256" }
