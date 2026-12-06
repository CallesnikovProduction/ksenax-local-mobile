package com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem

import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/**
 * **Атомарно публикует подготовленные файловые артефакты.**
 *
 * Проверяет безопасность путей и типов файлов без предварительного
 * удаления установленного артефакта. Требует исключительного владения путями.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal object ArtifactFileInstaller {

    /**
     * Атомарно переносит файл или директорию в целевое расположение.
     *
     * Отклоняет ссылки, специальные файлы и пересекающиеся пути.
     * При невозможности атомарного переноса не использует fallback.
     *
     * @return `true`, если публикация завершилась успешно.
     * @since 0.4
     */
    fun promote(
        candidate: java.io.File,
        installed: java.io.File,
    ): Boolean = try {
        val source = candidate.toPath().toAbsolutePath()
        val target = installed.toPath().toAbsolutePath()

        val normalizedSource = source.normalize()
        val normalizedTarget = target.normalize()
        val parent = target.parent

        if (
            parent == null ||
            hasLinkedAncestor(source) ||
            hasLinkedAncestor(target) ||
            normalizedSource.startsWith(normalizedTarget) ||
            normalizedTarget.startsWith(normalizedSource) ||
            !Files.isDirectory(parent, NOFOLLOW_LINKS) ||
            !isArtifact(source) ||
            (
                    Files.exists(target, NOFOLLOW_LINKS) &&
                            (!isArtifact(target) || Files.isSameFile(source, target))
                    )
        ) {
            false
        } else {
            // ATOMIC_MOVE отклоняет перенос между файловыми системами.
            // FileStore-запросы могут не поддерживаться Android-провайдерами.
            Files.move(
                source,
                target,
                ATOMIC_MOVE,
                REPLACE_EXISTING,
            )
            true
        }
    } catch (_: IOException) {
        false
    } catch (_: UncheckedIOException) {
        false
    } catch (_: InvalidPathException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /**
     * Проверяет наличие символических ссылок в пути и его предках.
     *
     * @since 0.4
     */
    private fun hasLinkedAncestor(
        path: java.nio.file.Path
    ): Boolean =
        generateSequence(path) { it.parent }
            .any { Files.isSymbolicLink(it) }

    /**
     * Проверяет допустимость файла или дерева директорий.
     *
     * Разрешает только обычные файлы и директории без символических ссылок.
     *
     * @since 0.4
     */
    private fun isArtifact(
        path: java.nio.file.Path
    ): Boolean {
        if (Files.isRegularFile(path, NOFOLLOW_LINKS)) {
            return true
        }

        if (!Files.isDirectory(path, NOFOLLOW_LINKS)) {
            return false
        }

        Files.walk(path).use { paths ->
            return paths.allMatch {
                Files.isRegularFile(it, NOFOLLOW_LINKS) ||
                        Files.isDirectory(it, NOFOLLOW_LINKS)
            }
        }
    }
}
