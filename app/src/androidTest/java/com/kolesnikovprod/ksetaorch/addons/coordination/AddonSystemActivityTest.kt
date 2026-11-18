package com.kolesnikovprod.ksetaorch.addons.coordination

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddonSystemActivityTest {
    @Test
    fun stagedFileAndUninstallRequestResolveToSystemPackageActivities() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val packageManager = context.packageManager
        val directory = context.filesDir.resolve("addons/temp").apply { mkdirs() }
        val apkFile = File.createTempFile("system-activity-test-", ".apk", directory)
        try {
            // Only resolve the intents. Android must not install or uninstall during this test.
            apkFile.writeText("FileProvider test")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.addon.files",
                apkFile,
            )
            val install = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .targetSystemPackageActivity(packageManager)
            @Suppress("DEPRECATION")
            val uninstall = Intent(
                Intent.ACTION_UNINSTALL_PACKAGE,
                "package:${context.packageName}".toUri(),
            ).targetSystemPackageActivity(packageManager)

            for (intent in listOf(install, uninstall)) {
                val component = requireNotNull(intent.component)
                @Suppress("DEPRECATION")
                val activity = packageManager.getActivityInfo(component, 0)
                assertTrue(activity.exported)
                assertTrue(activity.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0)
            }
            val sharedBytes = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
            assertEquals("FileProvider test", sharedBytes)
        } finally {
            apkFile.delete()
        }
    }
}
