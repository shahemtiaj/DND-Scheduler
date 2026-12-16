package com.emtiaj.dndscheduler.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusTimer
import com.emtiaj.dndscheduler.receiver.ActionReceiver
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.Duration
import java.time.Instant

/**
 * Makes the ongoing cards "live":
 *  - a bar that fills as the quiet time passes, with the moon icon riding along it,
 *  - on Android 16, a promoted live update with a small time-left chip in the status bar,
 *  - on older phones, a normal progress bar under the countdown.
 * The bar is moved by a light, non-waking alarm about once a minute, so it costs nothing
 * while the screen is off.
 */
object Live {
    private const val MAX = 1000
    private const val BLUE = 0xFF2F6BFF.toInt()
    private const val BLUE_SOFT = 0xFF9DB8FF.toInt()
    private const val CYAN = 0xFF29C5F6.toInt()
    private const val GREEN = 0xFF34D399.toInt()
    private const val EMERALD = 0xFF10B981.toInt()
    private const val EMERALD_SOFT = 0xFF8FE3C4.toInt()
    private const val INDIGO = 0xFF6366F1.toInt()
    private const val INDIGO_SOFT = 0xFFB4B5F8.toInt()
    private const val AMBER = 0xFFF59E0B.toInt()
    private const val AMBER_SOFT = 0xFFFAD08A.toInt()
    private const val VIOLET = 0xFF8B5CF6.toInt()
    private const val VIOLET_SOFT = 0xFFC9B3FB.toInt()
    private const val GOLD = 0xFFF5B841.toInt()

    /** How far along [now] is between [start] and [end], in 0..1000. */
    fun progress(start: Instant, end: Instant, now: Instant): Int {
        val total = Duration.between(start, end).toMillis()
        if (total <= 0) return MAX
        val done = Duration.between(start, now).toMillis().coerceIn(0, total)
        return (done * MAX / total).toInt()
    }

    /** Short status bar text: "25m", "1h 5m", or the Bangla equivalent. */
    fun chip(context: Context, end: Instant, now: Instant): String {
        val mins = ((Duration.between(now, end).toMillis() + 59_999) / 60_000).coerceAtLeast(0)
        return if (mins < 60) context.getString(R.string.live_chip_min, TimeFormat.number(context, mins.toInt()))
        else context.getString(R.string.live_chip_hm, TimeFormat.number(context, (mins / 60).toInt()), TimeFormat.number(context, (mins % 60).toInt()))
    }

    /** Colours and the riding icon for each kind of quiet time. */
    private data class Look(val tracker: Int, val color: Int, val soft: Int)

    private fun look(kind: String): Look = when (kind) {
        "mosque" -> Look(R.drawable.live_track_mosque, EMERALD, EMERALD_SOFT)
        "moon" -> Look(R.drawable.live_track_moon, INDIGO, INDIGO_SOFT)
        "bolt" -> Look(R.drawable.live_track_bolt, AMBER, AMBER_SOFT)
        "event" -> Look(R.drawable.live_track_event, VIOLET, VIOLET_SOFT)
        "timer" -> Look(R.drawable.live_track_timer, BLUE, BLUE_SOFT)
        else -> Look(R.drawable.live_track_focus, BLUE, BLUE_SOFT)
    }

    /**
     * One window (schedule, prayer, Quick Focus with an end). The line runs from "quiet" to
     * "rings again" with the window's own icon riding along it. For a prayer at jamaat time
     * the line is split at the jamaat: a lighter stretch while people gather, a solid one for
     * the salah itself, and a gold dot where the jamaat starts.
     */
    fun window(context: Context, b: NotificationCompat.Builder, start: Instant, end: Instant, now: Instant, kind: String, marker: Instant?) {
        val lk = look(kind)
        val at = marker?.takeIf { it.isAfter(start) && it.isBefore(end) }?.let { progress(start, end, it) }
        val segments = if (at != null && at in 1 until MAX) listOf(
            NotificationCompat.ProgressStyle.Segment(at).setColor(lk.soft),
            NotificationCompat.ProgressStyle.Segment(MAX - at).setColor(lk.color),
        ) else listOf(NotificationCompat.ProgressStyle.Segment(MAX).setColor(lk.color))
        val style = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgressSegments(segments)
            .setProgress(progress(start, end, now))
            .setProgressTrackerIcon(IconCompat.createWithResource(context, lk.tracker))
            .setProgressStartIcon(IconCompat.createWithResource(context, R.drawable.live_start_quiet))
            .setProgressEndIcon(IconCompat.createWithResource(context, R.drawable.live_end_ring))
        if (at != null && at in 1 until MAX) style.setProgressPoints(listOf(NotificationCompat.ProgressStyle.Point(at).setColor(GOLD)))
        b.setStyle(style).setColor(lk.color)
        promote(context, b, end, now, Duration.between(start, end))
    }

