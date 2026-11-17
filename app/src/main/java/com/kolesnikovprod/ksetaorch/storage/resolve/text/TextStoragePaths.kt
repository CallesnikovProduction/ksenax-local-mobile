package com.kolesnikovprod.ksetaorch.storage.resolve.text

import java.io.File
import java.io.IOException
import java.nio.file.Files

/**
 * Проверки файловых путей текстового storage без зависимости от Android.
 *
 * @since 0.4
 */
internal object TextStoragePaths {
    /**
     * Возвращает канонического прямого потомка доверенной директории [parent].
     *
     * Имя не нормализуется и должно состоять из одного сегмента без NUL.
     * Символические ссылки в самом потомке запрещены, включая оборванные ссылки
     * и ссылки внутрь той же директории. Родитель канонизируется как доверенная
     * граница: системные alias-пути выше неё, например `/sdcard`, допустимы.
     * Для проверки нескольких уровней следует разрешать каждый сегмент отдельно.
     * Проверка не является защитой от конкурентной подмены после возврата.
     *
     * @throws IllegalArgumentException если имя не является одиночным сегментом.
     * @throws IOException если потомок является ссылкой, выходит из родителя
     * или файловая система не позволяет разрешить путь.
     * @since 0.4
     */
    fun resolveChild(parent: File, name: String): File {
        requireSingleName(name)
        val canonicalParent = parent.canonicalFile
        if (canonicalParent.exists() && !canonicalParent.isDirectory) {
            throw IOException("Text storage parent is not a directory.")
        }
        val child = File(canonicalParent, name)
        if (Files.isSymbolicLink(child.toPath())) {
            throw IOException("Symbolic links are not allowed in text storage.")
        }
        val canonicalChild = child.canonicalFile
        if (canonicalChild.parentFile != canonicalParent) {
            throw IOException("Text storage child escapes its parent directory.")
        }
        return canonicalChild
    }

    internal fun requireSingleName(name: String) {
        require(
            name.isNotBlank() && name != "." && name != ".." &&
                !name.endsWith('.') && !name.contains('/') &&
                !name.contains('\\') && !name.contains('\u0000') &&
                !File(name).isAbsolute
        ) { "Text storage name must be a single path segment without NUL." }
    }
}
