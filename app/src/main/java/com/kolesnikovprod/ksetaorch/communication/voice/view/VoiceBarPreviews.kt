package com.kolesnikovprod.ksetaorch.communication.voice.view

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals

/** Fixed presentation data never opens a microphone session. @since 0.4 */
@Preview(name = "Voice Bar - Silence", showBackground = true, backgroundColor = 0xFF0C0C15)
@Composable
private fun VoiceSilencePreview() = SurrealVoiceRecordingBar(KsenaxThemeId.SurrealFantasy.visuals,
    true, false, 0f, Modifier.width(360.dp).height(56.dp))

/** Preview-only sustained amplitude. @since 0.4 */
@Preview(name = "Voice Bar - Active Speech", showBackground = true, backgroundColor = 0xFF0C0C15)
@Composable
private fun VoiceSpeechPreview() = SurrealVoiceRecordingBar(KsenaxThemeId.SurrealFantasy.visuals,
    true, false, 0.8f, Modifier.width(360.dp).height(56.dp))

/** Processing is indeterminate; no synthetic percentage is supplied. @since 0.4 */
@Preview(name = "Voice Bar - Processing", showBackground = true, backgroundColor = 0xFF0C0C15)
@Composable
private fun VoiceProcessingPreview() = SurrealVoiceRecordingBar(KsenaxThemeId.SurrealFantasy.visuals,
    false, true, 0f, Modifier.width(360.dp).height(56.dp))
