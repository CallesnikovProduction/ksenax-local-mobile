package com.kolesnikovprod.ksetaorch.addons.catalog.cache

import android.content.Context
import com.kolesnikovprod.ksetaorch.addons.catalog.MAXIMUM_CATALOG_BYTES
import com.kolesnikovprod.ksetaorch.addons.catalog.serialization.decodeCatalogUtf8
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.nio.charset.CharacterCodingException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Файловый кэш registry JSON во внутреннем storage OKx.
 *
 * Запись выполняется через временный файл,
 * чтобы не оставить частично записанный JSON.
 *
 * @since 0.3
 */
class FileAddonCatalogCache internal constructor(
    filesDirectory: File,
    fileName: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AddonCatalogCache {

    /**
     * Открывает кэш каталога во внутреннем хранилище приложения.
     *
     * @since 0.4
     */
    constructor(
        context: Context,
        fileName: String,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(context.filesDir, fileName, ioDispatcher)

    init {
        require(fileName.isNotBlank()) {
            "fileName must not be blank"
        }
        require(fileName != "." && fileName != ".." && fileName == File(fileName).name) {
            "fileName must be a file name, not a path"
        }
    }

    private val cacheDirectory = File(
        filesDirectory,
        "addon-catalog",
    )

    private val catalogFile = File(
        cacheDirectory,
        fileName,
    )

    override suspend fun read(): CachedAddonCatalog? {
        return withContext(ioDispatcher) {
            if (!catalogFile.isFile) {
                return@withContext null
            }

            val rawDocument = try {
                catalogFile.inputStream().use { input ->
                    val size = input.channel.size()
                    if (size !in 1L..MAXIMUM_CATALOG_BYTES.toLong()) {
                        null
                    } else {
                        val bytes = ByteArray(size.toInt())
                        DataInputStream(input).readFully(bytes)
                        bytes.decodeCatalogUtf8()
                    }
                }
            } catch (_: CharacterCodingException) {
                null
            }

            if (rawDocument == null) {
                Files.deleteIfExists(catalogFile.toPath())
                return@withContext null
            }

            CachedAddonCatalog(rawDocument, catalogFile.lastModified())
        }
    }

    override suspend fun write(rawDocument: String) {
        withContext(ioDispatcher) {
            val bytes = rawDocument.toByteArray(Charsets.UTF_8)
            if (bytes.size !in 1..MAXIMUM_CATALOG_BYTES) {
                throw IOException("Catalog document exceeds its cache limits")
            }
            Files.createDirectories(cacheDirectory.toPath())

            val temporaryFile = File.createTempFile(
                "catalog-${catalogFile.name}.",
                ".tmp",
                cacheDirectory,
            )

            try {
                temporaryFile.outputStream().use { output ->
                    output.write(bytes)
                    output.fd.sync()
                }
                Files.move(
                    temporaryFile.toPath(),
                    catalogFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } finally {
                temporaryFile.delete()
            }
        }
    }

    override suspend fun clear() {
        withContext(ioDispatcher) {
            Files.deleteIfExists(catalogFile.toPath())
        }
    }
}
