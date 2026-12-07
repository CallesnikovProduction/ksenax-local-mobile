package com.kolesnikovprod.ksetaorch.ui.main.settings.templates

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.graphics.ModelSelectionBackground
import com.kolesnikovprod.ksetaorch.ui.main.settings.templates.theme.modelSelectionTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/**
 * Pixel-level motion/loop checks with a controlled clock and no runtime or downloads.
 *
 * @since 0.4
 */
class ModelSelectionRibbonTest {
    /**
     * Isolated rendering host.
     *
     * @since 0.4
     */
    @get:Rule val compose = createComposeRule()

    /**
     * Portrait geometry moves and returns smoothly without recomposing its caller.
     *
     * @since 0.4
     */
    @Test fun portraitMotionIsDrawOnlyAndPeriodic() = assertRibbon(360, 640)

    /**
     * Wide-container rendering obeys the same periodic draw-only contract.
     *
     * @since 0.4
     */
    @Test fun landscapeMotionIsDrawOnlyAndPeriodic() = assertRibbon(340, 200)

    /**
     * Samples a quarter-cycle and one full cycle, using actual captured pixels.
     *
     * @since 0.4
     */
    private fun assertRibbon(width: Int, height: Int) {
        var compositions = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SideEffect { compositions++ }
            ModelSelectionBackground(modelSelectionTokens(KsenaxThemeId.SurrealFantasy.visuals), width > height,
                Modifier.requiredSize(width.dp, height.dp).testTag("ribbon"))
        }
        compose.mainClock.advanceTimeByFrame()
        val start = compose.onNodeWithTag("ribbon").captureToImage()
        val baselineCompositions = compositions
        compose.mainClock.advanceTimeBy(3500, ignoreFrameDuration = true)
        val quarter = compose.onNodeWithTag("ribbon").captureToImage()
        compose.mainClock.advanceTimeBy(10500, ignoreFrameDuration = true)
        val loop = compose.onNodeWithTag("ribbon").captureToImage()
        val movement = difference(start, quarter)
        val seam = difference(start, loop)
        assertTrue("Ribbon must move: $movement", movement > 0.05f)
        assertTrue("Loop must return without a jump: $seam", seam < 0.6f)
        assertEquals("Drawing must not recompose the caller", baselineCompositions, compositions)
    }

    /**
     * Mean 8-bit channel delta in the lower decorative region, independent of density.
     *
     * @since 0.4
     */
    private fun difference(first: ImageBitmap, second: ImageBitmap): Float {
        val a = first.toPixelMap()
        val b = second.toPixelMap()
        var total = 0f
        var samples = 0
        for (y in first.height * 2 / 3 until first.height step 3) {
            for (x in 0 until first.width step 3) {
                total += abs(a[x, y].red - b[x, y].red) + abs(a[x, y].green - b[x, y].green) +
                    abs(a[x, y].blue - b[x, y].blue)
                samples += 3
            }
        }
        return total * 255f / samples
    }
}
