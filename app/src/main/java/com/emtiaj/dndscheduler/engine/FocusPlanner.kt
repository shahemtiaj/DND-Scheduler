package com.emtiaj.dndscheduler.engine

import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

enum class QuietSource { SCHEDULE, QUICK, PRAYER, TIMER, CALENDAR, CHARGING, PLACE, DRIVING, SLEEP_TRACK }

/** One concrete stretch of quiet time on the timeline. */
data class QuietWindow(
    val start: Instant,
    val end: Instant,
    val mode: FocusMode,
    val source: QuietSource,
    val label: String,
    val scheduleId: Long? = null,
    val icon: String = "moon",
    val color: Int = 0,
    /** A moment inside the window worth marking, like the jamaat starting. */
    val marker: Instant? = null,
    /** 4.2: which of the five prayers this window is for (null for Tahajjud, Eid and non-prayer windows). */
    val prayer: Prayer? = null,
) {
    operator fun contains(t: Instant) = !t.isBefore(start) && t.isBefore(end)
}

/** Quick Focus that the user started by hand. [until] null means "until I turn it off". */
data class QuickFocus(val startedAt: Instant, val until: Instant?, val mode: FocusMode, val atMosque: Boolean = false)

/** 4.2 "I'm at the mosque": how long to stay quiet. Pure, so it is unit tested. */
object MosqueQuiet {
    const val AFTER_MINUTES = 10L
    const val LOOKAHEAD_MINUTES = 60L
    const val FALLBACK_MINUTES = 45L

    /**
     * Inside a prayer's quiet window: until it ends, plus 10 minutes. A prayer starting within
     * the hour: until that one ends, plus 10. Otherwise (Janazah, a talk): 45 minutes.
     */
    fun until(prayerWindows: List<QuietWindow>, now: Instant): Instant {
        prayerWindows.filter { !now.isBefore(it.start) && now.isBefore(it.end) }.maxByOrNull { it.end }
            ?.let { return it.end.plusSeconds(AFTER_MINUTES * 60) }
        prayerWindows.filter { it.start.isAfter(now) && it.start.isBefore(now.plusSeconds(LOOKAHEAD_MINUTES * 60)) }
            .minByOrNull { it.start }?.let { return it.end.plusSeconds(AFTER_MINUTES * 60) }
        return now.plusSeconds(FALLBACK_MINUTES * 60)
    }
}

/** What the phone should look like right now. */
data class FocusState(
    val mode: FocusMode,
    val until: Instant?,          // null = no planned end
    val primary: QuietWindow,     // the window that "owns" this moment (for labels)
)

/**
 * Pure planning logic. No Android here, so all of it is unit tested.
 */
object FocusPlanner {

    /** Every occurrence of [s] that overlaps [from, to). */
    fun occurrences(s: DndSchedule, zone: ZoneId, from: Instant, to: Instant): List<QuietWindow> {
        if (!s.isEnabled || s.isDeleted) return emptyList()
        val days = s.dayOfWeekSet
        if (days.isEmpty()) return emptyList()
        val out = ArrayList<QuietWindow>()
        var date = from.atZone(zone).toLocalDate().minusDays(1)
        val lastDate = to.atZone(zone).toLocalDate()
        while (!date.isAfter(lastDate)) {
            if (date.dayOfWeek in days) {
                val start = ZonedDateTime.of(date, java.time.LocalTime.of(s.startHour, s.startMinute), zone)
                val end = start.plusMinutes(s.durationMinutes.toLong())
                val si = start.toInstant()
                val ei = end.toInstant()
                val skipped = s.skipUntil > 0 && ei.toEpochMilli() <= s.skipUntil
                if (!skipped && ei.isAfter(from) && si.isBefore(to)) {
                    out += QuietWindow(si, ei, s.focusMode, QuietSource.SCHEDULE, s.name, s.id, s.icon, s.color)
                }
            }
            date = date.plusDays(1)
        }
        return out
    }

    fun allWindows(
        schedules: List<DndSchedule>,
        extra: List<QuietWindow>,
        quick: QuickFocus?,
        zone: ZoneId,
        from: Instant,
        to: Instant,
    ): List<QuietWindow> {
        val list = ArrayList<QuietWindow>()
        schedules.forEach { list += occurrences(it, zone, from, to) }
        list += extra.filter { it.end.isAfter(from) && it.start.isBefore(to) }
        if (quick != null) {
            val end = quick.until ?: Instant.MAX
            if (end.isAfter(from)) {
                list += QuietWindow(quick.startedAt, end, quick.mode, QuietSource.QUICK,
                    if (quick.atMosque) "At the mosque" else "Quick Focus", icon = if (quick.atMosque) "mosque" else "moon")
            }
        }
        return list.sortedBy { it.start }
    }

    /**
     * The state at [now]. Quick Focus always wins. Otherwise the strictest
     * overlapping window sets the mode, and the end time follows the chain of
     * windows that touch or overlap, so back-to-back schedules don't flicker.
     */
    fun stateAt(windows: List<QuietWindow>, now: Instant): FocusState? {
        val active = windows.filter { now in it }
        if (active.isEmpty()) return null
        val quick = active.firstOrNull { it.source == QuietSource.QUICK }
        if (quick != null) {
            return FocusState(quick.mode, quick.end.takeIf { it != Instant.MAX }, quick)
        }
        val mode = active.map { it.mode }.reduce(FocusMode::strictest)
        val primary = active.filter { it.mode == mode }.minBy { it.start }
        var end = active.maxOf { it.end }
        // extend through windows that start before the current end
        var changed = true
        while (changed) {
            changed = false
            for (w in windows) {
                if (w.source != QuietSource.QUICK && !w.start.isAfter(end) && w.end.isAfter(end)) {
                    end = w.end; changed = true
                }
            }
        }
        // 5.0: a mosque stay, a drive or watch sleep ends when the person leaves, stops or wakes;
        // their end time is only a safety cap, so it isn't shown as a planned end.
        val owner = windows.filter { it.end == end && !it.start.isAfter(end) }.maxByOrNull { it.start }
        return FocusState(mode, if (owner != null && owner.source in OPEN_ENDED) null else end, primary)
    }

    /** Sources whose window lasts until something happens, not until a clock time. */
    val OPEN_ENDED = setOf(QuietSource.PLACE, QuietSource.DRIVING, QuietSource.SLEEP_TRACK)

    /** The next moment after [now] where anything starts or ends. */
    fun nextTransition(windows: List<QuietWindow>, now: Instant): Instant? =
        windows.flatMap { listOf(it.start, it.end) }
            .filter { it.isAfter(now) && it != Instant.MAX }
            .minOrNull()

    /** The next window that starts after [now] (for "Next up"). */
    fun nextWindow(windows: List<QuietWindow>, now: Instant): QuietWindow? =
        windows.filter { it.start.isAfter(now) && it.source != QuietSource.QUICK }.minByOrNull { it.start }

    /** Pairs of schedules whose windows overlap within the coming week. */
    fun conflictsWith(candidate: DndSchedule, others: List<DndSchedule>, zone: ZoneId, now: Instant): List<DndSchedule> {
        val to = now.plusSeconds(8 * 86400L)
        val mine = occurrences(candidate.copy(isEnabled = true, skipUntil = 0), zone, now, to)
        return others.filter { it.id != candidate.id && it.isEnabled && !it.isDeleted }.filter { o ->
            val theirs = occurrences(o.copy(skipUntil = 0), zone, now, to)
            mine.any { a -> theirs.any { b -> a.start.isBefore(b.end) && b.start.isBefore(a.end) } }
        }
    }
}
