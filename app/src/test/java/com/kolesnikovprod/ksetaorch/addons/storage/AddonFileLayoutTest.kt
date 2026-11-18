package com.kolesnikovprod.ksetaorch.addons.storage

import dev.openksenax.addons.contract.AddonId
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonFileLayoutTest {

    private val layout = AddonFileLayout(
        File("build/test-addon-storage"),
    )

    @Test
    fun usesFullPackageNameUnderSeparateInstalledRoot() {
        assertEquals(
            "com.callesnikovprod.noradar",
            layout.packageDirectory(
                "com.callesnikovprod.noradar",
            ).name,
        )
        assertNotEquals(
            layout.packageDirectory("com.example.noradar"),
            layout.packageDirectory("com.callesnikovprod.noradar"),
        )
        assertNotEquals(layout.temporaryDirectory, layout.packageDirectory("com.example.temp"))
    }

    @Test
    fun keepsDownloadsInsideTemporaryDirectory() {
        val apk = layout.temporaryApk(
            AddonId("dev.openksenax.addon.no-radar"),
            versionCode = 2L,
            sha256 = "A".repeat(64),
        )
        val banner = layout.temporaryBanner(
            AddonId("dev.openksenax.addon.no-radar"),
            sha256 = "A".repeat(64),
        )

        assertEquals("temp", apk.parentFile?.name)
        assertEquals("temp", banner.parentFile?.name)
        assertTrue(apk.name.endsWith("-2-${"A".repeat(64)}.apk"))
        assertTrue(banner.name.endsWith(".banner"))
        assertNotEquals(
            apk,
            layout.temporaryApk(
                AddonId("dev.openksenax.addon.no-radar"),
                versionCode = 2L,
                sha256 = "B".repeat(64),
            ),
        )
    }
}
