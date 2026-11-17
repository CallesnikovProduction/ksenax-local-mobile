package com.kolesnikovprod.ksetaorch.storage

import com.kolesnikovprod.ksetaorch.storage.dto.KsenaxTextFileReadResult
import com.kolesnikovprod.ksetaorch.storage.dto.KsenaxTextFileWriteResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Сериализует текстовые операции между экземплярами resolver-а в процессе.
 * Общая блокировка нужна и для alias-доступа к одной папке через MediaStore/SAF:
 * надёжно сопоставить произвольный tree URI с файловым путём невозможно.
 * Цена — независимые текстовые директории также обрабатываются последовательно.
 * Внешние редакторы и другие процессы этой блокировкой не охвачены.
 * @since 0.4
 */
internal object TextFileTransactions {
    private val mutex = Mutex()

    suspend fun <T> run(action: suspend () -> T): T = mutex.withLock { action() }

    /** Вызывается внутри run, через unlocked-методы backend-а. @since 0.4 */
    suspend fun update(
        read: suspend () -> KsenaxTextFileReadResult,
        write: suspend (String) -> KsenaxTextFileWriteResult,
        transform: (String?) -> String,
    ): KsenaxTextFileWriteResult {
        val existing = when (val result = read()) {
            is KsenaxTextFileReadResult.Success -> result.text
            is KsenaxTextFileReadResult.NotFound -> null
            is KsenaxTextFileReadResult.Failure ->
                return KsenaxTextFileWriteResult.Failure(result.message)
        }
        return write(transform(existing))
    }
}
