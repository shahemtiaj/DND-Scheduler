package com.emtiaj.dndscheduler.ui.util

import android.content.Context
import android.text.format.DateFormat
import com.emtiaj.dndscheduler.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Time and duration text that follows the phone's 12/24-hour setting and,
 * in Bangla, reads the way people actually say it ("রাত ১১:০০", "সকাল ৭:৩০").
 */
object TimeFormat {

    fun locale(context: Context): Locale = context.resources.configuration.locales[0]

    fun isChinese(context: Context): Boolean =
        com.emtiaj.dndscheduler.engine.Hijri.isSimplifiedChinese(locale(context))

    /** Format a Gregorian date using the best locale-appropriate pattern for [skeleton]. */
    fun formatDate(context: Context, date: java.time.LocalDate, skeleton: String): String {
        val raw = locale(context)
        val loc = runCatching {
            Locale.Builder().setLocale(raw).setUnicodeLocaleKeyword("ca", "gregory").build()
        }.getOrDefault(raw)
        val pattern = DateFormat.getBestDateTimePattern(loc, skeleton)
        return digits(context, date.format(DateTimeFormatter.ofPattern(pattern, loc)))
    }

    /** Short weekday + day for vacation chips/snackbars ("Mon 28" / "12月28日 周一"). */
    fun shortDay(context: Context, day: java.time.LocalDate): String =
        if (isChinese(context)) "${day.monthValue}月${day.dayOfMonth}日 ${dayShort(context, day.dayOfWeek)}"
        else dayShort(context, day.dayOfWeek) + " " + number(context, day.dayOfMonth)

    fun isBangla(context: Context): Boolean =
        context.resources.configuration.locales[0].language == "bn"

    fun digits(context: Context, s: String): String =
        if (!isBangla(context)) s else buildString {
            s.forEach { ch -> append(if (ch in '0'..'9') ('০' + (ch - '0')) else ch) }
        }

    fun time(context: Context, instant: Instant): String =
        time(context, instant.atZone(ZoneId.systemDefault()).toLocalTime())

    fun time(context: Context, t: LocalTime): String {
        val is24 = DateFormat.is24HourFormat(context)
        if (isBangla(context)) {
            if (is24) return digits(context, "%d:%02d".format(Locale.ROOT, t.hour, t.minute))
            val period = when (t.hour) {
                in 4..5 -> "ভোর"
                in 6..11 -> "সকাল"
                in 12..14 -> "দুপুর"
                in 15..17 -> "বিকেল"
                in 18..19 -> "সন্ধ্যা"
                else -> "রাত"
            }
            val h = if (t.hour % 12 == 0) 12 else t.hour % 12
            return "$period " + digits(context, "%d:%02d".format(Locale.ROOT, h, t.minute))
        }
        if (isChinese(context)) {
            if (is24) return "%02d:%02d".format(Locale.ROOT, t.hour, t.minute)
            val period = context.getString(if (t.hour < 12) R.string.am else R.string.pm)
            val h = if (t.hour % 12 == 0) 12 else t.hour % 12
            return "$period " + "%d:%02d".format(Locale.ROOT, h, t.minute)
        }
        val pattern = if (is24) "HH:mm" else "h:mm a"
        return t.format(DateTimeFormatter.ofPattern(pattern, locale(context)))
    }

    /** Just the clock digits ("5:03", "১১:৪৭"), for tight spaces like the prayer strip. */
    fun compactTime(context: Context, t: LocalTime): String {
        val h = if (DateFormat.is24HourFormat(context)) t.hour else (if (t.hour % 12 == 0) 12 else t.hour % 12)
        return digits(context, "%d:%02d".format(Locale.ROOT, h, t.minute))
    }

    fun time(context: Context, hour: Int, minute: Int) = time(context, LocalTime.of(hour, minute))

    fun number(context: Context, n: Int): String = digits(context, n.toString())

    /** One decimal place, in the app's digits: "1.4", "১.৪". */
    fun decimal(context: Context, d: Double): String = digits(context, "%.1f".format(Locale.ROOT, d))

