package com.kolesnikovprod.ksetaorch.ui.main.bottombar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.R
import com.kolesnikovprod.ksetaorch.download.view.KsenaxCompactDownloadBottomBar
import com.kolesnikovprod.ksetaorch.ui.components.GradientIcon
import com.kolesnikovprod.ksetaorch.ui.components.KsenaxPressableBox
import com.kolesnikovprod.ksetaorch.ui.components.whileKsenaxPressed
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarActionButtonSize
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarActionSpacing
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarBackdropFadeHeight
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarBackdropOpaqueInset
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarBaseContainerHeight
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarCollapsedFrameHeight
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarDefaultBottomPadding
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarExpandedFrameHeight
import com.kolesnikovprod.ksetaorch.ui.shared.pixel.PixelBarFrame
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarInputHorizontalPadding
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarInputVerticalPadding
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarKeyboardBottomPadding
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarMicrophoneIconSize
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarSendIconSize
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.BottomBarTopPadding
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.ButtonAsPixeledFrame
import com.kolesnikovprod.ksetaorch.ui.main.bottombar.common.PixelPermissionDeniedCross
import com.kolesnikovprod.ksetaorch.communication.voice.view.VoiceActivityPanel
import com.kolesnikovprod.ksetaorch.communication.voice.view.VoicePanelBottomOffset
import com.kolesnikovprod.ksetaorch.communication.voice.view.VoicePanelHeight
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily
import com.kolesnikovprod.ksetaorch.ui.main.download.KsenaxDownloadPresentation
import com.kolesnikovprod.ksetaorch.ui.theme.design.mintLoaderGradientBrush
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeVisuals
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassTokens
import com.kolesnikovprod.ksetaorch.ui.shared.glass.glassRim
import com.kolesnikovprod.ksetaorch.communication.voice.view.SurrealVoiceRecordingBar
import kotlinx.coroutines.flow.distinctUntilChanged

internal fun calculateImeVisibilityFraction(
    currentBottomPx: Int,
    animationSourceBottomPx: Int,
    animationTargetBottomPx: Int,
): Float {
    val animationRangePx = maxOf(
        currentBottomPx,
        animationSourceBottomPx,
        animationTargetBottomPx,
    )
    return if (animationRangePx > 0) {
        (currentBottomPx.toFloat() / animationRangePx.toFloat())
            .coerceIn(0f, 1f)
    } else {
        0f
    }
}

