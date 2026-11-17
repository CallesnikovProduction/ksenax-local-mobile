package com.kolesnikovprod.ksetaorch.storage

import com.kolesnikovprod.ksetaorch.storage.resolve.text.DocumentReplacement
import java.io.IOException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test

/** Отказы provider-а до/после commit без реальных документов. @since 0.4 */
class DocumentReplacementTest {
    @Test fun backupCleanupFailureNeverRollsBackOrDeletesCommittedDocument() {
        val provider = Provider().apply { failCleanup = true }
        assertEquals("committed", provider.replace())
        assertEquals("new", provider.documents["committed"])
        assertEquals("old", provider.documents["backup"])
        assertEquals(0, provider.restores)
    }

    @Test fun failedPromotionRestoresOriginalUsingReturnedBackupIdentity() {
        val provider = Provider().apply { failPromotion = true }
        assertNull(provider.replace())
        assertEquals(mapOf("original" to "old"), provider.documents)
        assertEquals(1, provider.restores)
    }

    @Test fun failedRollbackKeepsBackupForRecovery() {
        val provider = Provider().apply { failPromotion = true; failRestore = true }
        assertNull(provider.replace())
        assertEquals(mapOf("backup" to "old"), provider.documents)
    }

    @Test fun renamedUriIsCleanedBeforeRollbackWhenNameCheckFailsOrThrows() {
        for (throws in listOf(false, true)) {
            val provider = Provider().apply { invalidName = true; nameQueryThrows = throws }
            assertNull(provider.replace())
            assertEquals(mapOf("original" to "old"), provider.documents)
            assertEquals(1, provider.restores)
        }
    }

    @Test fun streamFailureAndCancellationPreserveOriginal() {
        for (failure in listOf(IOException("disk full"), CancellationException("cancel"))) {
            val provider = Provider().apply { writeFailure = failure }
            if (failure is CancellationException) {
                assertSame(failure, assertThrows(CancellationException::class.java) { provider.replace() })
            } else {
                assertNull(provider.replace())
            }
            assertEquals(mapOf("original" to "old"), provider.documents)
        }
    }

    private class Provider {
        val documents = mutableMapOf("original" to "old", "temporary" to "new")
        var failCleanup = false
        var failPromotion = false
        var failRestore = false
        var writeFailure: Exception? = null
        var invalidName = false
        var nameQueryThrows = false
        var restores = 0

        fun replace(): String? = DocumentReplacement.replace(
            original = "original", temporary = "temporary",
            writeTemporary = { writeFailure?.let { throw it } },
            moveToBackup = { documents["backup"] = documents.remove(it)!!; "backup" },
            promote = {
                if (failPromotion) null else {
                    documents["committed"] = documents.remove(it)!!
                    "committed"
                }
            },
            restore = {
                restores++
                if (failRestore) null else {
                    documents["original"] = documents.remove(it)!!
                    "original"
                }
            },
            delete = {
                if (it == "backup" && failCleanup) throw IOException("permission revoked")
                documents.remove(it) != null
            },
            verifyPromotion = {
                assertEquals("committed", it)
                if (nameQueryThrows) throw IOException("provider query failed")
                !invalidName
            },
        )
    }
}
