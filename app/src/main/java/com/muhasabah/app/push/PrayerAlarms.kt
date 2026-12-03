package com.muhasabah.app.push

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.muhasabah.app.MainActivity
import com.muhasabah.app.R
import com.muhasabah.app.data.PrayerMinutes
import com.muhasabah.app.data.PrayerStore
import com.muhasabah.app.data.site.MePrayerReminders
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Local prayer reminders, like the website's prayer reminder (src/lib/forbidden-times.ts):
 * a notification when each waqt starts and when each forbidden window starts.
 * Uses the last prayer timing the app fetched (saved by the home screen), so it works offline.
 * Only the next event is scheduled; the receiver shows it and schedules the one after.
 */
object PrayerAlarms {
    private const val CHANNEL_ID = "prayer"
    private const val SUNRISE_WINDOW = 15
    private const val ZAWAL_WINDOW = 8
    private const val SUNSET_WINDOW = 15

    data class Event(val id: String, val forbidden: Boolean, val title: String, val message: String, val minute: Int)

    fun events(m: PrayerMinutes): List<Event> = listOf(
        Event("waqt-fajr", false, "ফজর", "ফজরের সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.fajr),
        Event("waqt-dhuhr", false, "যোহর", "যোহরের সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.dhuhr),
        Event("waqt-asr", false, "আসর", "আসরের সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.asr),
        Event("waqt-maghrib", false, "মাগরিব", "মাগরিবের সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.maghrib),
        Event("waqt-isha", false, "এশা", "এশার সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.isha),
        Event("forbidden-sunrise", true, "সূর্যোদয়ের সময়", "এখন নামাজের নিষিদ্ধ সময় — সূর্যোদয় শেষ হওয়া পর্যন্ত নামাজ পড়বেন না", m.sunrise),
        Event("forbidden-zawal", true, "দ্বিপ্রহর (যাওয়াল)", "এখন নামাজের নিষিদ্ধ সময় — যোহরের ওয়াক্ত শুরু হওয়া পর্যন্ত অপেক্ষা করুন", m.dhuhr - ZAWAL_WINDOW),
        Event("forbidden-sunset", true, "সূর্যাস্তের সময়", "এখন নামাজের নিষিদ্ধ সময় — সূর্যাস্ত পর্যন্ত নামাজ পড়বেন না (আজকের আসর ছাড়া)", m.maghrib - SUNSET_WINDOW),
    ).sortedBy { it.minute }

    /** (Re)schedules the next enabled reminder, or cancels when reminders are off. */
    fun schedule(context: Context) {
        val app = context.applicationContext
        val alarms = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            app, 7, Intent(app, PrayerAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.cancel(pending)

        val settings = MePrayerReminders.settings(app).value
        if (!settings.notify || (!settings.waqt && !settings.forbidden)) return
        val store = PrayerStore(app)
        val minutes = store.lastTiming?.minutes ?: return
        val zone = runCatching { ZoneId.of(store.place.tz) }.getOrDefault(ZoneId.systemDefault())
        val next = nextEvent(minutes, zone, settings.waqt, settings.forbidden) ?: return

        val intent = Intent(app, PrayerAlarmReceiver::class.java)
            .putExtra("id", next.first.id)
            .putExtra("title", next.first.title)
            .putExtra("message", next.first.message)
        val fire = PendingIntent.getBroadcast(app, 7, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val at = next.second.toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        } else {
            // Without exact-alarm access Android may delay a plain alarm by most of an hour.
            alarms.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, fire)
        }
    }

    private fun nextEvent(m: PrayerMinutes, zone: ZoneId, waqt: Boolean, forbidden: Boolean): Pair<Event, ZonedDateTime>? {
        val now = ZonedDateTime.now(zone)
        val list = events(m).filter { if (it.forbidden) forbidden else waqt }
        for (dayOffset in 0..1) {
            val day: LocalDate = now.toLocalDate().plusDays(dayOffset.toLong())
            for (e in list) {
                val at = day.atStartOfDay(zone).plusMinutes(e.minute.toLong())
                if (at.isAfter(now.plusSeconds(5))) return e to at
            }
        }
        return null
    }

    fun show(context: Context, id: String, title: String, message: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "নামাজের সময়", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "ওয়াক্ত শুরু ও নিষিদ্ধ সময়ের রিমাইন্ডার" },
            )
        }
        val open = PendingIntent.getActivity(
            context, id.hashCode(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(0xFF0F5257.toInt())
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id.hashCode(), n) }
    }
}

/** Shows the due reminder and schedules the next one; also re-arms after reboot / time changes. */
class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id")
        if (id != null) {
            PrayerAlarms.show(context, id, intent.getStringExtra("title").orEmpty(), intent.getStringExtra("message").orEmpty())
        }
        PrayerAlarms.schedule(context)
    }
}
