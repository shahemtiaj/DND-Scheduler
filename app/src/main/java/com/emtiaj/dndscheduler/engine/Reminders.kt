package com.emtiaj.dndscheduler.engine

import android.content.Context
import com.emtiaj.dndscheduler.data.AppSettings
import com.emtiaj.dndscheduler.data.DndDatabase
import java.time.Instant

/** A one-off nudge before something starts. */
data class Reminder(val at: Instant, val key: String, val kind: Kind, val window: QuietWindow) {
    enum class Kind { PRAYER_HEADS_UP, WIND_DOWN }
}

object Reminders {
    /** How late a reminder may still be shown (the alarm can be a little late on some phones). */
    private const val GRACE_SECONDS = 120L

    suspend fun upcoming(context: Context, s: AppSettings, windows: List<QuietWindow>, now: Instant): List<Reminder> {
        val bedtimeId = if (s.windDown.enabled) bedtimeScheduleId(context, s) else null
        return plan(s, windows, now, bedtimeId)
    }

    /** Pure part, unit tested. */
    fun plan(s: AppSettings, windows: List<QuietWindow>, now: Instant, bedtimeId: Long?): List<Reminder> {
        val out = ArrayList<Reminder>()
        val horizon = now.plusSeconds(2 * 86_400L)
        for (w in windows) {
            if (!w.start.isAfter(now) || w.start.isAfter(horizon)) continue
            if (w.source == QuietSource.PRAYER && s.prayer.headsUp && s.prayer.enabled) {
                out += Reminder(w.start.minusSeconds(PrayerConfig.HEADS_UP_MINUTES * 60), "pray:${w.start.epochSecond}", Reminder.Kind.PRAYER_HEADS_UP, w)
            }
            if (w.source == QuietSource.SCHEDULE && bedtimeId != null && w.scheduleId == bedtimeId) {
                out += Reminder(w.start.minusSeconds(s.windDown.minutes * 60L), "wind:${w.start.epochSecond}", Reminder.Kind.WIND_DOWN, w)
            }
        }
        return out.sortedBy { it.at }
    }

    /** The reminder that should show right now, if any. */
    fun due(list: List<Reminder>, now: Instant): Reminder? =
        list.lastOrNull { !it.at.isAfter(now) && it.at.plusSeconds(GRACE_SECONDS).isAfter(now) && it.window.start.isAfter(now) }

    /** The schedule picked for wind-down, or the first one that looks like sleep. */
    suspend fun bedtimeScheduleId(context: Context, s: AppSettings): Long? {
        val all = DndDatabase.get(context).dndDao().getAll().filter { it.isEnabled && !it.isDeleted }
        if (s.windDown.scheduleId > 0) return all.firstOrNull { it.id == s.windDown.scheduleId }?.id
        return all.firstOrNull { it.icon == "moon" && (it.startHour >= 19 || it.startHour <= 2) }?.id
    }
}
