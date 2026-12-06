package com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem

import java.io.EOFException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

/**
 * **Безопасно распаковывает ZIP-архив в staging-директорию.**
 *
 * Ограничивает размер и количество записей, предотвращает выход за
 * пределы директории и очищает результат при ошибке или отмене.
 * Не публикует распакованный артефакт.
 *
 * @since 0.4
 * @author Stephan Kolesnikov
 */
internal object SafeZipExtractor {

    private const val MAX_EXTRACTED_BYTES = 512L * 1024 * 1024
    private const val MAX_ENTRIES = 4096
    private const val BUFFER_SIZE = 128 * 1024

    /**
     * Распаковывает архив в новую или пустую staging-директорию.
     *
     * Проверяет пути и фактический объём данных. [checkActive] вызывается
     * перед обработкой каждой записи и чтением очередного блока.
     * Вызывающий должен исключить конкурентное изменение файлов.
     *
     * @return `true`, если архив полностью распакован.
     * @since 0.4
     */
    fun extract(
        archive: java.io.File,
        output: java.io.File,
        checkActive: () -> Unit = {},
    ): Boolean {
        var ownsOutput = false
        var outputExisted = false
        var complete = false

        try {
            checkActive()

            val outputPath = output.toPath().toAbsolutePath()

            if (
                generateSequence(outputPath) { it.parent }
                    .any { Files.isSymbolicLink(it) } ||
                !Files.isRegularFile(
                    archive.toPath(),
                    NOFOLLOW_LINKS
                )
            ) {
                return false
            }

            val root = output.canonicalFile

            if (
                archive
                    .canonicalFile
                    .toPath()
                    .startsWith(root.toPath())
            ) {
                return false
            }

            outputExisted = Files.exists(outputPath, NOFOLLOW_LINKS)

            if (
                outputExisted &&
                (!output.isDirectory || output.list()?.isEmpty() != true)
            ) {
                return false
            }

            // Проверяем центральный каталог ZIP до начала распаковки.
            val expectedEntries = ZipFile(archive).use { it.size() }

            if (expectedEntries > MAX_ENTRIES) {
                return false
            }

            if (!outputExisted && !output.mkdirs()) {
                return false
            }

            ownsOutput = true

            val buffer = ByteArray(BUFFER_SIZE)
            var totalBytes = 0L
            var entries = 0

            ZipInputStream(archive.inputStream().buffered()).use { zip ->
                while (true) {
                    checkActive()

                    val entry = zip.nextEntry ?: break

                    if (++entries > MAX_ENTRIES) {
                        return false
                    }

                    val name = entry.name

                    if (
                        name.isEmpty() ||
                        name.startsWith('/') ||
                        name.contains('\\') ||
                        name.contains(':')
                    ) {
                        return false
                    }

                    val destination = java.io.File(root, name)
                                            .canonicalFile

                    if (
                        destination == root ||
                        !destination.toPath().startsWith(root.toPath())
                    ) {
                        return false
                    }

                    if (entry.isDirectory) {
                        if (!destination.isDirectory && !destination.mkdirs()) {
                            return false
                        }
                    } else {
                        val parent = destination.parentFile ?: return false

                        if (!parent.isDirectory && !parent.mkdirs()) {
                            return false
                        }

                        if (!destination.createNewFile()) {
                            return false
                        }
                    }

                    // Читаем даже записи директорий: они не должны содержать данные.
                    val sink = if (entry.isDirectory) {
                        null
                    } else {
                        destination.outputStream()
                    }

                    sink.use {
                        while (true) {
                            checkActive()

                            val read = zip.read(buffer)

                            if (read == -1) {
                                break
                            }

                            if (read.toLong() > MAX_EXTRACTED_BYTES - totalBytes) {
                                return false
                            }

                            totalBytes += read

                            if (entry.isDirectory && read > 0) {
                                return false
                            }

                            it?.write(buffer, 0, read)
                        }
                    }

                    zip.closeEntry()
                }
            }

            checkActive()

            complete = entries == expectedEntries
            return complete
        } catch (_: ZipException) {
            return false
        } catch (_: EOFException) {
            return false
        } catch (exception: IOException) {
            // Ошибки хранилища не должны маскироваться под повреждение архива.
            throw exception
        } catch (_: IllegalArgumentException) {
            // Некорректные ZIP-имена и пути могут вызывать unchecked-ошибки.
            return false
        } catch (_: SecurityException) {
            return false
        } finally {
            if (ownsOutput && !complete) {
                // Ошибка очистки не должна подменять исходную ошибку или отмену.
                try {
                    if (outputExisted) {
                        output.listFiles()?.forEach {
                            FileTreeDeleter.deleteIfExists(it)
                        }
                    } else {
                        FileTreeDeleter.deleteIfExists(output)
                    }
                } catch (_: IOException) {
                    // Сохраняем исходный результат операции.
                } catch (_: SecurityException) {
                    // Очистка best-effort при потере доступа к хранилищу.
                }
            }
        }
    }
}
