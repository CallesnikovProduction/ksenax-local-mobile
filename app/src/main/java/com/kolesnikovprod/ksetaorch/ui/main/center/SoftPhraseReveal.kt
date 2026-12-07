package com.kolesnikovprod.ksetaorch.ui.main.center

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random

/** A complete shuffled round, with no immediate repetition across round boundaries. @since 0.4 */
internal class PhraseDeck(private val phrases: List<String>, private val random: Random = Random.Default) {
    private var remaining = mutableListOf<String>()
    private var previous: String? = null

    /** Repeats a single valid phrase, and returns null for an empty set. @since 0.4 */
    fun next(): String? {
        if (phrases.isEmpty()) return null
        if (remaining.isEmpty()) {
            remaining = phrases.distinct().shuffled(random).toMutableList()
            if (remaining.size > 1 && remaining.first() == previous) {
                val first = remaining.removeAt(0)
                remaining.add(first)
            }
        }
        return remaining.removeAt(0).also { previous = it }
    }
}

/** Bounds the reveal cost for long localized text without slicing Unicode strings. @since 0.4 */
internal fun phraseRevealDuration(phrase: String): Int =
    (phrase.codePointCount(0, phrase.length) * 34L + 160L).coerceIn(240L, 4000L).toInt()

/**
 * One measured Text and one soft mask per line. The mask follows paragraph
 * direction; complete strings preserve shaping, kerning and accessibility.
 * Only draw observes animation progress. The coroutine pauses outside RESUMED.
 * @since 0.4
 */
@Composable
internal fun SoftPhraseReveal(
    phrases: List<String>,
    color: Color,
    isStarted: Boolean,
    modifier: Modifier = Modifier,
) {
    val currentPhrase = remember(phrases) { mutableStateOf(phrases.firstOrNull().orEmpty()) }
    val reveal = remember { Animatable(0f) }
    val layout = remember { mutableStateOf<TextLayoutResult?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val inspecting = LocalInspectionMode.current
    LaunchedEffect(phrases, isStarted, lifecycleOwner, inspecting) {
        if (inspecting) {
            reveal.snapTo(1f)
            return@LaunchedEffect
        }
        if (!isStarted || phrases.isEmpty()) {
            reveal.snapTo(0f)
            return@LaunchedEffect
        }
        val deck = PhraseDeck(phrases)
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                reveal.snapTo(0f)
                val phrase = deck.next() ?: break
                currentPhrase.value = phrase
                reveal.animateTo(1f, tween(phraseRevealDuration(phrase), easing = LinearEasing))
                delay(4600L)
                reveal.animateTo(0f, tween((phraseRevealDuration(phrase) * 0.6f).toInt(), easing = LinearEasing))
                delay(180L)
            }
        }
    }
    Text(
        text = currentPhrase.value,
        color = color,
        fontFamily = KsenaxFontFamily.MANROPE,
        fontSize = 13.sp,
        lineHeight = 21.sp,
        textAlign = TextAlign.Center,
        onTextLayout = { layout.value = it },
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithCache {
                onDrawWithContent {
                    drawContent()
                    val measured = layout.value
                    if (measured == null) {
                        drawRect(Color.Transparent, blendMode = BlendMode.DstIn)
                    } else {
                        val total = measured.layoutInput.text.length.coerceAtLeast(1)
                        for (line in 0 until measured.lineCount) {
                            val start = measured.getLineStart(line)
                            val end = measured.getLineEnd(line)
                            val fraction = ((reveal.value * total - start) / (end - start).coerceAtLeast(1)).coerceIn(0f, 1f)
                            val left = measured.getLineLeft(line)
                            val right = measured.getLineRight(line)
                            val rtl = measured.getParagraphDirection(start) == ResolvedTextDirection.Rtl
                            val softWidth = 30.sp.toPx().coerceAtMost((right - left).coerceAtLeast(1f))
                            val frontier = if (rtl) right + softWidth - fraction * (right - left + 2f * softWidth)
                                else left - softWidth + fraction * (right - left + 2f * softWidth)
                            val colors = if (rtl) listOf(Color.Transparent, Color.White) else listOf(Color.White, Color.Transparent)
                            drawRect(Brush.horizontalGradient(colors, frontier - softWidth, frontier + softWidth),
                                topLeft = Offset(0f, measured.getLineTop(line)),
                                size = Size(size.width, measured.getLineBottom(line) - measured.getLineTop(line)),
                                blendMode = BlendMode.DstIn)
                        }
                    }
                }
            },
    )
}
