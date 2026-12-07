package com.kolesnikovprod.ksetaorch.ui.main.graphics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.Preview
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.visuals

/**
 * Static procedural space: no pointer handlers, raster assets or animation jobs.
 * Active chats retain only its restrained atmosphere; scene objects never cover messages.
 * @since 0.4
 */
@Composable
internal fun SurrealFantasyScene(
    theme: KsenaxThemeVisuals,
    showScenicOverlay: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = glassTokens(theme)
    Box(modifier.drawWithCache {
        val geometry = surrealSceneGeometry(size.width, size.height)
        val artwork = SurrealSceneArtwork(geometry, tokens.background, tokens.light, tokens.edge)
        onDrawBehind { artwork.draw(this, showScenicOverlay) }
    })
}

/** All paths and light brushes are cached by container size and resolved theme. @since 0.4 */
private class SurrealSceneArtwork(
    private val geometry: SurrealSceneGeometry,
    private val background: Color,
    private val light: Color,
    edge: Color,
) {
    private val paths = SurrealScenePaths(geometry)
    private val silver = lerp(light, edge, 0.22f)
    private val dark = lerp(background, Color.Black, 0.55f)
    private val base = Offset(geometry.centerX, geometry.baseline)
    private val atmosphere = SceneGlow(base, geometry.unit * 0.66f, 0.85f, silver, 0.10f)
    private val portalHaze = SceneGlow(base - Offset(0f, geometry.portalHeight * 0.36f),
        geometry.unit * 0.27f, 1.1f, silver, 0.14f)
    private val baseHaze = SceneGlow(base + Offset(0f, geometry.unit * 0.012f),
        geometry.unit * 0.34f, 0.20f, light, 0.23f)
    private val baseCore = SceneGlow(base, geometry.unit * 0.14f, 0.11f, light, 0.73f)
    private val sphereHalo = SceneGlow(paths.sphereCenter, geometry.sphereRadius * 1.75f,
        1f, silver, 0.08f)
    private val hillFill = Brush.verticalGradient(listOf(silver.copy(alpha = 0.17f),
        background.copy(alpha = 0.04f), Color.Transparent),
        startY = geometry.y(-0.23f), endY = geometry.y(0.30f))
    private val hillEdge = Brush.horizontalGradient(listOf(Color.Transparent,
        silver.copy(alpha = 0.22f), Color.Transparent, silver.copy(alpha = 0.16f), Color.Transparent),
        startX = geometry.x(-0.1f), endX = geometry.x(1.1f))
    private val outerFill = Brush.verticalGradient(listOf(silver.copy(alpha = 0.09f),
        silver.copy(alpha = 0.16f), light.copy(alpha = 0.26f)),
        startY = geometry.baseline - geometry.portalHeight, endY = geometry.baseline)
    private val outerEdge = Brush.verticalGradient(listOf(light.copy(alpha = 0.68f),
        silver.copy(alpha = 0.22f), light.copy(alpha = 0.63f)),
        startY = geometry.baseline - geometry.portalHeight, endY = geometry.baseline)
    private val innerFill = Brush.verticalGradient(listOf(silver.copy(alpha = 0.38f),
        light.copy(alpha = 0.66f), light.copy(alpha = 0.98f)),
        startY = geometry.baseline - geometry.portalHeight * 0.84f, endY = geometry.baseline)
    private val floorFill = Brush.verticalGradient(listOf(light.copy(alpha = 0.12f),
        silver.copy(alpha = 0.045f), Color.Transparent),
        startY = geometry.baseline, endY = geometry.y(0.42f))
    private val orbitBrush = Brush.verticalGradient(listOf(silver.copy(alpha = 0.52f),
        silver.copy(alpha = 0.08f), Color.Transparent),
        startY = geometry.y(-0.46f), endY = geometry.y(-0.05f))
    private val sphereFill = Brush.radialGradient(listOf(silver.copy(alpha = 0.92f),
        silver.copy(alpha = 0.34f), dark),
        center = paths.sphereCenter - Offset(geometry.sphereRadius * 0.6f, 0f),
        radius = geometry.sphereRadius * 1.65f)
    private val sphereShade = Brush.radialGradient(listOf(dark, dark.copy(alpha = 0.99f),
        dark.copy(alpha = 0.88f), Color.Transparent),
        center = paths.sphereCenter + Offset(geometry.sphereRadius * 0.36f, -geometry.sphereRadius * 0.24f),
        radius = geometry.sphereRadius * 1.06f)
    private val diamondArt = paths.diamonds.map { DiamondArtwork(it, light, silver, dark) }

    fun draw(scope: DrawScope, scenic: Boolean) = with(scope) {
        drawRect(background)
        atmosphere.draw(this)
        if (!scenic) return@with
        drawOrbit()
        sphereHalo.draw(this)
        clipPath(paths.sphere) {
            drawCircle(sphereFill, geometry.sphereRadius, paths.sphereCenter)
            drawRect(sphereShade)
        }
        drawCircle(silver.copy(alpha = 0.12f), geometry.sphereRadius, paths.sphereCenter,
            style = Stroke(0.6f * density))
        drawPath(paths.leftHill, hillFill)
        drawPath(paths.rightHill, hillFill)
        drawPath(paths.leftHill, hillEdge, style = Stroke(0.7f * density))
        drawPath(paths.rightHill, hillEdge, style = Stroke(0.7f * density))
        paths.floor.forEachIndexed { index, path -> drawPath(path, floorFill, alpha = 1f - index * 0.20f) }
        portalHaze.draw(this)
        drawPath(paths.portal, outerFill)
        drawPath(paths.portal, outerEdge, style = Stroke(0.9f * density))
        drawPath(paths.innerPortal, innerFill)
        drawPath(paths.innerPortal, light.copy(alpha = 0.7f), style = Stroke(0.8f * density))
        baseHaze.draw(this)
        baseCore.draw(this)
        diamondArt.forEach { it.draw(this) }
    }

    private fun DrawScope.drawOrbit() {
        val diameter = geometry.unit * 0.8f
        drawArc(orbitBrush, startAngle = 180f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(geometry.centerX - diameter / 2f, geometry.y(-0.46f)),
            size = Size(diameter, diameter), style = Stroke(0.8f * density))
    }
}

