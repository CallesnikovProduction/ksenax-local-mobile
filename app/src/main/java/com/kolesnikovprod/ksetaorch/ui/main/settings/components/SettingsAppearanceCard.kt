package com.kolesnikovprod.ksetaorch.ui.main.settings.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassProfile
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily
import kotlin.math.PI
import kotlin.math.sin

/**
 * Caller-owned navigation with a procedural sphere and two diagonal corner lights.
 * External haze is outside the glass clip; edge/reflection light follows its
 * rounded shape. A periodic draw-only phase never moves the card or its content.
 *
 * @since 0.4
 */
@Composable
internal fun SettingsAppearanceCard(theme: KsenaxThemeVisuals, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = glassTokens(theme)
    val surreal = theme.id == KsenaxThemeId.SurrealFantasy
    val phase = rememberInfiniteTransition(label = "appearance light").animateFloat(0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "corner phase")
    val outer = if (surreal) modifier.fillMaxWidth() else modifier.fillMaxWidth().drawWithCache {
        val radius = 20.dp.toPx()
        val haloWidth = 108.dp.toPx()
        val haloHeight = 38.dp.toPx()
        val halo = Brush.radialGradient(
            0f to tokens.light.copy(alpha = 0.25f), 0.3f to tokens.light.copy(alpha = 0.09f),
            0.65f to tokens.light.copy(alpha = 0.02f), 1f to Color.Transparent,
            center = Offset.Zero, radius = 1f)
        onDrawBehind {
            val intensity = 0.94f + 0.06f * sin(phase.value)
            for (corner in listOf(Offset(radius, radius), Offset(size.width - radius, size.height - radius))) {
                withTransform({
                    translate(corner.x, corner.y)
                    scale(haloWidth, haloHeight, pivot = Offset.Zero)
                }) { drawCircle(halo, 1f, Offset.Zero, alpha = intensity) }
            }
        }
    }
    Box(outer) {
        GlassSurface(theme, Modifier.fillMaxWidth().drawWithCache {
            val radius = 20.dp.toPx()
            val inset = 1.dp.toPx()
            val strokes = if (surreal) emptyList() else List(20) { Stroke((1.5f + it * 1.3f).dp.toPx()) }
            val core = Stroke(1.6.dp.toPx())
            onDrawWithContent {
                drawContent()
                for ((index, corner) in listOf(Offset(radius, radius), Offset(size.width - radius, size.height - radius)).withIndex()) {
                    val intensity = 0.94f + 0.06f * sin(phase.value + index * 0.5f)
                    val light = Brush.radialGradient(
                        0f to tokens.light, 0.25f to tokens.light, 0.55f to tokens.light.copy(alpha = 0.35f), 1f to Color.Transparent,
                        center = corner + Offset(sin(phase.value) * 1.dp.toPx(), 0f), radius = 90.dp.toPx())
                    // Other themes retain their prior material; Surreal bloom is owned by shared GlassLight.
                    for (layer in strokes.indices.reversed()) {
                        drawRoundRect(light, topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(radius),
                            alpha = (0.003f + 0.025f * (1f - layer / 20f) * (1f - layer / 20f)) * intensity,
                            style = strokes[layer])
                    }
                    drawRoundRect(light, topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(radius), alpha = intensity, style = core)
                }
            }
        }, onClick = onClick, profile = if (surreal) GlassProfile.Emphasized else GlassProfile.Standard) {
            Row(Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Spacer(Modifier.size(44.dp).drawWithCache {
                    val r = size.minDimension * 0.48f
                    val center = Offset(size.width / 2, size.height / 2)
                    val outline = Path().apply { addOval(Rect(center - Offset(r, r), center + Offset(r, r))) }
                    val moon = Brush.radialGradient(listOf(tokens.light, tokens.secondary, tokens.edge),
                        center = center + Offset(r * 0.4f, r * 0.4f), radius = r * 2)
                    val shadow = Brush.radialGradient(listOf(tokens.surface, tokens.background, tokens.edge),
                        center = center - Offset(r * 0.5f, r * 0.4f), radius = r * 1.6f)
                    onDrawBehind {
                        clipPath(outline) {
                            drawCircle(moon, r, center)
                            drawCircle(shadow, r * 0.92f, center - Offset(r * 0.4f, r * 0.25f))
                        }
                        drawPath(outline, tokens.light.copy(alpha = 0.4f), style = Stroke(0.65.dp.toPx()))
                    }
                })
                Box(Modifier.width(1.dp).height(38.dp).drawWithCache {
                    onDrawBehind { drawRect(tokens.edge.copy(alpha = 0.4f)) }
                })
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.settings_appearance), color = tokens.text, fontFamily = KsenaxFontFamily.MANROPE,
                        fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.settings_appearance_subtitle), color = tokens.secondary,
                        fontFamily = KsenaxFontFamily.MANROPE, fontSize = 13.sp, lineHeight = 20.sp)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = tokens.text, modifier = Modifier.size(24.dp))
            }
        }
    }
}
