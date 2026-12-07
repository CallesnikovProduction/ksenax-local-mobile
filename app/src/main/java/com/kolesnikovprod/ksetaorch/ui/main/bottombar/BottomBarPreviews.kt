package com.kolesnikovprod.ksetaorch.ui.main.bottombar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.kolesnikovprod.ksetaorch.ui.theme.KsenaxThemeId
import com.kolesnikovprod.ksetaorch.ui.theme.visuals

/** Callback-only fixtures keep capture, downloads and generation outside Preview. @since 0.4 */
@Preview(name = "Bottom Bar - Idle", widthDp = 393, heightDp = 220, showBackground = true, backgroundColor = 0xFF0C0C15)
@Preview(name = "Bottom Bar - Compact Large Font", widthDp = 320, heightDp = 300, fontScale = 1.8f, showBackground = true, backgroundColor = 0xFF0C0C15)
@Composable
private fun BottomBarIdlePreview() {
    Box(Modifier.fillMaxSize()) {
        GlowingBottomBar(KsenaxThemeId.SurrealFantasy.visuals, "", {}, true, false, false, 0f, {}, {},
            modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/** Recording flags are demonstration values only. @since 0.4 */
@Preview(name = "Bottom Bar - Recording", widthDp = 393, heightDp = 220, showBackground = true, backgroundColor = 0xFF0C0C15)
@Composable
private fun BottomBarRecordingPreview() {
    Box(Modifier.fillMaxSize()) {
        GlowingBottomBar(KsenaxThemeId.SurrealFantasy.visuals, "Запись голоса", {}, true, true, false, 0.6f, {}, {},
            modifier = Modifier.align(Alignment.BottomCenter))
    }
}
