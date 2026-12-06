package com.kolesnikovprod.ksetaorch.download.view

internal fun usesDownloadLandscape(widthDp: Float, heightDp: Float, fontScale: Float): Boolean =
    widthDp >= 600f && widthDp > heightDp * 1.25f && widthDp / fontScale >= 500f

internal fun normalizedDownloadProgress(value: Float): Float =
    if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
