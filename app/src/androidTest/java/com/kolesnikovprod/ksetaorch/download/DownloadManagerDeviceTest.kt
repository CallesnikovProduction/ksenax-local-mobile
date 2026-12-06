package com.kolesnikovprod.ksetaorch.download

import android.app.DownloadManager
import android.content.Context
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.FileIntegrityVerifier
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.FileTreeDeleter
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.SafeZipExtractor
import com.kolesnikovprod.ksetaorch.download.infrastructure.filesystem.ArtifactFileInstaller
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadState
import com.kolesnikovprod.ksetaorch.download.platform.AndroidModelDownloadBackend
import com.kolesnikovprod.ksetaorch.download.platform.InsufficientModelStorageException
import com.kolesnikovprod.ksetaorch.download.platform.VoskRuSmallDownloadGateway
import com.kolesnikovprod.ksetaorch.download.platform.SingleFileModelDownloadGateway
import com.kolesnikovprod.ksetaorch.download.domain.data.ModelArtifactSpec
import com.kolesnikovprod.ksetaorch.download.domain.data.NO_DOWNLOAD_ID
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.infrastructure.persistence.DownloadIdPreferencesStore
import com.kolesnikovprod.ksetaorch.download.platform.BackgroundModelInstallScheduler
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/** Isolated DownloadManager fixture; never touches installed model targets. @since 0.4 */
@RunWith(AndroidJUnit4::class)
class DownloadManagerDeviceTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val fixture get() = File(context.cacheDir, "spec002-download-fixture.txt")

    @Test fun atomicPromotionOnAndroidExternalStorage() {
        val backend = AndroidModelDownloadBackend(context)
        val directory = "spec002-test-${UUID.randomUUID()}"
        val root = backend.getModelDirectory(directory)
        check(root.mkdirs())
        try {
            val staging = File(root, "candidate.partial").apply { writeText("verified-new") }
            val installed = File(root, "model.litertlm").apply { writeText("old") }
            assertTrue(ArtifactFileInstaller.promote(staging, installed))
            assertEquals("verified-new", installed.readText())
        } finally {
            FileTreeDeleter.deleteIfExists(root)
        }
    }

    @Test fun rejectsOverflowBeforeCreatingDestination() {
        val backend = AndroidModelDownloadBackend(context)
        val directory = "spec002-test-${UUID.randomUUID()}"
        val artifact = fixtureArtifact(directory)

        org.junit.Assert.assertThrows(InsufficientModelStorageException::class.java) {
            backend.enqueueNew(
                artifact.url,
                artifact.localFileName,
                directory,
                allowOverMeteredNetwork = true,
                allowOverRoaming = false,
                expectedSizeBytes = Long.MAX_VALUE,
                extraRequiredBytes = 1,
            )
        }
        assertFalse(backend.getModelDirectory(directory).exists())
    }

    @Test fun workManagerRestoresVoskBackupWithoutUi() = runBlocking {
        org.junit.Assume.assumeTrue(
            InstrumentationRegistry.getArguments().getString("isolatedDownloadProfile") == "true",
        )
        val target = OKxInstallTarget.VOSK_RU_SMALL
        val backend = AndroidModelDownloadBackend(context)
        val installed = backend.getModelDirectory(target.storageDirectoryName)
        val backup = File(installed.parentFile, ".vosk-backup")
        val preferences = context.getSharedPreferences("ksenax_download_preferences", Context.MODE_PRIVATE)
        val keyPrefix = "${target.id}_"
        val store = DownloadIdPreferencesStore(context, target)
        org.junit.Assume.assumeTrue(
            preferences.all.keys.none { it.startsWith(keyPrefix) } &&
                java.nio.file.Files.notExists(installed.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS) &&
                java.nio.file.Files.notExists(backup.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS),
        )
        val id = Long.MAX_VALUE - 42
        val workName = "model-install-finalization:${target.id}:$id"
        val workManager = WorkManager.getInstance(context)

        check(backup.mkdirs())
        try {
            listOf(
                "am/final.mdl", "conf/model.conf", "conf/mfcc.conf", "graph/HCLr.fst", "graph/Gr.fst",
                "ivector/final.dubm", "ivector/final.ie", "ivector/final.mat", "ivector/global_cmvn.stats",
                "ivector/online_cmvn.conf", "ivector/splice.conf", "saved-voices/sample.wav",
            ).forEach { path ->
                File(backup, path).apply { parentFile!!.mkdirs(); writeText(path) }
            }
            assertEquals(id, store.getOrCreate { id })
            val scheduler = BackgroundModelInstallScheduler(context)
            scheduler.awaitFinalizationFor(target, id)
            scheduler.awaitFinalizationFor(target, id)
            withTimeout(30_000L) {
                while (workManager.getWorkInfosForUniqueWork(workName)
                        .get(5L, java.util.concurrent.TimeUnit.SECONDS)
                        .none { it.state == WorkInfo.State.SUCCEEDED }
                ) delay(100L)
            }

            val restored = DownloadIdPreferencesStore(context, target)
            assertEquals(NO_DOWNLOAD_ID, restored.get())
            assertEquals(true, restored.terminalSnapshot()?.isInstalled)
            assertEquals("saved-voices/sample.wav", File(installed, "saved-voices/sample.wav").readText())
        } finally {
            workManager.cancelUniqueWork(workName).await()
            val editor = preferences.edit()
            preferences.all.keys.filter { it.startsWith(keyPrefix) }.forEach { editor.remove(it) }
            check(editor.commit())
            assertTrue(FileTreeDeleter.deleteIfExists(backup))
            assertTrue(FileTreeDeleter.deleteIfExists(installed))
        }
    }

    @Suppress("DEPRECATION")
    @Test fun cancelPreservesCompletedLegacyArtifact() {
        val backend = AndroidModelDownloadBackend(context)
        val directory = "spec002-test-${UUID.randomUUID()}"
        val file = backend.getModelFile(directory, "legacy.litertlm")
        check(file.parentFile!!.mkdirs())
        file.writeText("verified-legacy-fixture")
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val artifact = fixtureArtifact(directory).copy(
            localFileName = file.name,
            expectedSizeBytes = file.length(),
        )
        var id = -1L
        try {
            id = manager.addCompletedDownload("SPEC-002 legacy fixture", "test", false,
                "application/octet-stream", file.absolutePath, file.length(), true,
                android.net.Uri.parse(artifact.url), null)
            backend.cancelBy(id, artifact)
            assertTrue("A completed legacy row must not delete its runtime destination", file.isFile)
        } finally {
            if (id > 0L) manager.remove(id)
            FileTreeDeleter.deleteIfExists(backend.getModelDirectory(directory))
        }
    }

    @Test fun cleanupFinishedTestFixtures() {
        check(!fixture.exists()) { "A download fixture is still active" }
        val models = File(context.getExternalFilesDir(null), "models").canonicalFile
        val pattern = Regex("(?:\\.downloads-)?spec002-test-[a-f0-9-]{36}")
        models.listFiles()?.filter { pattern.matches(it.name) }?.forEach {
            check(it.parentFile?.canonicalFile == models)
            assertTrue(FileTreeDeleter.deleteIfExists(it))
        }
    }

    @Test fun submitControlledTransfer() {
        check(!fixture.exists()) { "Previous fixture must be verified/cleaned first" }
        val directory = "spec002-test-${UUID.randomUUID()}"
        val backend = AndroidModelDownloadBackend(context)
        val artifact = fixtureArtifact(directory)
        val id = backend.enqueueNew(
            artifact.url,
            artifact.stagingFileName(),
            directory,
            allowOverMeteredNetwork = true,
            allowOverRoaming = false,
            expectedSizeBytes = VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES,
            displayName = "SPEC-002 Vosk transfer test",
            staging = true,
        )
        fixture.writeText("$id\n$directory")
        assertNotNull(backend.querySnapshotBy(id))
        assertFalse(backend.getModelFile(directory, "model.litertlm").exists())
        report("SUBMITTED id=$id directory=$directory")
    }

    @Test fun verifyAndCleanControlledTransfer() {
        val lines = fixture.readLines()
        val id = lines[0].toLong()
        val directory = lines[1]
        require(directory.startsWith("spec002-test-"))
        val backend = AndroidModelDownloadBackend(context)
        var status = backend.querySnapshotBy(id)
        val deadline = System.nanoTime() + 180_000_000_000L
        while (status?.state !in setOf(OKxDownloadState.SUCCESSFUL, OKxDownloadState.FAILED) &&
            System.nanoTime() < deadline) {
            Thread.sleep(500L)
            status = backend.querySnapshotBy(id)
        }
        try {
            assertEquals("DownloadManager reason=${status?.reasonCode}", OKxDownloadState.SUCCESSFUL, status?.state)
            val artifact = fixtureArtifact(directory)
            val candidate = backend.downloadFile(id, artifact)
            assertTrue(FileIntegrityVerifier.matches(candidate,
                VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES,
                VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SHA256))
            val gateway = object : SingleFileModelDownloadGateway(context, artifact) {}
            assertFalse(gateway.getModelDirectory().exists())
            assertTrue("First installation must create its runtime parent and promote atomically",
                gateway.installDownloadedFile(id, {}, { it() }))
            val installed = gateway.getModelFile()
            val extracted = backend.getModelSubdirectory(directory, "extraction")
            assertTrue(SafeZipExtractor.extract(installed, extracted))
            assertTrue(VoskRuSmallDownloadGateway.isValidVoskModelDirectory(
                File(extracted, VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_ROOT_DIRECTORY_NAME)))
            report("VERIFIED bytes=${installed.length()} sha256=${VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SHA256}")
        } finally {
            (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(id)
            FileTreeDeleter.deleteIfExists(backend.getModelDirectory(".downloads-$directory"))
            FileTreeDeleter.deleteIfExists(backend.getModelDirectory(directory))
            fixture.delete()
        }
    }

    private fun fixtureArtifact(directory: String) = ModelArtifactSpec(
        url = VoskRuSmallDownloadGateway.VOSK_RU_SMALL_URL,
        localFileName = "verified-vosk.zip",
        storageDirectoryName = directory,
        expectedSizeBytes = VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SIZE_BYTES,
        expectedSha256 = VoskRuSmallDownloadGateway.VOSK_RU_SMALL_ARCHIVE_SHA256,
    )

    private fun report(message: String) {
        instrumentation.sendStatus(0, Bundle().apply { putString("stream", "SPEC002 $message\n") })
    }
}
