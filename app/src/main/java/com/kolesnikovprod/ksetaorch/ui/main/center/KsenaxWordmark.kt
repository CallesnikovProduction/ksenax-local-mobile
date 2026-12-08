package com.kolesnikovprod.ksetaorch.ui.main.center

import android.os.Build

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * Hand-built vector wordmark. Fold shading is confined to K and x; the caller
 * retains About navigation. Press and focus illuminate an isolated glyph silhouette.
 * @since 0.4
 */
@Composable
internal fun KsenaxWordmark(light: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val illumination = animateFloatAsState(if (pressed || focused) 1f else 0f,
        tween(if (pressed) 180 else 280), label = "Ksenax press light")
    Box(modifier.heightIn(min = 48.dp).semantics { contentDescription = "Информация об OpenKsenax" }
        .clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        val paths = remember { WordmarkPaths() }
        if (Build.VERSION.SDK_INT >= 31) {
            WordmarkBloom(paths, light, { illumination.value }, 3.dp, 0.65f)
            WordmarkBloom(paths, light, { illumination.value }, 9.dp, 0.28f)
        } else {
            WordmarkOutlineBloom(paths, light, { illumination.value })
        }
        WordmarkArtwork(paths, light, Modifier.fillMaxSize())
    }
}

/** Actual letter outlines are reused by all light passes; counters remain transparent. @since 0.4 */
private class WordmarkPaths {
    private fun polygon(vararg xy: Float): Path = Path().apply {
            moveTo(xy[0], xy[1])
            var i = 2
            while (i < xy.size) { lineTo(xy[i], xy[i + 1]); i += 2 }
            close()
        }
    val k = polygon(0f,0f, 24f,0f, 24f,42f, 70f,0f, 102f,0f, 49f,49f,
            106f,104f, 73f,104f, 24f,58f, 24f,104f, 0f,104f)
    val kUpperFold = polygon(24f,42f, 70f,0f, 102f,0f, 49f,49f, 24f,58f)
    val kLowerFold = polygon(24f,42f, 49f,49f, 106f,104f, 73f,104f, 24f,58f)
    val kCrease = polygon(24f,42f, 49f,49f, 73f,104f, 24f,58f)
    val s = polygon(123f,26f, 184f,26f, 198f,40f, 198f,46f, 140f,46f,
            134f,52f, 140f,58f, 184f,58f, 198f,72f, 198f,90f, 184f,104f,
            110f,104f, 110f,84f, 171f,84f, 177f,78f, 170f,72f, 124f,72f,
            110f,58f, 110f,40f)
    val e = polygon(219f,26f, 270f,26f, 284f,40f, 284f,74f, 225f,74f,
            225f,80f, 231f,86f, 284f,86f, 284f,104f, 219f,104f,
            204f,89f, 204f,42f).apply {
            fillType = PathFillType.EvenOdd
            moveTo(225f,46f); lineTo(264f,46f); lineTo(264f,57f); lineTo(225f,57f); close()
        }
    val n = polygon(294f,26f, 350f,26f, 372f,48f, 372f,104f, 350f,104f,
            350f,55f, 343f,48f, 316f,48f, 316f,104f, 294f,104f)
    val a = polygon(401f,26f, 451f,26f, 470f,45f, 470f,104f, 450f,104f,
            450f,97f, 443f,104f, 402f,104f, 386f,88f, 386f,70f, 400f,56f,
            450f,56f, 450f,51f, 444f,45f, 386f,45f, 386f,41f).apply {
            fillType = PathFillType.EvenOdd
            moveTo(407f,75f); lineTo(450f,75f); lineTo(450f,85f); lineTo(407f,85f); close()
        }
    val xBack = polygon(540f,26f, 565f,26f, 508f,104f, 483f,104f)
    val xFront = polygon(483f,26f, 508f,26f, 565f,104f, 540f,104f)
    val xFold = polygon(514f,68f, 528f,50f, 541f,69f, 527f,87f)

    val silhouette = listOf(k, s, e, n, a, xBack, xFront).reduce { combined, letter ->
        Path.combine(PathOperation.Union, combined, letter)
    }
}

/** Expanded local bounds contain the blur kernel without changing the logo's layout size. @since 0.4 */
private fun Modifier.wordmarkLightBounds(padding: Dp): Modifier = layout { measurable, constraints ->
    val inset = padding.roundToPx()
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val placeable = measurable.measure(Constraints.fixed(width + inset * 2, height + inset * 2))
    layout(width, height) { placeable.place(-inset, -inset) }
}

