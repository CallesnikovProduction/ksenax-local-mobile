package com.kolesnikovprod.ksetaorch.ui.main.center

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kolesnikovprod.ksetaorch.ui.theme.design.KsenaxFontFamily
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Changing a phrase's line count must not move adjacent workspace controls. @since 0.4 */
class StablePhraseRegionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun shortAndLongPhrasesKeepTheActionAnchor() {
        val phrases = listOf("Короткая фраза", "Длинная фраза, которая занимает несколько строк и сохраняет своё полное содержание")
        var current by mutableStateOf(phrases.first())
        compose.setContent {
            Column(Modifier.width(200.dp)) {
                Text("Документы / Проект", Modifier.testTag("path"))
                StablePhraseRegion(phrases, Modifier.fillMaxWidth()) {
                    Text(current, fontFamily = KsenaxFontFamily.MANROPE, fontSize = 13.sp,
                        lineHeight = 21.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth())
                }
                Button({}, Modifier.testTag("action")) { Text("Рабочая папка") }
            }
        }
        val pathBefore = compose.onNodeWithTag("path").fetchSemanticsNode().boundsInRoot
        val actionBefore = compose.onNodeWithTag("action").fetchSemanticsNode().boundsInRoot
        compose.runOnIdle { current = phrases.last() }
        compose.waitForIdle()
        assertEquals(pathBefore, compose.onNodeWithTag("path").fetchSemanticsNode().boundsInRoot)
        assertEquals(actionBefore, compose.onNodeWithTag("action").fetchSemanticsNode().boundsInRoot)
    }
}
