package com.emtiaj.dndscheduler.engine

import android.content.Context
import androidx.core.content.edit
import com.emtiaj.dndscheduler.model.FocusMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * 5.0 Islamic calendar: the year's important days and nights, an optional quiet night for
 * ibadah, and gentle reminders (fasting days the evening before, Surah Al-Kahf on Friday).
 */
object IslamicCalendar {
    enum class Kind { NEW_YEAR, ASHURA, SHAB_E_MIRAJ, SHAB_E_BARAT, RAMADAN_START, QADR_NIGHT, EID_FITR, ARAFAH, EID_ADHA, WHITE_DAY }

    /** [night] = the special night is the evening before this day (Islamic days start at maghrib). */
    data class Event(val date: LocalDate, val kind: Kind, val night: Boolean = false, val fasting: Boolean = false) {
        val isMajor get() = kind != Kind.WHITE_DAY

        /** The calendar day on which this event actually occurs or begins (the evening before for special nights). */
        val occursOn: LocalDate get() = if (night) date.minusDays(1) else date
    }

    data class Settings(
        val nightQuiet: Boolean = false,
        val fastingReminders: Boolean = true,
        val whiteDays: Boolean = false,
        val kahf: Boolean = true,
        val jumuahPrep: Boolean = true,
    )

    private const val FILE = "v50_islamic"
    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun settings(c: Context) = sp(c).let {
        Settings(it.getBoolean("night", false), it.getBoolean("fast", true), it.getBoolean("white", false), it.getBoolean("kahf", true), it.getBoolean("jprep", true))
    }

    fun setSettings(c: Context, s: Settings) = sp(c).edit {
        putBoolean("night", s.nightQuiet); putBoolean("fast", s.fastingReminders); putBoolean("white", s.whiteDays)
        putBoolean("kahf", s.kahf); putBoolean("jprep", s.jumuahPrep)
    }

    /** What falls on [date] by the Hijri calendar (with the user's moon-sighting adjustment). Pure. */
    fun on(cfg: PrayerConfig, date: LocalDate): List<Event> {
        val h = cfg.hijri(date)
        val out = ArrayList<Event>()
        fun e(k: Kind, night: Boolean = false, fast: Boolean = false) { out += Event(date, k, night, fast) }
        when {
            h.month == 1 && h.day == 1 -> e(Kind.NEW_YEAR)
            h.month == 1 && h.day == 10 -> e(Kind.ASHURA, fast = true)
            h.month == 7 && h.day == 27 -> e(Kind.SHAB_E_MIRAJ, night = true)
            h.month == 8 && h.day == 15 -> e(Kind.SHAB_E_BARAT, night = true)
            h.month == 9 && h.day == 1 -> e(Kind.RAMADAN_START)
            h.month == 9 && h.day in listOf(21, 23, 25, 27, 29) -> e(Kind.QADR_NIGHT, night = true)
            h.month == 10 && h.day == 1 -> e(Kind.EID_FITR)
            h.month == 12 && h.day == 9 -> e(Kind.ARAFAH, fast = true)
            h.month == 12 && h.day == 10 -> e(Kind.EID_ADHA)
        }
        // The white days (13–15) are sunnah fasts, except in Ramadan (already fasting) and 13 Dhul Hijjah (days of Tashreeq).
        if (h.day in 13..15 && h.month != 9 && !(h.month == 12 && h.day == 13)) e(Kind.WHITE_DAY, fast = true)
        return out
    }

    fun between(cfg: PrayerConfig, from: LocalDate, days: Int): List<Event> =
        (0 until days).flatMap { on(cfg, from.plusDays(it.toLong())) }

    /** The next big days, for the calendar screen and the card. */
    fun upcoming(cfg: PrayerConfig, today: LocalDate, count: Int = 8): List<Event> {
        val endExclusive = today.plusDays(400)
        return between(cfg, today, 401)
            .filter { it.isMajor && !it.occursOn.isBefore(today) && it.occursOn.isBefore(endExclusive) }
            .take(count)
    }