/** Native blur affects only a glyph-shaped light layer on API 31+, never sharp text. @since 0.4 */
@Composable
private fun WordmarkBloom(paths: WordmarkPaths, light: Color, glow: () -> Float, radius: Dp, strength: Float) {
    val density = LocalDensity.current
    val blur = remember(radius, density) { with(density) { BlurEffect(radius.toPx(), radius.toPx(), TileMode.Decal) } }
    Spacer(Modifier.fillMaxSize().wordmarkLightBounds(18.dp).graphicsLayer {
        alpha = glow() * strength
        renderEffect = blur
        clip = false
    }.drawWithCache {
        val inset = 18.dp.toPx()
        val fit = min((size.width - inset * 2) / 565f, (size.height - inset * 2) / 104f)
        val startX = (size.width - 565f * fit) / 2f
        val startY = (size.height - 104f * fit) / 2f
        onDrawBehind {
            translate(startX, startY) {
                scale(fit, fit, Offset.Zero) { drawPath(paths.silhouette, light) }
            }
        }
    })
}

/** Older APIs use a seam-free union outline with continuous falloff and no oval backdrop. @since 0.4 */
@Composable
private fun WordmarkOutlineBloom(paths: WordmarkPaths, light: Color, glow: () -> Float) {
    Spacer(Modifier.fillMaxSize().wordmarkLightBounds(18.dp).drawWithCache {
        val inset = 18.dp.toPx()
        val fit = min((size.width - inset * 2) / 565f, (size.height - inset * 2) / 104f)
        val startX = (size.width - 565f * fit) / 2f
        val startY = (size.height - 104f * fit) / 2f
        val widths = listOf(12f to 0.015f, 8f to 0.025f, 5f to 0.045f, 3f to 0.08f, 1f to 0.12f)
            .map { (width, opacity) -> Stroke(width.dp.toPx() / fit) to opacity }
        onDrawBehind {
            translate(startX, startY) {
                scale(fit, fit, Offset.Zero) {
                    widths.forEach { (stroke, opacity) ->
                        drawPath(paths.silhouette, light, alpha = glow() * opacity, style = stroke)
                    }
                }
            }
        }
    })
}

/** Cached, opaque fold shading is clipped inside K/x; the other letters stay light. @since 0.4 */
@Composable
private fun WordmarkArtwork(paths: WordmarkPaths, light: Color, modifier: Modifier = Modifier) {
    Spacer(modifier.drawWithCache {
        val kUpper = Brush.linearGradient(listOf(light, lerp(Color.Black, light, 0.65f)),
            start = Offset(75f, 4f), end = Offset(24f, 58f))
        val kLower = Brush.linearGradient(listOf(lerp(Color.Black, light, 0.28f), lerp(Color.Black, light, 0.72f), light),
            start = Offset(24f,42f), end = Offset(100f,104f))
        val kCrease = Brush.linearGradient(listOf(lerp(Color.Black, light, 0.36f), lerp(Color.Black, light, 0.62f)),
            start = Offset(30f, 48f), end = Offset(70f, 104f))
        val xGradient = Brush.linearGradient(listOf(lerp(Color.Black, light, 0.35f), light, lerp(Color.Black, light, 0.58f)),
            start = Offset(483f,104f), end = Offset(565f,26f))
        val xCrease = Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
            start = Offset(514f,68f), end = Offset(541f,69f))
        val fit = min(size.width / 565f, size.height / 104f)
        val startX = (size.width - 565f * fit) / 2f
        val startY = (size.height - 104f * fit) / 2f
        onDrawBehind {
            translate(startX, startY) {
                scale(fit, fit, Offset.Zero) {
                    drawPath(paths.k, light)
                    clipPath(paths.k) {
                        drawPath(paths.kUpperFold, kUpper)
                        drawPath(paths.kLowerFold, kLower)
                        drawPath(paths.kCrease, kCrease)
                    }
                    drawPath(paths.s, light)
                    drawPath(paths.e, light)
                    drawPath(paths.n, light)
                    drawPath(paths.a, light)
                    drawPath(paths.xBack, xGradient)
                    drawPath(paths.xFront, light)
                    clipPath(paths.silhouette) { drawPath(paths.xFold, xCrease) }
                }
            }
        }
    })
}

/** Static union-silhouette fallback artwork without navigation or animation. @since 0.4 */
@Preview(name = "Ksenax Center — Pressed", widthDp = 360, heightDp = 100, backgroundColor = 0xFF101012, showBackground = true)
@Composable
private fun PressedWordmarkPreview() {
    val paths = remember { WordmarkPaths() }
    Box(Modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= 31) {
            WordmarkBloom(paths, Color.White, { 1f }, 3.dp, 0.65f)
            WordmarkBloom(paths, Color.White, { 1f }, 9.dp, 0.28f)
        } else WordmarkOutlineBloom(paths, Color.White, { 1f })
        WordmarkArtwork(paths, Color.White, Modifier.fillMaxSize())
    }
}
