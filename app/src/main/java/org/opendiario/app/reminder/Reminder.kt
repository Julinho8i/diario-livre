package org.opendiario.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.opendiario.app.MainActivity
import org.opendiario.app.R
import java.util.concurrent.TimeUnit

object ReminderNotifications {
    const val CHANNEL_ID = "diary_reminders"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_reminders),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Lembretes para escrever no diário" }
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ActivityCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
}

/**
 * Lembretes via WorkManager (sobrevivem a reboot sem alarme exato),
 * substituindo AlarmManager com permissão especial.
 */
object ReminderScheduler {
    fun schedule(context: Context, entryId: Long, title: String, atMillis: Long) {
        ReminderNotifications.ensureChannel(context)
        val delay = (atMillis - System.currentTimeMillis()).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                androidx.work.workDataOf(
                    ReminderWorker.KEY_ENTRY_ID to entryId,
                    ReminderWorker.KEY_TITLE to title.ifBlank { "Diário Livre" }
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName(entryId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, entryId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(entryId))
    }

    private fun uniqueName(entryId: Long) = "reminder-$entryId"
}

class ReminderWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entryId = inputData.getLong(KEY_ENTRY_ID, 0L)
        val title = inputData.getString(KEY_TITLE) ?: "Diário Livre"
        if (!ReminderNotifications.hasPermission(applicationContext)) return Result.success()

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_ENTRY_ID, entryId)
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            entryId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, ReminderNotifications.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Hora de escrever")
            .setContentText(title)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(entryId.toInt(), notification)
        }
        return Result.success()
    }

    companion object {
        const val KEY_ENTRY_ID = "entry_id"
        const val KEY_TITLE = "title"
    }
}
