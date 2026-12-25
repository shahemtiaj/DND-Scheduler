package com.emtiaj.dndscheduler.engine

import android.content.Context
import androidx.core.content.edit
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.DndUsage
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/**
 * 4.2 smart suggestions: if you keep going quiet by hand around the same time, offer to
 * make it a schedule. Worked out on the phone from the app's own history; nothing leaves it.
 */
object Suggestions {
    data class Suggestion(val startMinute: Int, val endMinute: Int, val days: Int)

    private const val FILE = "v42_suggest"
    private const val LOOKBACK_DAYS = 21L
    private const val MIN_DAYS = 4
    private const val WINDOW_MIN = 30
    private const val SNOOZE_MS = 30L * 86_400_000L

    data class Session(val start: Instant, val minutes: Long)
    data class Span(val start: Int, val end: Int, val enabled: Boolean = true)

    /** Pure, unit tested. */
    fun analyze(sessions: List<Session>, schedules: List<Span>, zone: ZoneId): Suggestion? {
        val usable = sessions.filter { it.minutes in 15..12 * 60 }
        if (usable.size < MIN_DAYS) return null
        val points = usable.map { s -> val z = s.start.atZone(zone); Triple(z.hour * 60 + z.minute, z.toLocalDate(), s.minutes) }
        var best: List<Triple<Int, java.time.LocalDate, Long>> = emptyList()
        var bestDays = 0
        for (c in points) {
            val near = points.filter { circ(it.first, c.first) <= WINDOW_MIN }
            val days = near.map { it.second }.distinct().size
            if (days > bestDays) { bestDays = days; best = near }
        }
        if (bestDays < MIN_DAYS) return null
        // Median start, kept continuous across midnight by measuring from the cluster's first point.
        val ref = best.first().first
        val offsets = best.map { ((it.first - ref + 720 + 1440) % 1440) - 720 }.sorted()
        val start = round15(((ref + offsets[offsets.size / 2]) % 1440 + 1440) % 1440)
        val len = round15(best.map { it.third.toInt() }.sorted()[best.size / 2]).coerceIn(30, 12 * 60)
        if (schedules.any { it.enabled && covers(it, start) }) return null
        return Suggestion(start, start + len, bestDays)
    }

    private fun circ(a: Int, b: Int): Int { val d = abs(a - b) % 1440; return minOf(d, 1440 - d) }
    private fun round15(m: Int) = ((m + 7) / 15 * 15) % 1440
    private fun covers(s: Span, minute: Int): Boolean =
        if (s.end > s.start) minute >= s.start && minute < s.end else minute >= s.start || minute < s.end

    suspend fun find(context: Context, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): Suggestion? {
        val db = DndDatabase.get(context)
        val since = now.minusSeconds(LOOKBACK_DAYS * 86_400).toEpochMilli()
        val sessions = db.usageDao().getSince(since)
            .filter { it.kind == DndUsage.KIND_QUICK || it.kind == DndUsage.KIND_TIMER }
            .map { Session(Instant.ofEpochMilli(it.startTimeMillis), it.durationMillis / 60_000) }
        val spans = db.dndDao().getAll().filter { !it.isDeleted }.map { Span(it.startMinuteOfDay, it.endMinuteOfDay, it.isEnabled) }
        val s = analyze(sessions, spans, zone) ?: return null
        val snoozed = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong("no:${s.startMinute / 60}", 0)
        return if (now.toEpochMilli() - snoozed < SNOOZE_MS) null else s
    }

    /** Turn the suggestion into an every-day schedule. Returns its id, for Undo. */
    suspend fun accept(context: Context, s: Suggestion, name: String): Long {
        val end = s.endMinute % 1440
        val night = s.startMinute >= 19 * 60 || s.startMinute < 5 * 60
        val id = DndDatabase.get(context).dndDao().insert(
            DndSchedule(
                name = name, startHour = s.startMinute / 60, startMinute = s.startMinute % 60,
                endHour = end / 60, endMinute = end % 60, icon = if (night) "moon" else "work", color = if (night) 0 else 2,
            )
        )
        FocusEngine.reconcile(context, "schedule")
        return id
    }

    suspend fun undo(context: Context, id: Long) {
        val dao = DndDatabase.get(context).dndDao()
        dao.getById(id)?.let { dao.delete(it) }
        FocusEngine.reconcile(context, "schedule")
    }

    /** "Not now": don't offer this hour again for 30 days. */
    fun dismiss(context: Context, s: Suggestion) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putLong("no:${s.startMinute / 60}", System.currentTimeMillis()) }
}
