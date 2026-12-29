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
import com.muhasabah.app.data.site.HijriCalendar
import com.muhasabah.app.data.site.HijriEvent
import com.muhasabah.app.data.site.MePrayerReminders
import com.muhasabah.app.data.site.MeReminderSettings
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Local reminders, like the website's prayer reminder (src/lib/forbidden-times.ts) plus special days:
 *  - each waqt start and each forbidden window start,
 *  - Ramadan: sehri ending soon and iftar; sunnah-fast days (Ayyam al-Bid, Mon/Thu, Arafah, Ashura): sehri,
 *  - the evening before a special day / night (Eid, Shab-e-Barat, Ramadan start …) and the morning of big days,
 *  - a nightly "fill today's amalnama" nudge.
 * Uses the last prayer timing the app fetched (saved by the home screen), so it works offline.
 * Only the next event is scheduled; the receiver shows it and schedules the one after.
 * Alerts carry a full-screen intent: with the screen off / locked they open [PrayerAlertActivity].
 */
object PrayerAlarms {
    private const val CHANNEL_ID = "prayer_alert"
    private const val DAILY_CHANNEL_ID = "daily_amal"
    private const val ZAWAL_WINDOW = 8
    private const val SUNSET_WINDOW = 15

    enum class Kind { WAQT, FORBIDDEN, SPECIAL, DAILY }

    data class Event(val id: String, val kind: Kind, val title: String, val message: String, val minute: Int) {
        val forbidden: Boolean get() = kind == Kind.FORBIDDEN
    }

    private val FASTS = setOf(HijriEvent.BID, HijriEvent.MON_THU, HijriEvent.ARAFAH, HijriEvent.ASHURA)

