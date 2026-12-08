package com.kolesnikovprod.ksetaorch.ui.main.mode

import com.kolesnikovprod.ksetaorch.ui.main.model.ChatMode
import kotlin.math.roundToInt

/** Existing mode copy shared by both visual presentations, without a capability catalogue. @since 0.4 */
internal val ChatMode.description: String
    get() = when (this) {
        ChatMode.Basic -> "Стандартный диалог с локальной моделью"
        ChatMode.Agentic -> "Режим для действий\nна устройстве из рабочей папки."
        ChatMode.Temporaric -> "Временный чат. Не регистрируется в памяти."
    }

/** Thumb positions are segment origins, independent of density and panel size. @since 0.4 */
internal fun nearestModeIndex(offset: Float, segmentHeight: Float, count: Int): Int {
    if (count <= 1 || !offset.isFinite() || !segmentHeight.isFinite() || segmentHeight <= 0f) return 0
    return (offset / segmentHeight).roundToInt().coerceIn(0, count - 1)
}

/** Releasing on the authoritative mode does not repeat its functional side effects. @since 0.4 */
internal fun modeChangeAtRelease(offset: Float, segmentHeight: Float, modes: List<ChatMode>, selected: ChatMode): ChatMode? {
    if (!offset.isFinite() || !segmentHeight.isFinite() || segmentHeight <= 0f) return null
    return modes.getOrNull(nearestModeIndex(offset, segmentHeight, modes.size))?.takeUnless { it == selected }
}
