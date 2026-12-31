package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

object ReminderScheduler {
    private const val CHANNEL_ID = "jarvis_local_reminders_v1"
    private const val KEY_TITLE = "reminder_text"
    private const val KEY_ID = "reminder_row_id"

    fun createChannelIfNeeded(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            ctx.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = ctx.getString(R.string.reminder_channel_desc)
        }
        nm.createNotificationChannel(channel)
    }

    fun schedule(ctx: Context, id: Long, title: String, triggerAtMillis: Long) {
        createChannelIfNeeded(ctx)
        val alarm = ctx.getSystemService(AlarmManager::class.java) ?: return
        val broadcast = Intent(ctx, ReminderReceiver::class.java).apply {
            putExtra(KEY_ID, id)
            putExtra(KEY_TITLE, title)
        }
        val pi = PendingIntent.getBroadcast(
            ctx,
            id.hashCode(),
            broadcast,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val fireTime = maxOf(triggerAtMillis, System.currentTimeMillis() + 5_000L)
        alarm.set(AlarmManager.RTC_WAKEUP, fireTime, pi)
    }

    fun cancel(ctx: Context, id: Long) {
        val alarm = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            ctx,
            id.hashCode(),
            Intent(ctx, ReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarm.cancel(pi)
    }

    internal fun buildNotification(ctx: Context, id: Int, text: String) =
        NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(ctx.getString(R.string.app_name))
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    ctx,
                    id,
                    Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .build()

    internal fun extractPayload(intent: Intent): Pair<Int, String> {
        val id = intent.getLongExtra(KEY_ID, System.currentTimeMillis()).hashCode()
        val label = intent.getStringExtra(KEY_TITLE).orEmpty().ifBlank { "Reminder due" }
        return id to label
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.createChannelIfNeeded(context)
        val (notifId, text) = ReminderScheduler.extractPayload(intent)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(notifId, ReminderScheduler.buildNotification(context, notifId, text)) }
    }
}
