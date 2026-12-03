package com.muhasabah.app.ui.social

import com.muhasabah.app.ui.common.bn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Chat date helpers — always Bangladesh time, Bangla digits (website's components/chat/format.ts). */
internal object ChatFormat {
    private val TZ: ZoneId = ZoneId.of("Asia/Dhaka")
    private val MONTHS = listOf("জানুয়ারী", "ফেব্রুয়ারী", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")
    private val SHORT_MONTHS = listOf("জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন", "জুল", "আগ", "সেপ", "অক্টো", "নভে", "ডিসে")

    private fun at(iso: String): ZonedDateTime? = runCatching { Instant.parse(iso).atZone(TZ) }.getOrNull()

    fun dayKey(iso: String): LocalDate? = at(iso)?.toLocalDate()

    private fun today(): LocalDate = LocalDate.now(TZ)

    /** "ভোর ৫:১০", "দুপুর ১:০৫", "রাত ১০:০৬". */
    fun time(iso: String): String {
        val t = at(iso) ?: return ""
        val h = t.hour
        val part = when {
            h < 4 -> "রাত"; h < 6 -> "ভোর"; h < 12 -> "সকাল"; h < 15 -> "দুপুর"; h < 18 -> "বিকাল"; h < 20 -> "সন্ধ্যা"; else -> "রাত"
        }
        val h12 = if (h % 12 == 0) 12 else h % 12
        return bn("$part $h12:%02d".format(t.minute))
    }

    /** "আজ" / "গতকাল" / full Bangla date. */
    fun dayLabel(iso: String): String {
        val d = dayKey(iso) ?: return ""
        return when (d) {
            today() -> "আজ"
            today().minusDays(1) -> "গতকাল"
            else -> bn("${d.dayOfMonth} ${MONTHS[d.monthValue - 1]} ${d.year}")
        }
    }

    /** Inbox stamp: time for today, otherwise a short date. */
    fun stamp(iso: String): String {
        val d = dayKey(iso) ?: return ""
        return if (d == today()) time(iso) else bn("${d.dayOfMonth} ${SHORT_MONTHS[d.monthValue - 1]}")
    }

    /** "এইমাত্র", "৫ মিনিট আগে", … (the notification bell's ago()). */
    fun ago(iso: String): String {
        val then = runCatching { Instant.parse(iso) }.getOrNull() ?: return ""
        val minutes = maxOf(0L, Math.round((System.currentTimeMillis() - then.toEpochMilli()) / 60000.0))
        if (minutes < 1) return "এইমাত্র"
        if (minutes < 60) return bn("$minutes মিনিট আগে")
        val hours = Math.round(minutes / 60.0)
        if (hours < 24) return bn("$hours ঘণ্টা আগে")
        return bn("${Math.round(hours / 24.0)} দিন আগে")
    }
}
