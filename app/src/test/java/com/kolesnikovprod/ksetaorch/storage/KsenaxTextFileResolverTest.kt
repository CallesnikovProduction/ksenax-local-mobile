package com.kolesnikovprod.ksetaorch.storage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KsenaxTextFileResolverTest {

    @Test
    fun `marker cleanup retains conflicting contents including user edits`() {
        assertTrue(KsenaxTextFileResolver.isRedundantWorkspaceZoneMarker("marker", "marker"))
        assertFalse(KsenaxTextFileResolver.isRedundantWorkspaceZoneMarker("marker", "my note"))
        assertFalse(KsenaxTextFileResolver.isRedundantWorkspaceZoneMarker("marker", "marker\nuser edit"))
    }

    @Test
    fun `normal file API rejects marker names and NUL`() {
        val resolver = object : KsenaxTextFileResolver {
            override val destinationDescription = "test"
            override suspend fun readText(fileName: String) = error("unused")
            override suspend fun writeText(fileName: String, text: String, format: KsenaxTextFileFormat) = error("unused")
        }
        with(resolver) {
            assertFalse("there.ksenaxzone.txt".isSafeSingleFileName())
            assertFalse("there.ksenaxzone (1).txt".isSafeSingleFileName())
            assertFalse("note\u0000.md".isSafeSingleFileName())
            assertTrue("note.md".isSafeSingleFileName())
        }
    }

    @Test
    fun `workspace marker matcher accepts canonical and legacy provider names`() {
        assertTrue(
            KsenaxTextFileResolver.isWorkspaceZoneMarkerDisplayName(
                "there.ksenaxzone"
            )
        )
        assertTrue(
            KsenaxTextFileResolver.isWorkspaceZoneMarkerDisplayName(
                "there.ksenaxzone.txt"
            )
        )
        assertTrue(
            KsenaxTextFileResolver.isWorkspaceZoneMarkerDisplayName(
                "there.ksenaxzone (1).txt"
            )
        )
        assertTrue(
            KsenaxTextFileResolver.isWorkspaceZoneMarkerDisplayName(
                "there.ksenaxzone (42)"
            )
        )
    }

    @Test
    fun `workspace marker matcher rejects unrelated user files`() {
        assertFalse(
            KsenaxTextFileResolver.isWorkspaceZoneMarkerDisplayName(
                "there.ksenaxzone notes.txt"
            )
        )
        assertFalse(
            KsenaxTextFileResolver.isWorkspaceZoneMarkerDisplayName(
                "there.ksenaxzone (copy).txt"
            )
        )
        assertFalse(
            KsenaxTextFileResolver.isWorkspaceZoneMarkerDisplayName(
                "my-there.ksenaxzone.txt"
            )
        )
        assertFalse(
            KsenaxTextFileResolver.isWorkspaceZoneMarkerDisplayName(
                "there.ksenaxzone.ksenax-backup"
            )
        )
    }
}