    /** The focus timer: one coloured piece per round (blue work, green break) and a dot at each round. */
    fun timer(context: Context, b: NotificationCompat.Builder, timer: FocusTimer, phase: FocusTimer.Phase, now: Instant) {
        val total = Duration.between(timer.startedAt, timer.endsAt).seconds.coerceAtLeast(1)
        val segments = mutableListOf<NotificationCompat.ProgressStyle.Segment>()
        val points = mutableListOf<NotificationCompat.ProgressStyle.Point>()
        var used = 0
        for (r in 0 until timer.rounds) {
            val work = (timer.workMinutes * 60L * MAX / total).toInt()
            segments += NotificationCompat.ProgressStyle.Segment(work.coerceAtLeast(1)).setColor(BLUE)
            used += work
            if (r < timer.rounds - 1) {
                val rest = (timer.breakMinutes * 60L * MAX / total).toInt()
                if (rest > 0) segments += NotificationCompat.ProgressStyle.Segment(rest).setColor(GREEN)
                used += rest
                if (used in 1 until MAX) points += NotificationCompat.ProgressStyle.Point(used).setColor(CYAN)
            }
        }
        // Rounding leftovers go to the last piece so the bar ends exactly at the end.
        if (used < MAX && segments.isNotEmpty()) {
            val last = segments.removeAt(segments.lastIndex)
            segments += NotificationCompat.ProgressStyle.Segment(last.length + (MAX - used)).setColor(last.color)
        }
        val style = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgressSegments(segments)
            .setProgressPoints(points)
            .setProgress(progress(timer.startedAt, timer.endsAt, now))
            .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.live_track_timer))
            .setProgressStartIcon(IconCompat.createWithResource(context, R.drawable.live_start_quiet))
            .setProgressEndIcon(IconCompat.createWithResource(context, R.drawable.live_end_ring))
        b.setStyle(style)
        promote(context, b, phase.endsAt, now, Duration.between(timer.startedAt, timer.endsAt))
    }

    private fun promote(context: Context, b: NotificationCompat.Builder, end: Instant, now: Instant, length: Duration) {
        b.setRequestPromotedOngoing(true)
        b.setShortCriticalText(chip(context, end, now))
        scheduleTick(context)
    }

    /** How often the line moves: about one step in 200 of the window, between 15 s and a minute. */
    fun tickFor(length: Duration): Long = (length.toMillis() / 200).coerceIn(15_000L, 60_000L)

    /** Lengths of the live cards showing right now (empty when none). */
    private fun liveLengths(context: Context): List<Duration> {
        val p = Prefs.get(context)
        val now = Instant.now()
        val out = mutableListOf<Duration>()
        p.current.quick?.let { q -> if (q.until?.isAfter(now) == true) out += Duration.between(q.startedAt, q.until) }
        p.current.timer?.let { t -> if (t.phaseAt(now) != null) out += Duration.between(t.startedAt, t.endsAt) }
        val parts = p.liveCard.split("|")
        val s = parts.getOrNull(1)?.toLongOrNull() ?: 0; val u = parts.getOrNull(2)?.toLongOrNull() ?: 0
        if (u > now.toEpochMilli() && s > 0) out += Duration.ofMillis(u - s)
        return out
    }

    /** True while any live card should be on screen. */
    fun anyLive(context: Context): Boolean = liveLengths(context).isNotEmpty()

    private fun tickIntent(context: Context) = PendingIntent.getBroadcast(
        context, 40, Intent(context, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_LIVE_TICK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Soon (15 s to a minute, paced by the shortest card), only when the phone is awake anyway. Needs no exact alarm permission. */
    fun scheduleTick(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val lengths = liveLengths(context)
        if (lengths.isEmpty()) { am.cancel(tickIntent(context)); return }
        val every = lengths.minOf { tickFor(it) }
        am.setWindow(AlarmManager.RTC, System.currentTimeMillis() + every, every / 4, tickIntent(context))
    }
}
