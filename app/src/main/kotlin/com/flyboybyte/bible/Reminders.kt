package com.flyboybyte.bible

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.concurrent.thread

private const val SHOW = "com.flyboybyte.bible.SHOW"
private const val KEEP = "com.flyboybyte.bible.KEEP"
private const val MOST = 6

/** Verse notifications: one alarm for each chosen time, each set again when it goes off. */
class Reminders : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getIntExtra("slot", 0)
        val pending = goAsync()
        thread {
            try {
                val store = Store(context.filesDir)
                if (intent.action == KEEP) {
                    val id = "$FAVORITE:${intent.getIntExtra("book", 0)}:${intent.getIntExtra("chapter", 0)}:${intent.getIntExtra("verse", 0)}"
                    store.add(Thought(id = id, kind = FAVORITE))
                    context.getSystemService(NotificationManager::class.java).cancel(slot + 1)
                } else {
                    val times = store.prefs().times
                    schedule(context, times)
                    if (intent.action == SHOW && slot in times.indices) show(context, store, slot)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun show(context: Context, store: Store, slot: Int) {
        val bible = Library(context.filesDir).load(store.prefs().translation)
        val v = store.verse(LocalDate.now(), slot)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("daily", "Daily verse", NotificationManager.IMPORTANCE_DEFAULT))
        fun Intent.place() = putExtra("book", v.book).putExtra("chapter", v.chapter).putExtra("verse", v.from).putExtra("slot", slot)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(context, 100 + slot, Intent(context, MainActivity::class.java).place(), flags)
        val keep = PendingIntent.getBroadcast(context, 200 + slot, Intent(context, Reminders::class.java).setAction(KEEP).place(), flags)
        manager.notify(
            slot + 1,
            Notification.Builder(context, "daily").setSmallIcon(R.drawable.ic_book)
                .setContentTitle("${bible.reference(v)} · ${v.theme}")
                .setContentText(bible.words(v)).setStyle(Notification.BigTextStyle().bigText(bible.words(v)))
                .setContentIntent(open).setAutoCancel(true)
                .addAction(Notification.Action.Builder(null, "★ Favorite", keep).build())
                .build(),
        )
    }

    companion object {
        fun schedule(context: Context, times: List<Int>) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            for (slot in 0 until MOST) {
                val fire = PendingIntent.getBroadcast(
                    context, slot, Intent(context, Reminders::class.java).setAction(SHOW).putExtra("slot", slot),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val minutes = times.getOrNull(slot)
                if (minutes == null) {
                    alarms.cancel(fire)
                    continue
                }
                val now = ZonedDateTime.now()
                var next = now.toLocalDate().atTime(minutes / 60, minutes % 60).atZone(now.zone)
                if (!next.isAfter(now)) next = next.plusDays(1)
                // Not exact to the minute, which needs no special permission.
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), fire)
            }
        }
    }
}
