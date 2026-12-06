package com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime

/**
 * **Проверяет целостность файла по размеру и SHA-256.**
 *
 * Читает данные потоково с поддержкой кооперативной отмены.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal object FileIntegrityVerifier {

    /**
     * Сравнивает фактический размер и SHA-256 с ожидаемыми значениями.
     *
     * Проверяет отмену перед чтением каждого блока размером 128 КиБ.
     *
     * @return `true`, если размер и контрольная сумма совпадают.
     * @since 0.4
     */
    fun matches(
        file: java.io.File,
        expectedSizeBytes: Long,
        expectedSha256: String,
        checkActive: () -> Unit = {},
    ): Boolean {
        require(expectedSizeBytes > 0L)
        require(expectedSha256.matches(
            com.kolesnikovprod.ksetaorch.download.domain.data.SHA256_REGEX_PATTERN
        ))

        val identity = identityOf(file)
        if (identity?.size != expectedSizeBytes) {
            return false
        }

        return calculateSha256(file, expectedSizeBytes, checkActive)
            ?.equals(expectedSha256, ignoreCase = true) == true &&
            identityOf(file) == identity
    }

    /**
     * Возвращает признаки файла для проверки его актуальности при публикации.
     *
     * @since 0.4
     */
    fun identityOf(file: File): FileIdentity? {
        val attributes = try {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        } catch (_: NoSuchFileException) {
            return null
        }
        if (!attributes.isRegularFile) return null
        return FileIdentity(attributes.size(), attributes.lastModifiedTime(), attributes.fileKey())
    }

    /** @since 0.4 */
    data class FileIdentity(val size: Long, val lastModified: FileTime, val fileKey: Any?)

    /**
     * Вычисляет SHA-256 и контролирует фактический объём прочитанных данных.
     *
     * @return хеш файла или `null` при несовпадении размера.
     * @since 0.4
     */
    private fun calculateSha256(
        file: java.io.File,
        expectedSizeBytes: Long,
        checkActive: () -> Unit,
    ): String? {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(128 * 1024)
        var totalBytes = 0L

        file.inputStream().use { inputStream ->
            while (true) {
                checkActive()

                val readBytes = inputStream.read(buffer)

                if (readBytes == -1) {
                    break
                }

                totalBytes += readBytes

                if (totalBytes > expectedSizeBytes) {
                    return null
                }

                digest.update(buffer, 0, readBytes)
            }
        }

        if (
            totalBytes != expectedSizeBytes ||
            file.length() != expectedSizeBytes
        ) {
            return null
        }

        return digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }
}
