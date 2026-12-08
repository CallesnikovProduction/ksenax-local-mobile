package com.kolesnikovprod.ksetaorch.ui.main.mode

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import com.kolesnikovprod.ksetaorch.ui.shared.glass.GlassSurface
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import kotlin.math.abs
import kotlin.math.roundToInt

/** One transient thumb previews while dragging, then emits at most one committed selection. @since 0.4 */
@Composable
internal fun VerticalModeTrack(
    theme: KsenaxThemeVisuals,
    selected: ChatMode,
    onModeSelected: (ChatMode) -> Unit,
    onPreview: (ChatMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modes = ChatMode.entries
    val selectedIndex = modes.indexOf(selected)
    val latestSelected = rememberUpdatedState(selected)
    val latestCommit = rememberUpdatedState(onModeSelected)
    val latestPreview = rememberUpdatedState(onPreview)
    val density = LocalDensity.current
    GlassSurface(theme, modifier, control = true) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp).selectableGroup()) {
            val segment = maxHeight / modes.size
            val segmentPx = with(density) { segment.toPx() }
            var dragging by remember { mutableStateOf(false) }
            var rawOffset by remember { mutableFloatStateOf(selectedIndex * segmentPx) }
            var acceptedGesture by remember { mutableStateOf(false) }
            val thumbOffset = animateFloatAsState(
                if (dragging) rawOffset else selectedIndex * segmentPx,
                if (dragging) snap() else tween(240), label = "mode thumb position",
            )
            val previewIndex by remember(segmentPx, modes) {
                derivedStateOf { if (dragging) nearestModeIndex(rawOffset, segmentPx, modes.size) else modes.indexOf(latestSelected.value) }
            }
            LaunchedEffect(previewIndex) { latestPreview.value(modes[previewIndex]) }
            LaunchedEffect(selected, segmentPx) {
                acceptedGesture = false
                dragging = false
                rawOffset = selectedIndex * segmentPx
            }
            Box(Modifier.fillMaxSize().pointerInput(segmentPx, modes.size) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Eligibility belongs to the original touch, not its post-slop location.
                    // A quick drag can cross an entire segment in its first move event.
                    if (abs(down.position.y - (thumbOffset.value + segmentPx / 2f)) > segmentPx / 2f) {
                        return@awaitEachGesture
                    }
                    val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        change.consume()
                        acceptedGesture = true
                        dragging = true
                        rawOffset = (thumbOffset.value + overSlop).coerceIn(0f, segmentPx * (modes.size - 1))
                    } ?: return@awaitEachGesture
                    val completed = verticalDrag(start.id) { change ->
                        if (acceptedGesture) {
                            rawOffset = (rawOffset + change.positionChange().y).coerceIn(0f, segmentPx * (modes.size - 1))
                            change.consume()
                        }
                    }
                    if (completed && acceptedGesture) {
                        modeChangeAtRelease(rawOffset, segmentPx, modes, latestSelected.value)?.let(latestCommit.value)
                    }
                    acceptedGesture = false
                    dragging = false
                    latestPreview.value(latestSelected.value)
                }
            }) {
                ModeThumb(theme, Modifier.fillMaxWidth().height(segment)
                    .offset { IntOffset(0, thumbOffset.value.roundToInt()) })
                Column(Modifier.fillMaxSize()) {
                    modes.forEach { mode ->
                        Box(Modifier.fillMaxWidth().weight(1f)
                            .selectable(selected = selected == mode, role = Role.RadioButton,
                                onClick = { if (mode != latestSelected.value) latestCommit.value(mode) })
                            .semantics { contentDescription = mode.label }, contentAlignment = Alignment.Center) {
                            ModeGlyph(mode, modes[previewIndex] == mode, theme, Modifier.size(29.dp))
                        }
                    }
                }
            }
        }
    }
}
