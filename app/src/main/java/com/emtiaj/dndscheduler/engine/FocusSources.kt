package com.emtiaj.dndscheduler.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.emtiaj.dndscheduler.data.CalendarQuiet
import com.emtiaj.dndscheduler.data.ChargingSleep
import com.emtiaj.dndscheduler.model.FocusMode
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * A Pomodoro-style run: [rounds] blocks of [workMinutes] with [breakMinutes]
 * between them. DND is on during work blocks only.
 */
data class FocusTimer(
    val startedAt: Instant,
    val workMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val rounds: Int = 4,
    val mode: FocusMode = FocusMode.PRIORITY,
) {
    private val cycle: Long get() = (workMinutes + breakMinutes) * 60L

    val endsAt: Instant get() = startedAt.plusSeconds(cycle * (rounds - 1) + workMinutes * 60L)

    fun workBlocks(label: String): List<QuietWindow> = (0 until rounds).map { i ->
        val s = startedAt.plusSeconds(cycle * i)
        QuietWindow(s, s.plusSeconds(workMinutes * 60L), mode, QuietSource.TIMER, label, icon = "timer", color = 1)
    }

    /** Where the run stands at [now]: which round, work or break, and when that phase ends. */
    fun phaseAt(now: Instant): Phase? {
        if (now.isBefore(startedAt) || !now.isBefore(endsAt)) return null
        val sec = now.epochSecond - startedAt.epochSecond
        val round = (sec / cycle).toInt()
        val inCycle = sec % cycle
        val working = inCycle < workMinutes * 60L
        val phaseEnd = startedAt.plusSeconds(round * cycle + if (working) workMinutes * 60L else cycle)
        val phaseLen = if (working) workMinutes * 60L else breakMinutes * 60L
        return Phase(round + 1, working, phaseEnd, phaseLen)
    }

    data class Phase(val round: Int, val working: Boolean, val endsAt: Instant, val lengthSeconds: Long)
}

/** Charging at night: one window from when the phone was plugged in until the morning end time. */
object ChargingSource {

    fun window(cfg: ChargingSleep, from: Long, until: Long, label: String): QuietWindow? {
        if (!cfg.enabled || until <= 0 || from <= 0) return null
        return QuietWindow(Instant.ofEpochMilli(from), Instant.ofEpochMilli(until), cfg.mode, QuietSource.CHARGING, label, icon = "bolt", color = 2)
    }

    /** True if [now] falls inside the night window (which may cross midnight). */
    fun inWindow(cfg: ChargingSleep, now: ZonedDateTime): Boolean {
        val m = now.hour * 60 + now.minute
        return if (cfg.startMinute <= cfg.endMinute) m in cfg.startMinute until cfg.endMinute
        else m >= cfg.startMinute || m < cfg.endMinute
    }

    /** The next end time after [now]. */
    fun endAfter(cfg: ChargingSleep, now: ZonedDateTime): ZonedDateTime {
        var end = now.with(LocalTime.of(cfg.endMinute / 60, cfg.endMinute % 60)).withSecond(0).withNano(0)
        if (!end.isAfter(now)) end = end.plusDays(1)
        return end
    }

    /** The next start time at or after [now]. */
    fun startAfter(cfg: ChargingSleep, now: ZonedDateTime): ZonedDateTime {
        var s = now.with(LocalTime.of(cfg.startMinute / 60, cfg.startMinute % 60)).withSecond(0).withNano(0)
        if (s.isBefore(now)) s = s.plusDays(1)
        return s
    }
}

/** Calendar events as quiet windows. Read-only, and only with the user's permission. */
object CalendarSource {

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun windows(context: Context, cfg: CalendarQuiet, from: Instant, to: Instant, untitled: String): List<QuietWindow> {
        if (!cfg.enabled || !hasPermission(context)) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, from.toEpochMilli())
            android.content.ContentUris.appendId(it, to.toEpochMilli())
        }.build()
        val proj = arrayOf(
            CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.TITLE,
            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.AVAILABILITY, CalendarContract.Instances.STATUS,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS,
        )
        val out = ArrayList<QuietWindow>()
        try {
            context.contentResolver.query(uri, proj, null, null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext()) {
                    val begin = c.getLong(0); val end = c.getLong(1)
                    val allDay = c.getInt(3) == 1
                    val busy = c.getInt(4) == CalendarContract.Events.AVAILABILITY_BUSY
                    val cancelled = c.getInt(5) == CalendarContract.Events.STATUS_CANCELED
                    val declined = c.getInt(6) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                    if (allDay || cancelled || declined || end <= begin) continue
                    if (cfg.busyOnly && !busy) continue
                    if (end - begin > 12 * 3_600_000L) continue // multi-day blocks are not meetings
                    val title = c.getString(2)?.takeIf { it.isNotBlank() } ?: untitled
                    out += QuietWindow(Instant.ofEpochMilli(begin), Instant.ofEpochMilli(end), cfg.mode, QuietSource.CALENDAR, title, icon = "event", color = 3)
                }
            }
        } catch (e: Exception) {
            Log.w("CalendarSource", "Calendar read failed", e)
        }
        return out
    }
}

/** Removes everything a vacation pause covers. Quick Focus and the focus timer stay, since you start those yourself. */
fun List<QuietWindow>.withoutVacation(until: Long, keepPrayer: Boolean): List<QuietWindow> {
    if (until <= 0) return this
    val end = Instant.ofEpochMilli(until)
    return filter { w ->
        when (w.source) {
            QuietSource.QUICK, QuietSource.TIMER -> true
            QuietSource.PRAYER -> keepPrayer || !w.start.isBefore(end)
            else -> !w.start.isBefore(end)
        }
    }
}

internal fun zoneNow(now: Instant): ZonedDateTime = now.atZone(ZoneId.systemDefault())