/**
 * Existing input/voice/install presentation, with caller-controlled voice visibility.
 * Hiding visualization does not stop capture or alter the recorder's state.
 * @since 0.4
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlowingBottomBar(
    theme:             KsenaxThemeVisuals,
    value:             String,
    onValueChange:     (String) -> Unit,
    hasMicPermission:  Boolean,
    isRecordingVoice:  Boolean,
    isProcessingVoice: Boolean,
    voiceLevel:        Float,
    onMicClick:        () -> Unit,
    onSendClick:       () -> Unit,
    isGenerating:      Boolean = false,
    isInputEnabled:    Boolean = true,
    showMicButton:     Boolean = true,
    onStopClick:       () -> Unit = {},
    downloadPresentation: KsenaxDownloadPresentation? = null,
    onDownloadClick:   () -> Unit = {},
    onHeightChanged:   (Dp) -> Unit = {},
    modifier:          Modifier = Modifier,
    voiceVisualizationEnabled: Boolean = true,
) {
    val density = LocalDensity.current
    val surreal = theme.id == KsenaxThemeId.SurrealFantasy
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var pixelizedBottomBarHeight by remember {
        mutableStateOf(0.dp)
    }
    var inputFrameHeight by remember {
        mutableStateOf(BottomBarCollapsedFrameHeight)
    }
    val containerHeight =
        BottomBarBaseContainerHeight +
            (inputFrameHeight - BottomBarCollapsedFrameHeight)
                .coerceAtLeast(0.dp)

    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val imeAnimationSourceBottomPx =
        WindowInsets.imeAnimationSource.getBottom(density)
    val imeAnimationTargetBottomPx =
        WindowInsets.imeAnimationTarget.getBottom(density)
    val imeVisibilityFraction = calculateImeVisibilityFraction(
        currentBottomPx = imeBottomPx,
        animationSourceBottomPx = imeAnimationSourceBottomPx,
        animationTargetBottomPx = imeAnimationTargetBottomPx,
    )
    val imeBottomPadding = with(density) {
        imeBottomPx.toDp()
    }
    val bottomBarBottomPadding = lerp(
        start = if (surreal) maxOf(16.dp, with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }) else BottomBarDefaultBottomPadding,
        stop = BottomBarKeyboardBottomPadding,
        fraction = imeVisibilityFraction,
    )
    LaunchedEffect(downloadPresentation != null) {
        if (downloadPresentation != null) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = -imeBottomPadding)
            .height(if (surreal) inputFrameHeight + bottomBarBottomPadding + 24.dp else containerHeight),
    ) {
        if (!surreal) Canvas(modifier = Modifier.matchParentSize()) {
            val frameTopY = (
                size.height -
                    bottomBarBottomPadding.toPx() -
                    inputFrameHeight.toPx()
                ).coerceIn(0f, size.height)
            val opaqueTopY = (
                frameTopY + BottomBarBackdropOpaqueInset.toPx()
                ).coerceIn(0f, size.height)
            val fadeTopY = (
                frameTopY - BottomBarBackdropFadeHeight.toPx()
                ).coerceAtLeast(0f)

            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.18f to Color.Black.copy(alpha = 0.05f),
                        0.46f to Color.Black.copy(alpha = 0.20f),
                        0.72f to Color.Black.copy(alpha = 0.58f),
                        1.00f to Color.Black.copy(alpha = 0.96f),
                    ),
                    startY = fadeTopY,
                    endY = opaqueTopY,
                ),
                topLeft = Offset(0f, fadeTopY),
                size = Size(size.width, opaqueTopY - fadeTopY),
            )

            drawRect(
                color = Color.Black.copy(alpha = 0.98f),
                topLeft = Offset(0f, opaqueTopY),
                size = Size(size.width, size.height - opaqueTopY),
            )
        }

        AnimatedVisibility(
            visible =
                downloadPresentation == null &&
                    voiceVisualizationEnabled &&
                    (isRecordingVoice || isProcessingVoice),
            enter = slideInVertically(
                initialOffsetY = { panelHeight -> panelHeight },
                animationSpec = tween(durationMillis = 220),
            ) + fadeIn(animationSpec = tween(durationMillis = 140)),
            exit = slideOutVertically(
                targetOffsetY = { panelHeight -> panelHeight },
                animationSpec = tween(durationMillis = 220),
            ) + fadeOut(animationSpec = tween(durationMillis = 160)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset {
                    val panelOffset =
                        if (pixelizedBottomBarHeight > 0.dp) {
                            pixelizedBottomBarHeight - (if (surreal) 8.dp else BottomBarTopPadding) + 8.dp
                        } else {
                            bottomBarBottomPadding + VoicePanelBottomOffset
                        }
                    IntOffset(x = 0, y = -panelOffset.roundToPx())
                }
                .padding(horizontal = 27.dp),
        ) {
            if (surreal) SurrealVoiceRecordingBar(theme, isRecordingVoice, isProcessingVoice, voiceLevel,
                Modifier.widthIn(max = 680.dp).fillMaxWidth().height(56.dp))
            else VoiceActivityPanel(
                frameBrush = theme.voiceBrush,
                isRecordingVoice = isRecordingVoice,
                isProcessingVoice = isProcessingVoice,
                voiceLevel = voiceLevel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VoicePanelHeight),
            )
        }

        if (downloadPresentation == null) {
            MainInputBar(
                theme                = theme,
                value                = value,
                onValueChange        = onValueChange,
                hasMicPermission     = hasMicPermission,
                isRecordingVoice     = isRecordingVoice,
                onMicClick           = onMicClick,
                onSendClick          = onSendClick,
                isGenerating         = isGenerating,
                isInputEnabled       = isInputEnabled,
                showMicButton        = showMicButton,
                onStopClick          = onStopClick,
                bottomContentPadding = bottomBarBottomPadding,
                onHeightChanged      = { height ->
                    pixelizedBottomBarHeight = height
                    onHeightChanged(height)
                },
                onFrameHeightChanged = { height ->
                    inputFrameHeight = height
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            KsenaxCompactDownloadBottomBar(
                theme = theme,
                presentation = downloadPresentation,
                onClick = onDownloadClick,
                bottomContentPadding = bottomBarBottomPadding,
                onHeightChanged = { height ->
                    pixelizedBottomBarHeight = height
                    inputFrameHeight = (height - bottomBarBottomPadding - (if (surreal) 8.dp else BottomBarTopPadding)).coerceAtLeast(54.dp)
                    onHeightChanged(height)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun MainInputBar(
    theme:                KsenaxThemeVisuals,
    value:                String,
    onValueChange:        (String) -> Unit,
    hasMicPermission:     Boolean,
    isRecordingVoice:     Boolean,
    onMicClick:           () -> Unit,
    onSendClick:          () -> Unit,
    isGenerating:         Boolean,
    isInputEnabled:       Boolean,
    showMicButton:        Boolean,
    onStopClick:          () -> Unit,
    bottomContentPadding: Dp,
    onHeightChanged:      (Dp) -> Unit,
    onFrameHeightChanged: (Dp) -> Unit,
    modifier:             Modifier = Modifier,
) {
    val density = LocalDensity.current
    val surreal = theme.id == KsenaxThemeId.SurrealFantasy
    val tokens = glassTokens(theme)
    val topPadding = if (surreal) 8.dp else BottomBarTopPadding
    val microphoneBrush =
        if (isRecordingVoice) mintLoaderGradientBrush else theme.controlsBrush
    val inputState = rememberTextFieldState(initialText = value)
    val inputScrollState = rememberScrollState()
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnHeightChanged by rememberUpdatedState(onHeightChanged)
    var measuredFrameHeight by remember {
        mutableStateOf(BottomBarCollapsedFrameHeight)
    }

    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }
            .distinctUntilChanged()
            .collect { nextValue ->
                currentOnValueChange(nextValue)
            }
    }

    LaunchedEffect(value) {
        if (inputState.text.toString() != value) {
            inputState.setTextAndPlaceCursorAtEnd(value)
        }
    }

    LaunchedEffect(measuredFrameHeight, bottomContentPadding, topPadding) {
        currentOnHeightChanged(
            measuredFrameHeight + topPadding + bottomContentPadding,
        )
    }

    Box(
        modifier = modifier
            .widthIn(max = if (surreal) 680.dp else Dp.Infinity)
            .fillMaxWidth()
            .then(if (surreal) Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)) else Modifier)
            .padding(horizontal = 13.dp)
            .padding(top = topPadding, bottom = bottomContentPadding)
            .heightIn(
                min = if (surreal) 60.dp else BottomBarCollapsedFrameHeight,
                max = if (surreal) Dp.Infinity else BottomBarExpandedFrameHeight,
            )
            .onSizeChanged { size ->
                val nextFrameHeight = with(density) { size.height.toDp() }
                measuredFrameHeight = nextFrameHeight
                onFrameHeightChanged(nextFrameHeight)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (surreal) Box(Modifier.matchParentSize().clip(RoundedCornerShape(30.dp))
            .background(tokens.inputSurface).glassRim(tokens, 30.dp))
        else PixelBarFrame(
            modifier = Modifier.matchParentSize(),
            frameBrush = theme.controlsBrush,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                state = inputState,
                enabled = isInputEnabled,
                lineLimits = TextFieldLineLimits.MultiLine(
                    minHeightInLines = 1,
                    maxHeightInLines = 3,
                ),
                scrollState = inputScrollState,
                cursorBrush = if (surreal) Brush.linearGradient(listOf(tokens.text, tokens.text)) else theme.controlsBrush,
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 14.sp,
                    fontFamily = if (surreal) KsenaxFontFamily.MANROPE else KsenaxFontFamily.STANDALONE_DEPARTURE_MONO,
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        horizontal = BottomBarInputHorizontalPadding,
                        vertical = BottomBarInputVerticalPadding,
                    ),
                decorator = { innerTextField ->
                    if (inputState.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.voice_input_placeholder),
                            color = if (surreal) tokens.secondary else Color(0xFF6F7C8A),
                            fontSize = 14.sp,
                            fontFamily = if (surreal) KsenaxFontFamily.MANROPE else KsenaxFontFamily.STANDALONE_DEPARTURE_MONO,
                        )
                    }
                    innerTextField()
                },
            )

            if (surreal) {
                Box(Modifier.width(1.dp).height(24.dp).background(tokens.edge.copy(alpha = 0.35f)))
                if (showMicButton) SurrealMicButton(theme, isRecordingVoice, hasMicPermission, onMicClick)
                SurrealSendButton(theme, isGenerating, isGenerating || (isInputEnabled && value.isNotBlank())) {
                    if (isGenerating) onStopClick() else if (value.isNotBlank()) onSendClick()
                }
                Spacer(Modifier.width(6.dp))
            } else Row(
                modifier = Modifier.padding(start = 12.dp, end = 13.dp),
                horizontalArrangement =
                    Arrangement.spacedBy(BottomBarActionSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showMicButton) {
                    ButtonAsPixeledFrame(
                        buttonSize = BottomBarActionButtonSize,
                        onClick = onMicClick,
                        frameBrush = microphoneBrush,
                        modifier = Modifier.semantics {
                            contentDescription = if (isRecordingVoice) "Остановить запись" else "Голосовой ввод"
                        },
                    ) { pressed ->
                        GradientIcon(
                            drawableId = R.drawable.bb_microphone,
                            contentDescription = null,
                            brush = microphoneBrush.whileKsenaxPressed(pressed),
                            modifier =
                                Modifier.size(BottomBarMicrophoneIconSize),
                        )

                        if (!hasMicPermission) {
                            PixelPermissionDeniedCross(
                                modifier = Modifier.size(25.dp),
                            )
                        }
                    }
                }

                ButtonAsPixeledFrame(
                    buttonSize = BottomBarActionButtonSize,
                    frameBrush = theme.controlsBrush,
                    modifier = Modifier.semantics {
                        contentDescription = if (isGenerating) "Остановить выполнение" else "Отправить сообщение"
                    },
                    onClick = {
                        if (isGenerating) {
                            onStopClick()
                        } else if (value.isNotBlank()) {
                            onSendClick()
                        }
                    },
                ) { pressed ->
                    val pressedBrush = theme.controlsBrush.whileKsenaxPressed(pressed)
                    if (isGenerating) {
                        GenerationStopIcon(
                            brush = pressedBrush,
                            modifier = Modifier.size(BottomBarSendIconSize),
                        )
                    } else {
                        GradientIcon(
                            drawableId = R.drawable.bb_send_message,
                            contentDescription = null,
                            brush = pressedBrush,
                            modifier = Modifier
                                .size(BottomBarSendIconSize)
                                .offset(x = 1.dp, y = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenerationStopIcon(
    brush: Brush,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val outerSize = size.minDimension * 0.76f
        val innerSize = size.minDimension * 0.34f
        val outerTopLeft = Offset(
            x = (size.width - outerSize) / 2f,
            y = (size.height - outerSize) / 2f,
        )

        drawRect(
            brush = brush,
            topLeft = outerTopLeft,
            size = Size(outerSize, outerSize),
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(
                x = (size.width - innerSize) / 2f,
                y = (size.height - innerSize) / 2f,
            ),
            size = Size(innerSize, innerSize),
        )
    }
}
