package com.kolesnikovprod.ksetaorch.download

import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.FileTreeDeleter
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.VoskDirectoryInstaller
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNoException
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VoskDirectoryInstallerTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun invalidRootRetainsSavedVoicesAndUnknownFilesAfterTaskCleanup() {
        val staging = temporary.newFolder(".vosk-installing-123")
        val candidate = File(staging, "candidate").apply { mkdirs() }
        File(candidate, "model").writeText("new model")
        val installed = temporary.newFolder("vosk")
        val voices = File(installed, "saved-voices").apply { mkdirs() }
        val recording = File(voices, "recording.wav").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val unknown = File(installed, "user-data.bin").apply { writeText("keep root data") }
        val backup = File(temporary.root, ".vosk-backup")

        assertFalse(VoskDirectoryInstaller.publish(candidate, installed, backup))
        assertEquals("new model", File(candidate, "model").readText())
        assertTrue(FileTreeDeleter.deleteIfExists(staging))

        assertTrue(recording.readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        assertEquals("keep root data", unknown.readText())
        assertFalse(backup.exists())
    }

    @Test
    fun invalidBackupBlocksFreshPublicationAndRemainsUntouched() {
        val candidate = candidate()
        val installed = File(temporary.root, "vosk")
        val backup = temporary.newFolder(".vosk-backup")
        val unknown = File(backup, "unknown.bin").apply { writeText("keep backup data") }

        assertFalse(VoskDirectoryInstaller.publish(candidate, installed, backup))

        assertFalse(installed.exists())
        assertEquals("keep backup data", unknown.readText())
        assertEquals("new model", File(candidate, "model").readText())
    }

    @Test
    fun simultaneousRootAndBackupAreBothProtected() {
        val candidate = candidate()
        val installed = temporary.newFolder("vosk")
        File(installed, "root-data").writeText("root")
        val backup = temporary.newFolder(".vosk-backup")
        File(backup, "backup-data").writeText("backup")

        assertFalse(VoskDirectoryInstaller.publish(candidate, installed, backup))

        assertEquals("root", File(installed, "root-data").readText())
        assertEquals("backup", File(backup, "backup-data").readText())
        assertTrue(candidate.isDirectory)
    }

    @Test
    fun evenEmptyExistingRootIsNotReplaced() {
        val candidate = candidate()
        val installed = temporary.newFolder("vosk")

        assertFalse(VoskDirectoryInstaller.publish(candidate, installed, File(temporary.root, ".vosk-backup")))

        assertTrue(installed.isDirectory)
        assertTrue(installed.listFiles()!!.isEmpty())
        assertTrue(candidate.isDirectory)
    }

    @Test
    fun freshPublicationConsumesOnlyCandidate() {
        val candidate = candidate()
        val installed = File(temporary.root, "vosk")
        val backup = File(temporary.root, ".vosk-backup")

        assertTrue(VoskDirectoryInstaller.publish(candidate, installed, backup))

        assertEquals("new model", File(installed, "model").readText())
        assertFalse(candidate.exists())
        assertFalse(backup.exists())
    }

    @Test
    fun danglingBackupLinkIsNotTreatedAsFreeStorage() {
        val candidate = candidate()
        val installed = File(temporary.root, "vosk")
        val backup = File(temporary.root, ".vosk-backup")
        try {
            Files.createSymbolicLink(backup.toPath(), File(temporary.root, "missing").toPath())
        } catch (exception: Exception) {
            assumeNoException("Symbolic links are unavailable on this filesystem", exception)
        }

        assertFalse(VoskDirectoryInstaller.publish(candidate, installed, backup))

        assertTrue(Files.isSymbolicLink(backup.toPath()))
        assertFalse(installed.exists())
        assertTrue(candidate.isDirectory)
    }

    private fun candidate(): File = temporary.newFolder("candidate").apply {
        File(this, "model").writeText("new model")
    }
}
