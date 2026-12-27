package com.flyboybyte.bible

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime
import kotlin.concurrent.thread

private const val SHOW = "com.flyboybyte.bible.SHOW"

/** The daily verse: one alarm at a time, set again each time it goes off. */
class Reminders : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        thread {
            try {
                val prefs = Store(context.filesDir).prefs()
                schedule(context, prefs.remindAt)
                if (intent.action == SHOW && prefs.remindAt >= 0) show(context, prefs.translation)
            } finally {
                pending.finish()
            }
        }
    }

    private fun show(context: Context, translation: String) {
        val bible = Library(context.filesDir).load(translation)
        val v = dailyVerse()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("daily", "Daily verse", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java).putExtra("book", v.book).putExtra("chapter", v.chapter).putExtra("verse", v.verse),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            1,
            Notification.Builder(context, "daily").setSmallIcon(R.drawable.ic_book).setContentTitle(bible.reference(v))
                .setContentText(bible.words(v)).setStyle(Notification.BigTextStyle().bigText(bible.words(v)))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
    }

    companion object {
        fun schedule(context: Context, minutes: Int) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val fire = PendingIntent.getBroadcast(
                context, 0, Intent(context, Reminders::class.java).setAction(SHOW),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            if (minutes < 0) return alarms.cancel(fire)
            val now = ZonedDateTime.now()
            var next = now.toLocalDate().atTime(minutes / 60, minutes % 60).atZone(now.zone)
            if (!next.isAfter(now)) next = next.plusDays(1)
            // Not exact to the minute, which needs no special permission.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), fire)
        }
    }
}
