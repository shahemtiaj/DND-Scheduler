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
    private const val CYAN = 0xFF29C5F6.toInt()
    private const val GREEN = 0xFF34D399.toInt()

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

    /** One window (schedule, prayer, Quick Focus with an end): a single bar from start to end. */
    fun window(context: Context, b: NotificationCompat.Builder, start: Instant, end: Instant, now: Instant) {
        val style = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(MAX).setColor(BLUE)))
            .setProgress(progress(start, end, now))
            .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_stat_focus))
        b.setStyle(style)
        promote(context, b, end, now)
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
            .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_stat_focus))
        b.setStyle(style)
        promote(context, b, phase.endsAt, now)
    }

    private fun promote(context: Context, b: NotificationCompat.Builder, end: Instant, now: Instant) {
        b.setRequestPromotedOngoing(true)
        b.setShortCriticalText(chip(context, end, now))
        scheduleTick(context)
    }

    /** True while any live card should be on screen. */
    fun anyLive(context: Context): Boolean {
        val p = Prefs.get(context)
        val now = Instant.now()
        return p.current.quick?.until?.isAfter(now) == true ||
            p.current.timer?.phaseAt(now) != null ||
            p.liveCard.split("|").getOrNull(2)?.toLongOrNull()?.let { it > now.toEpochMilli() } == true
    }

    private fun tickIntent(context: Context) = PendingIntent.getBroadcast(
        context, 40, Intent(context, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_LIVE_TICK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** About a minute from now, only when the phone is awake anyway. Needs no exact alarm permission. */
    fun scheduleTick(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        if (!anyLive(context)) { am.cancel(tickIntent(context)); return }
        val at = System.currentTimeMillis() + 60_000
        am.setWindow(AlarmManager.RTC, at, 15_000, tickIntent(context))
    }
}