    /**
     * Quiet for ibadah on the special nights: from the end of Isha's quiet time (or 9 pm)
     * until Fajr's adhan. Pure, unit tested.
     */
    fun nightWindows(cfg: PrayerConfig, s: Settings, from: Instant, to: Instant, label: (Kind) -> String): List<QuietWindow> {
        if (!s.nightQuiet) return emptyList()
        val zone = cfg.zone
        val out = ArrayList<QuietWindow>()
        var d = from.atZone(zone).toLocalDate().minusDays(1)
        val last = to.atZone(zone).toLocalDate().plusDays(1)
        while (!d.isAfter(last)) {
            on(cfg, d.plusDays(1)).firstOrNull { it.night }?.let { ev ->
                val evening = d
                val isha = PrayerSilence.times(cfg.copy(enabled = true), evening).times[Prayer.ISHA]
                val startT = maxOf(isha?.plusMinutes(cfg.durationMinutes.toLong() + 30) ?: LocalTime.of(21, 0), LocalTime.of(20, 30))
                val fajr = PrayerSilence.times(cfg.copy(enabled = true), evening.plusDays(1)).times[Prayer.FAJR] ?: LocalTime.of(5, 0)
                val start = ZonedDateTime.of(evening, startT, zone).toInstant()
                val end = ZonedDateTime.of(evening.plusDays(1), fajr, zone).toInstant()
                if (end.isAfter(from) && start.isBefore(to) && end.isAfter(start)) {
                    out += QuietWindow(start, end, FocusMode.PRIORITY, QuietSource.PRAYER, label(ev.kind), icon = "mosque", color = 5)
                }
            }
            d = d.plusDays(1)
        }
        return out
    }

    // ---- reminders ----

    enum class NoticeKind { FAST_EVE, KAHF, JUMUAH_PREP, NIGHT_EVE }
    data class Notice(val at: Instant, val key: String, val kind: NoticeKind, val event: Kind?)

    /** Pure, unit tested. Reminders in the next two days. */
    fun notices(cfg: PrayerConfig, s: Settings, now: Instant, jumuahAt: (LocalDate) -> Instant?): List<Notice> {
        val zone = cfg.zone
        val today = now.atZone(zone).toLocalDate()
        val out = ArrayList<Notice>()
        for (i in 0..2) {
            val d = today.plusDays(i.toLong())
            for (ev in on(cfg, d)) {
                val eve = ZonedDateTime.of(d.minusDays(1), LocalTime.of(20, 30), zone).toInstant()
                if (ev.fasting && s.fastingReminders && (ev.kind != Kind.WHITE_DAY || s.whiteDays)) out += Notice(eve, "fast:$d:${ev.kind}", NoticeKind.FAST_EVE, ev.kind)
                if (ev.night && s.nightQuiet) out += Notice(ZonedDateTime.of(d.minusDays(1), LocalTime.of(17, 0), zone).toInstant(), "night:$d", NoticeKind.NIGHT_EVE, ev.kind)
            }
            if (d.dayOfWeek == DayOfWeek.FRIDAY) {
                if (s.kahf) out += Notice(ZonedDateTime.of(d, LocalTime.of(8, 30), zone).toInstant(), "kahf:$d", NoticeKind.KAHF, null)
                if (s.jumuahPrep) jumuahAt(d)?.let { out += Notice(it.minusSeconds(75 * 60), "jprep:$d", NoticeKind.JUMUAH_PREP, null) }
            }
        }
        return out.sortedBy { it.at }
    }

    private const val GRACE = 45 * 60L

    fun due(list: List<Notice>, now: Instant): List<Notice> = list.filter { !it.at.isAfter(now) && it.at.plusSeconds(GRACE).isAfter(now) }

    fun wasShown(c: Context, key: String) = sp(c).getStringSet("shown", emptySet())!!.contains(key)
    fun markShown(c: Context, key: String) = sp(c).edit {
        putStringSet("shown", (sp(c).getStringSet("shown", emptySet())!!.toList().takeLast(30) + key).toSet())
    }
}
