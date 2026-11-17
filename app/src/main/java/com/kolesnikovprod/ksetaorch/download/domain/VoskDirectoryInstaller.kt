package com.kolesnikovprod.ksetaorch.download.domain

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS

/**
 * Публикует проверенную Vosk-директорию только в свободное расположение.
 * Существующий root или backup может содержать пользовательские данные;
 * автоматическая замена, удаление и миграция этих данных запрещены.
 *
 * @since 0.4
 */
internal object VoskDirectoryInstaller {
    /**
     * Возвращает `false`, если отсутствие root или backup не подтверждено.
     * Ссылки, включая оборванные, также блокируют публикацию.
     * Вызывающий проверяет структуру кандидата и удерживает общий target lock
     * на время проверки путей и публикации; очистка кандидата принадлежит задаче.
     *
     * @since 0.4
     */
    fun publish(candidate: File, installed: File, backup: File): Boolean {
        if (!Files.notExists(installed.toPath(), NOFOLLOW_LINKS) ||
            !Files.notExists(backup.toPath(), NOFOLLOW_LINKS) ||
            !Files.isDirectory(candidate.toPath(), NOFOLLOW_LINKS)
        ) return false

        return ArtifactFileInstaller.promote(candidate, installed)
    }
}