    /**
     * "9:00 PM - 6:30 AM". A plain hyphen, never a dash. When both ends share
     * AM/PM (or the Bangla part of day) it is said once: "5:16 - 5:46 AM",
     * "ভোর ৫:১৬ - ৫:৪৬".
     */
    fun range(context: Context, from: Instant, to: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        range(context, from.atZone(zone).toLocalTime(), to.atZone(zone).toLocalTime())

    /** A time range kept on one line (no break inside "5:45 - 6:15 AM"). */
    fun range(context: Context, a: LocalTime, b: LocalTime): String = rangeText(context, a, b).replace(' ', '\u00A0')

    private fun rangeText(context: Context, a: LocalTime, b: LocalTime): String {
        val fa = time(context, a); val fb = time(context, b)
        if (DateFormat.is24HourFormat(context)) return "$fa - $fb"
        val ca = compactTime(context, a); val cb = compactTime(context, b)
        if (isBangla(context) || isChinese(context)) {
            val pa = fa.removeSuffix(ca).trim(); val pb = fb.removeSuffix(cb).trim()
            return if (pa.isNotEmpty() && pa == pb) "$fa - $cb" else "$fa - $fb"
        }
        val sa = fa.removePrefix(ca).trim(); val sb = fb.removePrefix(cb).trim()
        return if (sa.isNotEmpty() && sa == sb) "$ca - $fb" else "$fa - $fb"
    }

    /** "6 Rajab 1448" / "৬ রজব ১৪৪৮" / "1448年赖哲卜月6日". */
    fun hijri(context: Context, h: com.emtiaj.dndscheduler.engine.HijriDate): String {
        val loc = locale(context)
        val month = com.emtiaj.dndscheduler.engine.Hijri.months(loc)[h.month - 1]
        if (isChinese(context)) return "${h.year}年${month}${h.day}日"
        return digits(context, "${h.day} $month ${h.year}")
    }

    /** "1h 30m", "45m", "2h", or "১ ঘণ্টা ৩০ মিনিট". */
    fun duration(context: Context, totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        val s = when {
            h > 0 && m > 0 -> context.getString(R.string.dur_h_m, h, m)
            h > 0 -> context.getString(R.string.dur_h, h)
            else -> context.getString(R.string.dur_m, m)
        }
        return digits(context, s)
    }

    /** Hour marks for charts: "12 AM", "6 PM" (or "00", "18" in 24-hour mode; Bangla digits in Bangla). */
    fun hourLabel(context: Context, hour: Int): String {
        val full = time(context, hour, 0)
        return full.replace(":00", "").replace(":০০", "")
    }

    /** Short countdown for tight spaces like the dial: "2:17" from an hour up, "45m" below. */
    fun countdown(context: Context, from: Instant, to: Instant): String {
        val min = ((to.toEpochMilli() - from.toEpochMilli() + 59_999) / 60_000).toInt().coerceAtLeast(1)
        return if (min >= 60) digits(context, "%d:%02d".format(min / 60, min % 60)) else duration(context, min)
    }

    fun durationBetween(context: Context, from: Instant, to: Instant): String {
        val min = ((to.toEpochMilli() - from.toEpochMilli() + 59_999) / 60_000).toInt().coerceAtLeast(1)
        return duration(context, min)
    }

    /** "Today", "Yesterday", or "Mon 14 Dec" in the app's language. */
    fun dayLabel(context: Context, day: java.time.LocalDate, today: java.time.LocalDate = java.time.LocalDate.now()): String = when (day) {
        today -> context.getString(R.string.day_today)
        today.minusDays(1) -> context.getString(R.string.day_yesterday)
        else -> formatDate(context, day, "EEEdMMM")
    }

    fun dayShort(context: Context, d: DayOfWeek): String =
        context.resources.getStringArray(R.array.days_short)[d.value - 1]

    fun dayLetter(context: Context, d: DayOfWeek): String =
        context.resources.getStringArray(R.array.days_letter)[d.value - 1]

    /** "Every day", "Weekdays", "Sun to Thu", "Mon, Wed, Fri". */
    fun daysSummary(context: Context, days: Set<DayOfWeek>): String {
        if (days.size == 7) return context.getString(R.string.days_every_day)
        if (days.isEmpty()) return context.getString(R.string.days_never)
        if (days == setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY))
            return context.getString(R.string.days_sun_thu)
        if (days == setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY))
            return context.getString(R.string.days_weekdays)
        if (days == setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)) return context.getString(R.string.days_fri_sat)
        if (days == setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) return context.getString(R.string.days_weekend)
        // Start the week on Saturday in Bangla (common in BD calendars), else Monday.
        val order = if (isBangla(context))
            listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        else DayOfWeek.entries
        return order.filter { it in days }.joinToString(", ") { dayShort(context, it) }
    }
}
