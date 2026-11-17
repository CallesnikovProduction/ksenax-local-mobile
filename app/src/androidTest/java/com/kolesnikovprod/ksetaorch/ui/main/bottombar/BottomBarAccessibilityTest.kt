package com.kolesnikovprod.ksetaorch.ui.main.bottombar

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Проверяет доступные имена и действия общей панели ввода.
 * Не запускает модель или Android-инструменты.
 * @author Stephan Kolesnikov
 * @since 0.4
 */
class BottomBarAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun sendAndStopHaveDistinctAccessibleNamesAndActions() {
        val running = mutableStateOf(false)
        var sends = 0
        var stops = 0
        var microphoneClicks = 0
        compose.setContent {
            GlowingBottomBar(
                theme = KsenaxThemeId.MoonValley.visuals,
                value = "Проверка",
                onValueChange = {},
                hasMicPermission = true,
                isRecordingVoice = false,
                isProcessingVoice = false,
                voiceLevel = 0f,
                onMicClick = { microphoneClicks++ },
                onSendClick = { sends++ },
                isGenerating = running.value,
                onStopClick = { stops++ },
            )
        }
        compose.onNodeWithContentDescription("Голосовой ввод").assertHasClickAction().performClick()
        compose.onNodeWithContentDescription("Отправить сообщение").assertHasClickAction().performClick()
        compose.runOnIdle {
            assertEquals(1, microphoneClicks)
            assertEquals(1, sends)
            running.value = true
        }
        compose.onNodeWithContentDescription("Остановить выполнение").assertHasClickAction().performClick()
        compose.runOnIdle {
            assertEquals(1, sends)
            assertEquals(1, stops)
        }
    }
}
