package com.kolesnikovprod.ksetaorch.download.domain.data

/**
 * **Определяет сетевые ограничения новой задачи загрузки модели.**
 *
 * Политика применяется при создании загрузки и не изменяет
 * ограничения уже запущенной задачи.
 *
 * @property allowOverMeteredNetwork разрешает загрузку через тарифицируемую сеть.
 * @property allowOverRoaming разрешает загрузку в роуминге.
 *
 * @since 0.2
 * @author Stephan Kolesnikov
 */
data class OKxDownloadPolicy(
    val allowOverMeteredNetwork: Boolean = false,
    val allowOverRoaming: Boolean = false,
)
