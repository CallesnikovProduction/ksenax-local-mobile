package com.kolesnikovprod.ksetaorch.storage

import com.kolesnikovprod.ksetaorch.storage.resolve.text.TextStoragePaths
import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeNoException
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TextStoragePathsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun rejectsTraversalSeparatorsAndNulWithoutCreatingAnything() {
        val parent = temporary.newFolder("files")
        val invalidNames = listOf(
            "", " ", ".", "..", "note.", "../cache", "a/b", "a\\b",
            "/absolute", "\\absolute", "bad\u0000name", "bad\u0000name.txt",
        )
        for (name in invalidNames) {
            try {
                TextStoragePaths.resolveChild(parent, name)
                fail("Accepted invalid name: $name")
            } catch (_: IllegalArgumentException) {
                // Ожидаемый отказ до обращения к дочернему пути.
            }
        }
        assertTrue(parent.listFiles()!!.isEmpty())
    }

    @Test
    fun constructorNameValidationUsesTheSameSingleSegmentPolicy() {
        TextStoragePaths.requireSingleName("tool-artifacts")
        for (name in listOf("..", "../cache", "nested/directory", "bad\u0000name")) {
            try {
                TextStoragePaths.requireSingleName(name)
                fail("Accepted invalid directory name: $name")
            } catch (_: IllegalArgumentException) {
                // Эта же проверка вызывается в init private backend-а без IO.
            }
        }
    }

    @Test
    fun resolvesMissingChildCanonicallyWithoutCreatingIt() {
        val parent = temporary.newFolder("files")
        val child = TextStoragePaths.resolveChild(parent, "note.md")
        assertEquals(parent.canonicalFile, child.parentFile)
        assertEquals(File(parent, "note.md").canonicalFile, child)
        assertFalse(child.exists())
    }

    @Test
    fun resolvesTwoMissingSegmentsBelowTrustedRoot() {
        val root = temporary.newFolder("files")
        val directory = TextStoragePaths.resolveChild(root, "tool-artifacts")
        val target = TextStoragePaths.resolveChild(directory, "note.txt")
        assertEquals(directory, target.parentFile)
        assertFalse(directory.exists())
    }

    @Test
    fun preservesExistingRegularFile() {
        val file = temporary.newFile("note.md").apply { writeText("unchanged") }
        assertEquals(file.canonicalFile, TextStoragePaths.resolveChild(file.parentFile!!, file.name))
        assertEquals("unchanged", file.readText())
    }

    @Test(expected = IOException::class)
    fun rejectsFileAsParent() {
        TextStoragePaths.resolveChild(temporary.newFile("not-a-directory"), "note.md")
    }

    @Test
    fun rejectsDirectorySymlinkOutsideRoot() {
        val root = temporary.newFolder("files")
        val outside = temporary.newFolder("outside")
        createSymbolicLink(File(root, "tool-artifacts"), outside)
        expectSymlinkFailure(root, "tool-artifacts")
        assertTrue(outside.listFiles()!!.isEmpty())
    }

    @Test
    fun rejectsDirectorySymlinkInsideRoot() {
        val root = temporary.newFolder("files")
        val actual = File(root, "actual").apply { mkdir() }
        createSymbolicLink(File(root, "tool-artifacts"), actual)
        expectSymlinkFailure(root, "tool-artifacts")
    }

    @Test
    fun rejectsTargetAndMarkerSymlinks() {
        val root = temporary.newFolder("files")
        val outside = temporary.newFile("outside.txt").apply { writeText("preserve") }
        for (name in listOf("note.txt", "there.ksenaxzone")) {
            createSymbolicLink(File(root, name), outside)
            expectSymlinkFailure(root, name)
        }
        assertEquals("preserve", outside.readText())
    }

    @Test
    fun rejectsDanglingSymlink() {
        val root = temporary.newFolder("files")
        createSymbolicLink(File(root, "note.md"), File(temporary.root, "missing.md"))
        expectSymlinkFailure(root, "note.md")
    }

    @Test
    fun reResolvingFromTrustedRootRejectsReplacedDirectory() {
        val root = temporary.newFolder("files")
        val directory = File(root, "tool-artifacts").apply { mkdir() }
        TextStoragePaths.resolveChild(root, directory.name)
        assertTrue(directory.delete())
        createSymbolicLink(directory, temporary.newFolder("outside"))
        expectSymlinkFailure(root, directory.name)
    }

    @Test
    fun allowsTrustedRootAndAncestorAliases() {
        val actual = temporary.newFolder("actual")
        val files = File(actual, "files").apply { mkdir() }
        val alias = File(temporary.root, "sdcard-alias")
        createSymbolicLink(alias, actual)
        assertEquals(
            File(files, "tool-artifacts").canonicalFile,
            TextStoragePaths.resolveChild(File(alias, "files"), "tool-artifacts"),
        )
        assertEquals(
            File(actual, "note.md").canonicalFile,
            TextStoragePaths.resolveChild(alias, "note.md"),
        )
    }

    private fun expectSymlinkFailure(parent: File, name: String) {
        try {
            TextStoragePaths.resolveChild(parent, name)
            fail("Accepted symbolic link: $name")
        } catch (_: IOException) {
            // Ссылка запрещена независимо от её назначения и существования target-а.
        }
    }

    private fun createSymbolicLink(link: File, target: File) {
        try {
            Files.createSymbolicLink(link.toPath(), target.toPath())
        } catch (exception: Exception) {
            assumeNoException("Symbolic links require filesystem/OS support", exception)
        }
    }
}