    /** Waqt + forbidden events of an ordinary day (also used by the prayer screen). */
    fun events(m: PrayerMinutes): List<Event> = listOf(
        Event("waqt-fajr", Kind.WAQT, "ফজর", "ফজরের সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.fajr),
        Event("waqt-dhuhr", Kind.WAQT, "যোহর", "যোহরের সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.dhuhr),
        Event("waqt-asr", Kind.WAQT, "আসর", "আসরের সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.asr),
        Event("waqt-maghrib", Kind.WAQT, "মাগরিব", "মাগরিবের সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.maghrib),
        Event("waqt-isha", Kind.WAQT, "এশা", "এশার সময় হয়েছে — নামাজের প্রস্তুতি নিন", m.isha),
        Event("forbidden-sunrise", Kind.FORBIDDEN, "সূর্যোদয়ের সময়", "এখন নামাজের নিষিদ্ধ সময় — সূর্যোদয় শেষ হওয়া পর্যন্ত নামাজ পড়বেন না", m.sunrise),
        Event("forbidden-zawal", Kind.FORBIDDEN, "দ্বিপ্রহর (যাওয়াল)", "এখন নামাজের নিষিদ্ধ সময় — যোহরের ওয়াক্ত শুরু হওয়া পর্যন্ত অপেক্ষা করুন", m.dhuhr - ZAWAL_WINDOW),
        Event("forbidden-sunset", Kind.FORBIDDEN, "সূর্যাস্তের সময়", "এখন নামাজের নিষিদ্ধ সময় — সূর্যাস্ত পর্যন্ত নামাজ পড়বেন না (আজকের আসর ছাড়া)", m.maghrib - SUNSET_WINDOW),
    ).sortedBy { it.minute }

    /** Every reminder of [day], filtered by the switches. */
    fun eventsOn(day: LocalDate, m: PrayerMinutes, s: MeReminderSettings): List<Event> {
        val h = HijriCalendar.toHijri(day)
        val todays = HijriCalendar.eventsFor(h, HijriCalendar.weekday(day))
        val tomorrow = day.plusDays(1)
        val next = HijriCalendar.eventsFor(HijriCalendar.toHijri(tomorrow), HijriCalendar.weekday(tomorrow))
        val ramadan = h.m == 9
        val key = day.toString()
        val list = ArrayList<Event>()
        for (e in events(m)) {
            when {
                e.kind == Kind.WAQT && !s.waqt -> {}
                e.kind == Kind.FORBIDDEN && !s.forbidden -> {}
                ramadan && s.special && e.id == "waqt-maghrib" ->
                    list += e.copy(title = "ইফতার ও মাগরিব", message = "ইফতারের সময় হয়েছে — ইফতার করে মাগরিবের নামাজের প্রস্তুতি নিন")
                else -> list += e
            }
        }
        if (s.special) {
            if (ramadan) {
                list += Event("sehri-$key", Kind.SPECIAL, "সেহরির শেষ সময় ঘনিয়ে আসছে", "রমজান ${bnNum(h.d)} — আর ৩০ মিনিটের মধ্যে সেহরি শেষ করুন।", m.sahariEnd - 30)
                if (!s.waqt) list += Event("iftar-$key", Kind.SPECIAL, "ইফতারের সময়", "ইফতারের সময় হয়েছে।", m.iftar)
            } else {
                todays.firstOrNull { it in FASTS }?.let { fast ->
                    list += Event("sehri-$key", Kind.SPECIAL, "আজ ${fast.label} — নফল রোজা", "সেহরির শেষ সময় ঘনিয়ে আসছে (আর ৩০ মিনিট)। ${fast.description}", m.sahariEnd - 30)
                }
            }
            // The evening before: what tomorrow (or tonight) brings.
            val major = next.filter { !it.minor }
            val fastTomorrow = next.firstOrNull { it in FASTS }
            val first = major.firstOrNull()
            val eve: Pair<String, String>? = when {
                first != null -> (if (first.night) "আজ রাতে ${first.label}" else "আগামীকাল ${first.label}") to
                    (first.description + if (fastTomorrow != null && fastTomorrow != first) " আগামীকাল ${fastTomorrow.label}-এর রোজাও রাখতে পারেন।" else "")
                fastTomorrow != null -> "আগামীকাল ${fastTomorrow.label}" to "${fastTomorrow.description} রোজা রাখতে চাইলে সেহরির নিয়ত করে রাখুন।"
                else -> null
            }
            // Night events (Shab-e-Barat, Qadr …) begin at maghrib, so say it then; others after isha.
            if (eve != null) list += Event("eve-$key", Kind.SPECIAL, eve.first, eve.second, if (first?.night == true) m.maghrib + 10 else m.isha + 20)
            // Morning greeting for the big days themselves.
            todays.firstOrNull { !it.minor && !it.night }?.let { ev ->
                list += Event("day-$key", Kind.SPECIAL, "আজ ${ev.label}", ev.description, m.sunrise + 30)
            }
        }
        if (s.daily) list += Event("daily-$key", Kind.DAILY, "আজকের আমলনামা", "আজকের আমলনামা পূরণ করেছেন? ঘুমানোর আগে জমা দিয়ে দিন।", minOf(m.isha + 90, 23 * 60))
        return list.sortedBy { it.minute }
    }

    private fun bnNum(n: Int) = n.toString().map { if (it.isDigit()) '০' + (it - '0') else it }.joinToString("")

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
        if (!settings.notify) return
        val store = PrayerStore(app)
        val minutes = store.lastTiming?.minutes ?: return
        val zone = runCatching { ZoneId.of(store.place.tz) }.getOrDefault(ZoneId.systemDefault())
        val next = nextEvent(minutes, zone, settings) ?: return
        val at = next.second.toInstant().toEpochMilli()

        val intent = Intent(app, PrayerAlarmReceiver::class.java)
            .putExtra("id", next.first.id)
            .putExtra("kind", next.first.kind.name)
            .putExtra("title", next.first.title)
            .putExtra("message", next.first.message)
            .putExtra("at", at)
        val fire = PendingIntent.getBroadcast(app, 7, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            // An alarm-clock alarm is never batched or delayed (realme/Oppo stretch normal exact alarms by
            // up to ~40 min); it also shows the next reminder time on the lock screen.
            val show = PendingIntent.getActivity(
                app, 8,
                Intent(app, MainActivity::class.java).putExtra("url", "/dashboard/prayer").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fire)
        } else {
            // Without exact-alarm access Android may delay a plain alarm; keep the window short.
            alarms.setWindow(AlarmManager.RTC_WAKEUP, at, 5 * 60_000L, fire)
        }
    }

    private fun nextEvent(m: PrayerMinutes, zone: ZoneId, s: MeReminderSettings): Pair<Event, ZonedDateTime>? {
        val now = ZonedDateTime.now(zone)
        for (dayOffset in 0..2) {
            val day: LocalDate = now.toLocalDate().plusDays(dayOffset.toLong())
            for (e in eventsOn(day, m, s)) {
                val at = day.atStartOfDay(zone).plusMinutes(e.minute.toLong())
                if (at.isAfter(now.plusSeconds(5))) return e to at
            }
        }
        return null
    }

    private fun channels(nm: NotificationManager) {
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "নামাজ ও বিশেষ দিনের এলার্ট", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "ওয়াক্ত শুরু, নিষিদ্ধ সময়, সেহরি-ইফতার ও বিশেষ দিনের পূর্ণ-স্ক্রিন রিমাইন্ডার"
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                },
            )
        }
        if (nm.getNotificationChannel(DAILY_CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(DAILY_CHANNEL_ID, "আমলনামার রিমাইন্ডার", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "প্রতি রাতে আজকের আমলনামা জমা দেওয়ার কথা মনে করিয়ে দেয়" },
            )
        }
        // The old plain channel is replaced by the full-screen one.
        if (nm.getNotificationChannel("prayer") != null) nm.deleteNotificationChannel("prayer")
    }

