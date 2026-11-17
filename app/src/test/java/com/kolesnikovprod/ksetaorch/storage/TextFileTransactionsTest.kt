package com.kolesnikovprod.ksetaorch.storage

import com.kolesnikovprod.ksetaorch.storage.dto.KsenaxTextFileLocation
import com.kolesnikovprod.ksetaorch.storage.dto.KsenaxTextFileReadResult
import com.kolesnikovprod.ksetaorch.storage.dto.KsenaxTextFileStorageKind
import com.kolesnikovprod.ksetaorch.storage.dto.KsenaxTextFileWriteResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

/** Конкурентный append и отмена ожидающего writer-а. @since 0.4 */
class TextFileTransactionsTest {
    private val location = KsenaxTextFileLocation("test", KsenaxTextFileStorageKind.APP_PRIVATE)

    @Test fun concurrentAppendsAcrossCallersKeepEverySuccessfulBlock() = runTest {
        var text = ""
        val jobs = (1..30).map { id ->
            launch {
                TextFileTransactions.run {
                    val result = TextFileTransactions.update(
                        read = { yield(); KsenaxTextFileReadResult.Success(text, location) },
                        write = { updated ->
                            yield()
                            text = updated
                            KsenaxTextFileWriteResult.Success(location)
                        },
                        transform = { existing -> existing.orEmpty() + "$id\n" },
                    )
                    assertTrue(result is KsenaxTextFileWriteResult.Success)
                }
            }
        }
        jobs.forEach { it.join() }
        assertEquals((1..30).toSet(), text.lineSequence().filter { it.isNotBlank() }.map { it.toInt() }.toSet())
        assertEquals(30, text.lineSequence().count { it.isNotBlank() })
    }

    @Test fun readFailureNeverRunsTransformOrWriter() = runTest {
        val result = TextFileTransactions.update(
            read = { KsenaxTextFileReadResult.Failure("permission denied") },
            write = { error("Must not write after failed read") },
            transform = { error("Must not transform after failed read") },
        )
        assertEquals(KsenaxTextFileWriteResult.Failure("permission denied"), result)
    }

    @Test fun cancelledWaiterDoesNotMutateAndReleasedLockCanBeReused() = runTest {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var mutated = false
        val holder = launch {
            TextFileTransactions.run { entered.complete(Unit); release.await() }
        }
        entered.await()
        val waiter = launch { TextFileTransactions.run { mutated = true } }
        yield()
        waiter.cancelAndJoin()
        release.complete(Unit)
        holder.join()
        assertFalse(mutated)
        TextFileTransactions.run { mutated = true }
        assertTrue(mutated)
    }
}
