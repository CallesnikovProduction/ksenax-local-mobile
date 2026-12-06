package com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem

/**
 * **Рекурсивно удаляет файлы и директории без перехода по символическим ссылкам.**
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal object FileTreeDeleter {

    /**
     * Удаляет файл или дерево директорий, если они существуют.
     *
     * Символические ссылки удаляются без обхода их содержимого.
     *
     * @return `true`, если целевой путь отсутствует после операции.
     * @since 0.4
     */
    fun deleteIfExists(
        file: java.io.File
    ): Boolean {
        val path = file.toPath()

        if (java.nio.file.Files.isSymbolicLink(path)) {
            return java.nio.file.Files.deleteIfExists(path)
        }

        if (!file.exists()) {
            return true
        }

        if (!file.isDirectory) {
            return file.delete()
        }

        val children = file.listFiles() ?: return false
        val childrenDeleted = children.all(::deleteIfExists)

        return childrenDeleted && file.delete()
    }
}
