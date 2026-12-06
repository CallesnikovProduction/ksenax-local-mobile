package com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem

import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS

/**
 * **Безопасно публикует подготовленную директорию Vosk-модели.**
 *
 * Запрещает замену существующей установки или backup, включая
 * символические ссылки, чтобы не затронуть пользовательские данные.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal object VoskDirectoryInstaller {

    /**
     * Публикует подготовленную директорию в свободное расположение.
     *
     * Вызывающий отвечает за проверку кандидата и удержание target lock.
     * Существующие root и backup блокируют публикацию.
     *
     * @return `true`, если директория успешно опубликована.
     * @since 0.4
     */
    fun publish(
        candidate: java.io.File,
        installed: java.io.File,
        backup: java.io.File,
    ): Boolean {
        return !(
                !Files.notExists(
                    installed.toPath(),
                    NOFOLLOW_LINKS,
                ) ||
                        !Files.notExists(
                            backup.toPath(),
                            NOFOLLOW_LINKS,
                        ) ||
                        !Files.isDirectory(
                            candidate.toPath(),
                            NOFOLLOW_LINKS,
                        )
                ) &&
                ArtifactFileInstaller.promote(candidate, installed)
    }
}