/** Radial light stretched in drawing space produces a soft ellipse without blur buffers. @since 0.4 */
private class SceneGlow(
    private val center: Offset,
    private val radius: Float,
    private val verticalScale: Float,
    color: Color,
    alpha: Float,
) {
    private val brush = Brush.radialGradient(listOf(color.copy(alpha = alpha),
        color.copy(alpha = alpha * 0.35f), Color.Transparent), center = center, radius = radius)

    fun draw(scope: DrawScope) = with(scope) {
        withTransform({ scale(1f, verticalScale, center) }) { drawCircle(brush, radius, center) }
    }
}

/** Cached facet lighting and the reflection are attached to the same object. @since 0.4 */
private class DiamondArtwork(private val shape: FloatingDiamond, light: Color, silver: Color, dark: Color) {
    private val topFill = Brush.linearGradient(listOf(light.copy(alpha = 0.65f),
        silver.copy(alpha = 0.34f), dark.copy(alpha = 0.86f)),
        start = shape.center - Offset(0f, shape.width * 0.2f), end = shape.center + Offset(0f, shape.width * 0.25f))
    private val edge = Brush.horizontalGradient(listOf(silver.copy(alpha = 0.18f),
        light.copy(alpha = 0.85f), silver.copy(alpha = 0.30f)),
        startX = shape.center.x - shape.width / 2f, endX = shape.center.x + shape.width / 2f)
    private val leftFill = Brush.verticalGradient(listOf(lerp(dark, silver, 0.11f), dark.copy(alpha = 0.2f)),
        startY = shape.center.y, endY = shape.center.y + shape.width * 0.45f)
    private val rightFill = Brush.verticalGradient(listOf(lerp(dark, silver, 0.045f), dark.copy(alpha = 0.05f)),
        startY = shape.center.y, endY = shape.center.y + shape.width * 0.45f)
    private val reflection = SceneGlow(shape.center + Offset(0f, shape.width * 0.57f),
        shape.width * 0.60f, 0.085f, light, 0.22f)
    private val reflectionCore = SceneGlow(shape.center + Offset(0f, shape.width * 0.57f),
        shape.width * 0.30f, 0.045f, light, 0.32f)

    fun draw(scope: DrawScope) = with(scope) {
        reflection.draw(this)
        reflectionCore.draw(this)
        drawPath(shape.left, leftFill)
        drawPath(shape.right, rightFill)
        drawPath(shape.top, topFill)
        drawPath(shape.top, edge, style = Stroke(0.8f * density))
    }
}

/** Static fixtures never start model, microphone or installation work. @since 0.4 */
@Preview(name = "Surreal Fantasy Main - Portrait", widthDp = 393, heightDp = 852)
@Preview(name = "Surreal Fantasy Main - Landscape", widthDp = 852, heightDp = 393)
@Preview(name = "Surreal Fantasy Main - Small Portrait", widthDp = 320, heightDp = 568)
@Composable
private fun SurrealScenePreview() {
    SurrealFantasyScene(KsenaxThemeId.SurrealFantasy.visuals, true, Modifier.fillMaxSize())
}
