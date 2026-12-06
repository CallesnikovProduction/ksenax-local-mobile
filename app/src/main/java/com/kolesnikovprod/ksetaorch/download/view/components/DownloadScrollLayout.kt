package com.kolesnikovprod.ksetaorch.download.view.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Only information scrolls; command buttons stay inside the visible surface. @since 0.4 */
@Composable
internal fun DownloadScrollLayout(
    modifier: Modifier = Modifier,
    decorationSpace: Dp = 0.dp,
    compact: Boolean = false,
    actions: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(bottom = decorationSpace)) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(if (compact) 14.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = if (compact) 12.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.widthIn(max = if (compact) 560.dp else Dp.Infinity).fillMaxWidth()) { actions() }
        }
    }
}
