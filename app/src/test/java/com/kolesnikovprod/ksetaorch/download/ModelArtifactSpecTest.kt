package com.kolesnikovprod.ksetaorch.download

import com.kolesnikovprod.ksetaorch.download.domain.data.ModelArtifactSpec
import java.util.UUID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelArtifactSpecTest {
    private val artifact = ModelArtifactSpec(
        url = "https://example.org/revision/model.bin",
        localFileName = "model.bin",
        storageDirectoryName = "model",
        expectedSizeBytes = 1024L,
        expectedSha256 = "a".repeat(64),
    )

    @Test
    fun stagingNameIdentifiesCurrentRevisionAndPreservesLegacyUuidNames() {
        val uuid = UUID.randomUUID()
        assertTrue(artifact.ownsStagingFileName(artifact.stagingFileName()))
        assertTrue(artifact.ownsStagingFileName("model.bin.$uuid.partial"))
        assertFalse(artifact.ownsStagingFileName(artifact.copy(expectedSha256 = "b".repeat(64)).stagingFileName()))
        assertFalse(artifact.ownsStagingFileName("another.bin.$uuid.partial"))
        assertFalse(artifact.ownsStagingFileName("model.bin.not-a-uuid.partial"))
    }

    @Test
    fun rejectsInvalidUrlsAndNonLocalPathSegments() {
        listOf(
            "http://example.org/model", "https:///model",
            "https://someone@example.org/model", "https://example.org/model#fragment",
        ).forEach { url ->
            assertThrows(IllegalArgumentException::class.java) { artifact.copy(url = url) }
        }
        listOf(".", "..", "../model", "sub\\model", "C:relative", "bad\u0000path").forEach { segment ->
            assertThrows(IllegalArgumentException::class.java) { artifact.copy(localFileName = segment) }
            assertThrows(IllegalArgumentException::class.java) { artifact.copy(storageDirectoryName = segment) }
        }
    }
}
