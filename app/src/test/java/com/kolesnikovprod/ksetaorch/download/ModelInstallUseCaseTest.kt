package com.kolesnikovprod.ksetaorch.download

import com.kolesnikovprod.ksetaorch.download.contracts.OKxDownloadGateway
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadState
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxDownloadTaskSnapshot
import com.kolesnikovprod.ksetaorch.download.domain.data.OKxInstallTarget
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallCandidateFinalizer
import com.kolesnikovprod.ksetaorch.download.domain.installation.InstallFinalizationOutcome
import com.kolesnikovprod.ksetaorch.download.infrastructure.persistence.DownloadIdPreferencesStore
import com.kolesnikovprod.ksetaorch.download.platform.VoskRuSmallDownloadGateway
import com.kolesnikovprod.ksetaorch.download.usecase.OKxVoskRuSmallInstallUseCase
import com.kolesnikovprod.ksetaorch.download.usecase.SingleFileInstallDelegate
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelInstallUseCaseTest {
    @get:Rule val storage = TemporaryFolder()

    @Test
    fun singleFileCandidateBelongsToCompletedStagingTask() = runTest {
        val gateway = FakeGateway(storage.root)
        val store = store(OKxInstallTarget.GEMMA_4_E2B)
        val useCase = singleFile(store, gateway)
        gateway.staging.writeText("download bytes")

        gateway.state = OKxDownloadState.RUNNING
        assertFalse(useCase.hasInstallCandidate())
        gateway.state = OKxDownloadState.SUCCESSFUL
        assertFalse(gateway.getModelFile().exists())
        assertTrue(useCase.hasInstallCandidate())

        gateway.beforeRead = { throw FileNotFoundException("Task removed after snapshot") }
        assertFalse(useCase.hasInstallCandidate())
    }

    @Test
    fun staleCandidateCannotPublishAfterOwnershipChanges() = runTest {
        val gateway = FakeGateway(storage.root)
        val store = store(OKxInstallTarget.GEMMA_4_E2B)
        val useCase = singleFile(store, gateway)
        gateway.beforeCommit = {
            assertTrue(store.clearIfMatches(DOWNLOAD_ID))
            store.getOrCreate { 43L }
        }

        assertFalse(useCase.prepareInstallCandidate(DOWNLOAD_ID))
        assertFalse(gateway.published)
        assertEquals(43L, useCase.getSavedDownloadId())
    }

    @Test
    fun cancellationBetweenVerificationAndCommitPreservesRuntimeAndVoices() = runTest {
        val gateway = FakeGateway(storage.root)
        val useCase = singleFile(store(OKxInstallTarget.GEMMA_4_E2B), gateway)
        val model = gateway.getModelFile().apply { parentFile!!.mkdirs(); writeText("verified runtime") }
        val voices = gateway.getSavedVoicesDirectory().apply { mkdirs() }
        val wav = File(voices, "sample.wav").apply { writeText("saved voice") }
        val runtimeCache = gateway.getRuntimeCacheDirectory().apply { mkdirs() }
        val cache = File(runtimeCache, "runtime.bin").apply { writeText("cache") }
        val attempt = async(start = CoroutineStart.LAZY) { useCase.prepareInstallCandidate(DOWNLOAD_ID) }
        gateway.beforeCommit = { attempt.cancel() }
        attempt.join()

        assertTrue(attempt.isCancelled)
        assertFalse(gateway.published)
        assertEquals(DOWNLOAD_ID, useCase.getSavedDownloadId())
        assertEquals("verified runtime", model.readText())
        assertEquals("saved voice", wav.readText())
        assertEquals("cache", cache.readText())
    }

    @Test
    fun voskBackupFinalizesActiveTaskWithoutArchiveAndPreservesVoice() = runTest {
        val gateway = FakeGateway(storage.root)
        val store = store(OKxInstallTarget.VOSK_RU_SMALL)
        val useCase = OKxVoskRuSmallInstallUseCase(gateway, store) { error("Unexpected scheduling") }
        val backup = storage.newFolder(".vosk-backup")
        val files = listOf(
            "am/final.mdl", "conf/model.conf", "conf/mfcc.conf", "graph/HCLr.fst", "graph/Gr.fst",
            "ivector/final.dubm", "ivector/final.ie", "ivector/final.mat", "ivector/global_cmvn.stats",
            "ivector/online_cmvn.conf", "ivector/splice.conf", "saved-voices/sample.wav",
        )
        files.forEach { path ->
            File(backup, path).apply { parentFile!!.mkdirs(); writeText(path) }
        }
        gateway.beforeRead = { error("Backup recovery must not depend on the archive") }

        assertEquals(InstallFinalizationOutcome.INSTALLED, InstallCandidateFinalizer(useCase).finalize(DOWNLOAD_ID))
        assertTrue(useCase.hasValidInstallation())
        assertEquals(true, useCase.persistedSnapshot()?.isInstalled)
        assertEquals(InstallFinalizationOutcome.INSTALLED, InstallCandidateFinalizer(useCase).finalize(DOWNLOAD_ID))
        assertEquals("saved-voices/sample.wav", File(gateway.getSavedVoicesDirectory(), "sample.wav").readText())
        assertFalse(backup.exists())
    }

    @Test
    fun invalidVoskBackupRemainsAvailableForRepair() = runTest {
        val gateway = FakeGateway(storage.root)
        val useCase = OKxVoskRuSmallInstallUseCase(gateway, store(OKxInstallTarget.VOSK_RU_SMALL)) {
            error("Unexpected scheduling")
        }
        val backup = storage.newFolder(".vosk-backup")
        val wav = File(backup, "sample.wav").apply { writeText("saved voice") }

        assertFalse(useCase.prepareInstallCandidate(DOWNLOAD_ID))
        assertFalse(gateway.getModelDirectory().exists())
        assertEquals("saved voice", wav.readText())
    }

    private fun store(target: OKxInstallTarget) =
        DownloadIdPreferencesStore(DownloadIdPreferencesStoreTest.FakePreferences(), target).apply {
            getOrCreate { DOWNLOAD_ID }
        }

    private fun singleFile(store: DownloadIdPreferencesStore, gateway: FakeGateway) =
        SingleFileInstallDelegate(OKxInstallTarget.GEMMA_4_E2B, gateway, store) {
            error("Unexpected scheduling")
        }

    private class FakeGateway(root: File) : OKxDownloadGateway {
        private val modelDirectory = File(root, "model")
        val staging = File(root, "staging.partial")
        var state = OKxDownloadState.SUCCESSFUL
        var published = false
        var beforeRead: () -> Unit = {}
        var beforeCommit: () -> Unit = {}
        override var allowOverMeteredNetwork = false
        override var allowOverRoaming = false

        override fun enqueue() = error("Unexpected download")
        override fun querySnapshotBy(downloadId: Long) = OKxDownloadTaskSnapshot(0f, state)
        override fun getModelFilePath() = getModelFile().absolutePath
        override fun getModelDirectoryPath() = modelDirectory.absolutePath
        override fun getModelFile() = File(modelDirectory, "model.bin")
        override fun getModelDirectory() = modelDirectory
        override fun getModelSubdirectory(directoryName: String) = File(modelDirectory, directoryName)
        override fun hasModelCandidate() = getModelFile().isFile
        override fun hasValidModel() = VoskRuSmallDownloadGateway.isValidVoskModelDirectory(modelDirectory)
        override fun cancelBy(downloadId: Long) = error("Unexpected cancellation")
        override fun deleteModelFile() = error("Unexpected model deletion")
        override fun deleteModelSubdirectory(directoryName: String) = error("Unexpected directory deletion")

        override fun getDownloadFile(downloadId: Long): File {
            assertEquals(DOWNLOAD_ID, downloadId)
            beforeRead()
            return staging
        }

        override fun installDownloadedFile(
            downloadId: Long,
            checkActive: () -> Unit,
            commit: (() -> Boolean) -> Boolean,
        ): Boolean {
            checkActive()
            beforeCommit()
            return commit {
                published = true
                true
            }
        }
    }

    private companion object {
        const val DOWNLOAD_ID = 42L
    }
}
