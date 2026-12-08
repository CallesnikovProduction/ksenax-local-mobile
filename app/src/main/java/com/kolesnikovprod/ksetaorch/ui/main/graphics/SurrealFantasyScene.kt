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
import androidx.compose.ui.graphics.StrokeCap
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

/** Cached, static scene; active chats keep atmosphere without ornamental geometry. @since 0.4 */
@Composable
internal fun SurrealFantasyScene(
    theme: KsenaxThemeVisuals,
    showScenicOverlay: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = glassTokens(theme)
    Box(modifier.drawWithCache {
        val artwork = SurrealSceneArtwork(surrealSceneGeometry(size.width, size.height),
            tokens.background, tokens.light, tokens.edge)
        onDrawBehind { artwork.draw(this, showScenicOverlay) }
    })
}

/** Light anchors follow the portal and facets; no frame loop or backdrop buffer is used. @since 0.4 */
private class SurrealSceneArtwork(
    private val geometry: SurrealSceneGeometry,
    private val background: Color,
    private val light: Color,
    edge: Color,
) {
    private val paths = SurrealScenePaths(geometry)
    private val silver = lerp(light, edge, 0.18f)
    private val dark = lerp(background, Color.Black, 0.22f)
    private val base = Offset(geometry.centerX, geometry.baseline)
    private val atmosphere = SceneGlow(base, geometry.unit * 0.82f, geometry.unit * 0.75f, silver, 0.17f)
    private val portalHaze = SceneGlow(base - Offset(0f, geometry.portalHeight * 0.28f),
        geometry.unit * 0.34f, geometry.unit * 0.40f, silver, 0.18f)
    private val baseAmbient = SceneGlow(base, geometry.unit * 0.47f, geometry.unit * 0.25f, light, 0.23f)
    private val groundScattering = SceneGlow(base + Offset(0f, geometry.unit * 0.18f),
        geometry.unit * 0.31f, geometry.unit * 0.40f, light, 0.16f)
    private val baseBloom = SceneGlow(base, geometry.unit * 0.26f, geometry.unit * 0.08f, light, 0.52f)
    private val baseCore = SceneGlow(base, geometry.portalWidth * 0.62f,
        geometry.unit * 0.018f, light, 0.97f)
    private val innerBounce = SceneGlow(base - Offset(0f, geometry.portalHeight * 0.04f),
        geometry.portalWidth * 0.75f, geometry.portalHeight * 0.83f, light, 0.50f)
    private val sphereHalo = SceneGlow(paths.sphereCenter - Offset(geometry.sphereRadius * 0.35f, 0f),
        geometry.sphereRadius * 1.8f, geometry.sphereRadius * 1.8f, silver, 0.15f)
    private val hillFill = Brush.verticalGradient(0f to silver.copy(alpha = 0.20f),
        0.42f to silver.copy(alpha = 0.075f), 0.76f to Color.Transparent, 1f to Color.Transparent,
        startY = geometry.y(-0.22f), endY = geometry.y(0.31f))
    private val hillEdge = Brush.horizontalGradient(listOf(silver.copy(alpha = 0.25f),
        silver.copy(alpha = 0.48f), light.copy(alpha = 0.65f), silver.copy(alpha = 0.42f),
        silver.copy(alpha = 0.22f)), startX = geometry.x(-0.1f), endX = geometry.x(1.1f))
    private val hillIllumination = Brush.radialGradient(
        listOf(light.copy(alpha = 0.30f), silver.copy(alpha = 0.07f), Color.Transparent),
        center = base, radius = geometry.unit * 0.43f)
    private val outerFill = Brush.verticalGradient(listOf(lerp(dark, silver, 0.025f),
        lerp(dark, silver, 0.07f), lerp(dark, silver, 0.16f)),
        startY = geometry.baseline - geometry.portalHeight, endY = geometry.baseline)
    private val outerEdge = Brush.verticalGradient(listOf(light.copy(alpha = 0.88f),
        silver.copy(alpha = 0.30f), light.copy(alpha = 0.66f)),
        startY = geometry.baseline - geometry.portalHeight, endY = geometry.baseline)
    private val innerFill = Brush.verticalGradient(0f to lerp(silver, dark, 0.38f),
        0.5f to lerp(silver, light, 0.5f), 1f to light,
        startY = geometry.baseline - geometry.portalHeight * 0.84f, endY = geometry.baseline)
    private val orbitBrush = Brush.verticalGradient(0f to silver.copy(alpha = 0.56f),
        0.4f to silver.copy(alpha = 0.17f), 0.75f to Color.Transparent, 1f to Color.Transparent,
        startY = geometry.y(-0.46f), endY = geometry.y(-0.05f))
    private val sphereFill = Brush.radialGradient(0f to light.copy(alpha = 0.98f),
        0.3f to silver.copy(alpha = 0.84f), 0.7f to lerp(dark, silver, 0.22f),
        1f to lerp(dark, silver, 0.10f),
        center = paths.sphereCenter - Offset(geometry.sphereRadius * 0.72f, -geometry.sphereRadius * 0.16f),
        radius = geometry.sphereRadius * 1.85f)
    private val sphereShade = Brush.radialGradient(0f to dark.copy(alpha = 0.90f),
        0.42f to dark.copy(alpha = 0.86f), 0.72f to dark.copy(alpha = 0.58f), 1f to Color.Transparent,
        center = paths.sphereCenter + Offset(geometry.sphereRadius * 0.42f, -geometry.sphereRadius * 0.18f),
        radius = geometry.sphereRadius * 1.35f)
    private val sphereRim = Brush.linearGradient(listOf(light.copy(alpha = 0.52f),
        silver.copy(alpha = 0.05f), silver.copy(alpha = 0.20f)),
        start = paths.sphereCenter - Offset(geometry.sphereRadius, 0f),
        end = paths.sphereCenter + Offset(geometry.sphereRadius, geometry.sphereRadius))
    private val diamondArt = paths.diamonds.map { DiamondArtwork(it, base, light, silver, dark) }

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
        drawCircle(sphereRim, geometry.sphereRadius, paths.sphereCenter, style = Stroke(0.55f * density))
        drawPath(paths.leftHill, hillFill)
        drawPath(paths.rightHill, hillFill)
        clipPath(paths.leftHill) { drawRect(hillIllumination) }
        clipPath(paths.rightHill) { drawRect(hillIllumination) }
        // Only the open skyline receives light; closing edges must never appear as foreground lines.
        for (crest in listOf(paths.leftHillCrest, paths.rightHillCrest)) {
            drawPath(crest, hillEdge, alpha = 0.05f, style = Stroke(5f * density, cap = StrokeCap.Round))
            drawPath(crest, hillEdge, style = Stroke(0.65f * density, cap = StrokeCap.Round))
        }
        groundScattering.draw(this)
        portalHaze.draw(this)
        baseAmbient.draw(this)
        drawPath(paths.portal, outerFill)
        for ((width, alpha) in listOf(13f to 0.035f, 6f to 0.07f, 2.5f to 0.15f)) {
            drawPath(paths.portalRim, outerEdge, alpha = alpha, style = Stroke(width * density))
        }
        drawPath(paths.portalRim, outerEdge, style = Stroke(0.9f * density))
        drawPath(paths.innerPortal, innerFill)
        clipPath(paths.innerPortal) { innerBounce.draw(this) }
        drawPath(paths.innerPortalRim, light.copy(alpha = 0.75f), style = Stroke(0.8f * density))
        baseBloom.draw(this)
        baseCore.draw(this)
        diamondArt.forEach { it.draw(this) }
    }

    private fun DrawScope.drawOrbit() {
        val diameter = geometry.unit * 0.8f
        val origin = Offset(geometry.centerX - diameter / 2f, geometry.y(-0.46f))
        drawArc(orbitBrush, 180f, 180f, false, origin, Size(diameter, diameter),
            alpha = 0.08f, style = Stroke(3f * density))
        drawArc(orbitBrush, 180f, 180f, false, origin, Size(diameter, diameter), style = Stroke(0.7f * density))
    }
}

