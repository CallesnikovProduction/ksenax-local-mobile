
package com.kolesnikovprod.ksetaorch.download.domain.data

import java.net.URI
import java.util.Locale
import java.util.UUID

internal val SHA256_REGEX_PATTERN = Regex("^[a-fA-F0-9]{64}$")

/**
 * **Описывает скачиваемый runtime-артефакт модели.**
 *
 * Содержит источник загрузки, параметры локального хранения
 * и ожидаемые характеристики файла для проверки целостности.
 *
 * @property url HTTPS-адрес артефакта.
 * @property localFileName имя локального файла.
 * @property storageDirectoryName имя директории хранения модели.
 * @property expectedSizeBytes ожидаемый размер файла в байтах.
 * @property expectedSha256 ожидаемая SHA-256 в шестнадцатеричном формате.
 *
 * @throws IllegalArgumentException при некорректных параметрах.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
internal data class ModelArtifactSpec(
    val url: String,
    val localFileName: String,
    val storageDirectoryName: String,
    val expectedSizeBytes: Long,
    val expectedSha256: String,
) {

    init {
        require(isModelArtifactUrl(url)) {
            "Model artifact URL must be HTTPS without credentials"
        }

        require(isModelPathSegment(localFileName)) {
            "Local model file name must be a single path segment"
        }

        require(isModelPathSegment(storageDirectoryName)) {
            "Model storage directory must be a single path segment"
        }

        require(expectedSizeBytes > 0L) {
            "Expected model size must be positive"
        }

        require(expectedSha256.matches(SHA256_REGEX_PATTERN)) {
            "Expected model SHA256 must contain 64 hex characters"
        }
    }

    /** @since 0.4 */
    fun stagingFileName(): String =
        "$localFileName.${expectedSha256.lowercase(Locale.ROOT)}.${UUID.randomUUID()}.partial"

    /**
     * Принимает имя текущей версии или прежнее имя без контрольной суммы.
     * Для прежних имён остаются обязательными pinned URL и проверка SHA-256.
     *
     * @since 0.4
     */
    fun ownsStagingFileName(name: String): Boolean {
        val prefix = "$localFileName."
        if (!name.startsWith(prefix) || !name.endsWith(".partial")) return false
        val parts = name.removePrefix(prefix).removeSuffix(".partial").split('.')
        return when (parts.size) {
            1 -> STAGING_UUID.matches(parts.single())
            2 -> expectedSha256.equals(parts[0], ignoreCase = true) && STAGING_UUID.matches(parts[1])
            else -> false
        }
    }

    private companion object {
        val STAGING_UUID = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
    }
}

internal fun isModelPathSegment(value: String): Boolean =
    value.isNotBlank() && value != "." && value != ".." &&
        value.none { it == '/' || it == '\\' || it == ':' || it.isISOControl() }

internal fun isModelArtifactUrl(value: String): Boolean {
    val uri = try {
        URI(value)
    } catch (_: java.net.URISyntaxException) {
        return false
    }
    return uri.scheme == "https" && !uri.host.isNullOrBlank() &&
        uri.userInfo == null && uri.fragment == null
}
