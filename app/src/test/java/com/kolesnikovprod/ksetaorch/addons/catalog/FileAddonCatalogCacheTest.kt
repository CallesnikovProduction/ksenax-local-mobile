package com.kolesnikovprod.ksetaorch.addons.catalog

import com.kolesnikovprod.ksetaorch.addons.catalog.cache.FileAddonCatalogCache
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileAddonCatalogCacheTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun readsExistingUtf8CacheWithItsOriginalModificationTime() = runBlocking {
        val cache = FileAddonCatalogCache(temporaryFolder.root, "stable.json")
        val file = cacheFile()
        val document = "{\"title\":\"Каталог\"}"
        file.writeText(document, Charsets.UTF_8)
        file.setLastModified(1_600_000_000_000L)

        val cached = cache.read()

        assertEquals(document, cached?.rawDocument)
        assertEquals(file.lastModified(), cached?.storedAtEpochMillis)
    }

    @Test
    fun discardsOversizedCacheFile() = runBlocking {
        val cache = FileAddonCatalogCache(temporaryFolder.root, "stable.json")
        val file = cacheFile()
        file.writeBytes(ByteArray(MAXIMUM_CATALOG_BYTES + 1))

        assertNull(cache.read())
        assertFalse(file.exists())
    }

    @Test
    fun discardsCacheFileWithInvalidUtf8() = runBlocking {
        val cache = FileAddonCatalogCache(temporaryFolder.root, "stable.json")
        val file = cacheFile()
        file.writeBytes(byteArrayOf(0xC3.toByte(), 0x28))

        assertNull(cache.read())
        assertFalse(file.exists())
    }

    @Test
    fun replacesExistingCacheWithoutLeavingTemporaryFiles() = runBlocking {
        val cache = FileAddonCatalogCache(temporaryFolder.root, "stable.json")
        cache.write("previous")
        cache.write("current")

        assertEquals("current", cache.read()?.rawDocument)
        assertEquals(listOf("stable.json"), cacheFile().parentFile?.list()?.toList())
    }

    private fun cacheFile() = temporaryFolder.root.resolve("addon-catalog")
        .apply { mkdirs() }
        .resolve("stable.json")
}
