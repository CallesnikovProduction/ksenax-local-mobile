package com.kolesnikovprod.ksetaorch.download.view

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.kolesnikovprod.ksetaorch.download.view.components.DownloadGlassSurface
import com.kolesnikovprod.ksetaorch.download.view.theme.DownloadTypography
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentationStage
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.LocalKsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxInstallOverlayTarget
import java.io.File
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** On-device rendering fixtures, no downloads or model runtime requests. @since 0.4 */
class DownloadOverlayVisualTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun restoreTestActivityOrientation() {
        compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    @Test fun greetingPortrait() = render("greeting-portrait", offer = true)
    @Test fun greetingLandscape() = render("greeting-landscape", offer = true, landscape = true)
    @Test fun progressPortrait() = render("progress-portrait")
    @Test fun progressLandscape() = render("progress-landscape", landscape = true)
    @Test fun progressLandscapeLargeFont() = render("progress-landscape-large-font", landscape = true, fontScale = 1.5f)
    @Test fun greetingLandscapeLargeFont() = render("greeting-landscape-large-font", offer = true, landscape = true, fontScale = 1.5f)
    @Test fun cancellationPortrait() = render("cancel-portrait", cancel = true)
    @Test fun cancellationLandscape() = render("cancel-landscape", cancel = true, landscape = true)
    @Test fun zeroProgress() = render("progress-zero", progress = 0f)
    @Test fun completedProgress() = render("progress-complete", progress = 1f)
    @Test fun largeFontVerification() = render("verification-large-font", progress = 1f, fontScale = 1.5f, verifying = true)
    @Test fun longNameAlternateTheme() = render("long-name-moon-valley", fontScale = 1.3f, theme = KsenaxThemeId.MoonValley,
        name = "FunctionGemma 270M · Mobile Actions · локальная модель")

    private fun render(
        fileName: String,
        offer: Boolean = false,
        cancel: Boolean = false,
        landscape: Boolean = false,
        progress: Float = 0.42f,
        fontScale: Float = 1f,
        verifying: Boolean = false,
        theme: KsenaxThemeId = KsenaxThemeId.CozyCode,
        name: String = "Gemma 4 E2B",
    ) {
        compose.activityRule.scenario.onActivity {
            it.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        compose.waitForIdle()
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale),
                LocalKsenaxThemeVisuals provides theme.visuals) {
                DownloadTypography {
                    Fixture(offer, cancel, progress, verifying, name)
                }
            }
        }
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue("Expected a rendered viewport", bitmap.width > 200 && bitmap.height > 200)
        val first = bitmap.getPixel(0, 0)
        val colorful = (1 until 20).count {
            bitmap.getPixel(bitmap.width * it / 20, bitmap.height / 2) != first
        }
        assertTrue("Canvas and content must not be blank", colorful > 5)
        val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "download-ui-review")
        check(directory.isDirectory || directory.mkdirs())
        File(directory, "$fileName.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        // Commands must be fully visible before any scrolling, including short landscape windows.
        val actions = when {
            offer -> listOf("Позже", "Установить")
            cancel -> listOf("Нет", "Да, отменить")
            else -> listOf("Свернуть", "Отменить")
        }
        actions.forEach { label ->
            val action = compose.onNodeWithText(label).assertIsDisplayed()
            val full = action.getUnclippedBoundsInRoot()
            val visible = action.getBoundsInRoot()
            assertEquals("$label must not be vertically clipped",
                full.bottom.value - full.top.value, visible.bottom.value - visible.top.value, 0.1f)
            assertEquals("$label must not be horizontally clipped",
                full.right.value - full.left.value, visible.right.value - visible.left.value, 0.1f)
        }
        if (landscape && fontScale == 1f && !cancel) {
            val label = if (offer) "Разрешить роуминг" else "Проверка"
            val information = compose.onNodeWithText(label).assertIsDisplayed()
            val full = information.getUnclippedBoundsInRoot()
            val visible = information.getBoundsInRoot()
            assertEquals("Normal landscape must expose information without scrolling",
                full.bottom.value - full.top.value, visible.bottom.value - visible.top.value, 0.1f)
        }
    }

    @Composable
    private fun Fixture(offer: Boolean, cancel: Boolean, progress: Float, verifying: Boolean, name: String) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0E0B20)).padding(16.dp),
            contentAlignment = Alignment.Center) {
            val wide = usesDownloadLandscape(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
            DownloadGlassSurface(Modifier.widthIn(max = if (cancel) 480.dp else if (wide) 760.dp else 420.dp)
                .fillMaxWidth().heightIn(max = maxHeight), ribbon = !offer && !cancel,
                ribbonHeight = if (wide) 24.dp else 48.dp) {
                when {
                    offer -> ModelDownloadGreetingOverlay(KsenaxInstallOverlayTarget.Gemma4E2B, wide,
                        false, false, false, {}, {}, {}, {})
                    cancel -> DownloadCancellationDialog({}, {})
                    else -> ModelDownloadOverlay(KsenaxDownloadPresentation(
                        name, progress, (progress * 100).toInt(),
                        if (verifying) KsenaxDownloadPresentationStage.Verification else KsenaxDownloadPresentationStage.Download,
                        if (verifying) "проверка локального файла" else "скачивание файлов модели",
                        "1,1 ГБ / 2,6 ГБ", "24,3 МБ/с", "ETA 1:02", !verifying, false,
                    ), wide, false, "fixture", {}, {})
                }
            }
        }
    }
}