    fun show(context: Context, id: String, kind: Kind, title: String, message: String, at: Long = System.currentTimeMillis()) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        channels(nm)
        val daily = kind == Kind.DAILY
        val open = PendingIntent.getActivity(
            context, id.hashCode(),
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { putExtra("url", if (daily) "/dashboard/amalnama" else if (kind == Kind.SPECIAL) "/calendar" else "/dashboard/prayer") },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(context, if (daily) DAILY_CHANNEL_ID else CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(0xFF0F5257.toInt())
            .setContentTitle(com.muhasabah.app.ui.common.Lang.t(title))
            .setContentText(com.muhasabah.app.ui.common.Lang.t(message))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.muhasabah.app.ui.common.Lang.t(message)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setWhen(at)
            .setShowWhen(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (daily) {
            b.setCategory(NotificationCompat.CATEGORY_REMINDER)
        } else {
            val full = PendingIntent.getActivity(
                context, id.hashCode() + 1,
                PrayerAlertActivity.intent(context, id, kind, title, message, at),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            b.setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(full, true)
                .setTimeoutAfter(20 * 60_000L)
        }
        runCatching { NotificationManagerCompat.from(context).notify(id.hashCode(), b.build()) }
    }

    fun dismiss(context: Context, id: String) = NotificationManagerCompat.from(context).cancel(id.hashCode())
}

/** Shows the due reminder and schedules the next one; also re-arms after reboot / time changes. */
class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id")
        if (id != null) {
            val kind = runCatching { PrayerAlarms.Kind.valueOf(intent.getStringExtra("kind").orEmpty()) }
                .getOrDefault(if (id.startsWith("forbidden")) PrayerAlarms.Kind.FORBIDDEN else PrayerAlarms.Kind.WAQT)
            PrayerAlarms.show(
                context, id, kind,
                intent.getStringExtra("title").orEmpty(), intent.getStringExtra("message").orEmpty(),
                intent.getLongExtra("at", System.currentTimeMillis()),
            )
        }
        PrayerAlarms.schedule(context)
    }
}
