package com.kolesnikovprod.ksetaorch.download.view.graphics

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Download-local names for the existing Material outlined icon family.
 * Accessible labels belong to the enclosing control, not its decorative icon.
 *
 * @since 0.4
 */
internal enum class DownloadSymbol {
    Download, Local, Recommended, Metered, Roaming, Info, Speed, Clock, Check, Warning, Minimize, Cancel,
}

@Composable
internal fun DownloadIcon(kind: DownloadSymbol, color: Color, modifier: Modifier = Modifier) {
    Icon(imageVector = kind.vector, contentDescription = null, modifier = modifier, tint = color)
}

private val DownloadSymbol.vector: ImageVector
    get() = when (this) {
        DownloadSymbol.Download -> Icons.Outlined.FileDownload
        DownloadSymbol.Local -> Icons.Outlined.Layers
        DownloadSymbol.Recommended -> Icons.Outlined.AutoAwesome
        DownloadSymbol.Metered -> Icons.Outlined.SwapVert
        DownloadSymbol.Roaming -> Icons.Outlined.Flight
        DownloadSymbol.Info -> Icons.Outlined.Info
        DownloadSymbol.Speed -> Icons.Outlined.Speed
        DownloadSymbol.Clock -> Icons.Outlined.Schedule
        DownloadSymbol.Check -> Icons.Outlined.Check
        DownloadSymbol.Warning -> Icons.Outlined.WarningAmber
        DownloadSymbol.Minimize -> Icons.Outlined.Remove
        DownloadSymbol.Cancel -> Icons.Outlined.Close
    }