/**
 * A normalized light field is translated before scaling. Its shader and geometry
 * use the same local origin, so the fully transparent support cannot become a hard ellipse.
 * @since 0.4
 */
private class SceneGlow(
    private val center: Offset,
    private val radiusX: Float,
    private val radiusY: Float,
    color: Color,
    alpha: Float,
) {
    private val brush = Brush.radialGradient(
        *SceneLightStops.map { distance -> distance to color.copy(alpha = alpha * sceneLightFalloff(distance)) }.toTypedArray(),
        center = Offset.Zero, radius = 1f)

    fun draw(scope: DrawScope) = with(scope) {
        withTransform({ translate(center.x, center.y); scale(radiusX, radiusY, Offset.Zero) }) {
            drawCircle(brush, 1f, Offset.Zero)
        }
    }
}

/** Facet highlights and all reflection layers share the island's computed anchor. @since 0.4 */
private class DiamondArtwork(
    private val shape: FloatingDiamond,
    portalBase: Offset,
    light: Color,
    silver: Color,
    dark: Color,
) {
    private val topFill = Brush.linearGradient(listOf(light.copy(alpha = 0.92f),
        silver.copy(alpha = 0.67f), lerp(dark, silver, 0.3f)),
        start = shape.center - Offset(0f, shape.halfDepth), end = shape.center + Offset(0f, shape.halfDepth))
    private val portalReflection = Brush.radialGradient(listOf(light.copy(alpha = 0.50f),
        light.copy(alpha = 0.11f), Color.Transparent),
        center = Offset(shape.center.x + (portalBase.x - shape.center.x) * 0.14f, shape.center.y - shape.halfDepth * 0.45f),
        radius = shape.width * 0.36f)
    private val edge = Brush.linearGradient(listOf(light.copy(alpha = 0.94f), silver.copy(alpha = 0.25f),
        light.copy(alpha = 0.73f)), start = shape.center - Offset(shape.width * 0.35f, shape.halfDepth),
        end = shape.center + Offset(shape.width * 0.35f, shape.halfDepth))
    private val leftFill = Brush.verticalGradient(listOf(lerp(dark, silver, 0.22f), lerp(dark, silver, 0.035f)),
        startY = shape.center.y, endY = shape.center.y + shape.lowerDepth)
    private val rightFill = Brush.verticalGradient(listOf(lerp(dark, silver, 0.12f), dark),
        startY = shape.center.y, endY = shape.center.y + shape.lowerDepth)
    private val reflectionAmbient = SceneGlow(shape.reflectionCenter,
        shape.width * 0.72f, shape.width * 0.16f, light, 0.22f)
    private val reflectionBloom = SceneGlow(shape.reflectionCenter,
        shape.width * 0.48f, shape.width * 0.065f, light, 0.58f)
    private val reflectionCore = SceneGlow(shape.reflectionCenter,
        shape.width * 0.36f, shape.width * 0.028f, light, 0.94f)

    fun draw(scope: DrawScope) = with(scope) {
        reflectionAmbient.draw(this)
        reflectionBloom.draw(this)
        reflectionCore.draw(this)
        drawPath(shape.left, leftFill)
        drawPath(shape.right, rightFill)
        drawPath(shape.top, topFill)
        clipPath(shape.top) { drawRect(portalReflection) }
        drawPath(shape.top, edge, alpha = 0.07f, style = Stroke(3f * density))
        drawPath(shape.top, edge, style = Stroke(0.75f * density))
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
