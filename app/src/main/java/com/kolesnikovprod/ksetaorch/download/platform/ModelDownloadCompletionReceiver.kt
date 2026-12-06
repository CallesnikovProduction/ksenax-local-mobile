package com.kolesnikovprod.ksetaorch.download.platform

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Принимает системное уведомление о завершении DownloadManager-задачи.
 *
 * Проверяет действие broadcast и идентификатор загрузки,
 * после чего передаёт финализацию в [BackgroundModelInstallScheduler].
 *
 * Не выполняет файловую работу непосредственно в [onReceive].
 * Использует [goAsync] для кратковременного асинхронного планирования
 * фонового задания без привязки к жизненному циклу UI.
 *
 * При ошибке планирования дальнейшее восстановление предполагается
 * через сохранённое состояние загрузки и механизм recovery.
 *
 * @since 0.3
 * @author Stephan Kolesnikov
 */
internal class ModelDownloadCompletionReceiver : BroadcastReceiver() {

    // BROADCAST HANDLING / ОБРАБОТКА СОБЫТИЯ

    /**
     * Обрабатывает системное событие завершения загрузки.
     *
     * Игнорирует неподходящие события и некорректные ID.
     * Для остальных загрузок инициирует фоновую финализацию.
     *
     * @param context контекст получения broadcast.
     * @param intent системное событие DownloadManager.
     * @since 0.3
     */
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
            return
        }

        val downloadId = intent.getLongExtra(
            DownloadManager.EXTRA_DOWNLOAD_ID,
            INVALID_DOWNLOAD_ID,
        )

        if (downloadId <= 0L) {
            return
        }

        // ASYNC SCHEDULING / АСИНХРОННОЕ ПЛАНИРОВАНИЕ

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                BackgroundModelInstallScheduler(context.applicationContext)
                    .enqueueCompletionFor(downloadId)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                // Восстановление остаётся за persisted recovery-механизмом.
                Log.w(
                    TAG,
                    "downloadId=$downloadId stage=completion_schedule error=${exception.javaClass.simpleName}",
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {

        // CONSTANTS / КОНСТАНТЫ

        /** Некорректный идентификатор системной загрузки. */
        const val INVALID_DOWNLOAD_ID = -1L

        /** Тег диагностических сообщений. */
        const val TAG = "ModelInstall"
    }
}
