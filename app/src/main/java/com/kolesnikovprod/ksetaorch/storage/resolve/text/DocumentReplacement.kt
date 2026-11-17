package com.kolesnikovprod.ksetaorch.storage.resolve.text

import kotlinx.coroutines.CancellationException

/**
 * Commit provider-документа отделён от удаления backup. После promotion ошибка
 * cleanup оставляет новый target и backup; rollback больше не запускается.
 * При отказе promotion исходник восстанавливается по возможности, иначе backup
 * сохраняется для ручного восстановления. После rename helper сохраняет новый
 * URI до проверки имени, чтобы при отказе проверить/удалить актуальный документ.
 * Вызов требует общей блокировки текстовых операций.
 * @since 0.4
 */
internal object DocumentReplacement {
    fun <T : Any> replace(
        original: T,
        temporary: T,
        writeTemporary: (T) -> Unit,
        moveToBackup: (T) -> T?,
        promote: (T) -> T?,
        restore: (T) -> T?,
        delete: (T) -> Boolean,
        verifyPromotion: (T) -> Boolean = { true },
    ): T? {
        var backup: T? = null
        var currentTemporary = temporary
        val committed = try {
            writeTemporary(temporary)
            val saved = moveToBackup(original)
            if (saved == null) {
                cleanup { delete(temporary) }
                return null
            }
            backup = saved
            val promoted = promote(temporary)
            if (promoted != null) currentTemporary = promoted
            if (promoted == null || !verifyPromotion(promoted)) {
                // Освобождаем target до rollback, используя URI после rename.
                cleanup { delete(currentTemporary) }
                cleanup { restore(saved) }
                return null
            }
            promoted
        } catch (exception: Exception) {
            cleanup { delete(currentTemporary) }
            backup?.let { saved -> cleanup { restore(saved) } }
            if (exception is CancellationException) throw exception
            return null
        }

        backup?.let { saved -> cleanup { delete(saved) } }
        return committed
    }

    private fun cleanup(action: () -> Any?) {
        try {
            action()
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            // Сохранённые target/backup остаются доступны после отказа provider-а.
        }
    }
}
