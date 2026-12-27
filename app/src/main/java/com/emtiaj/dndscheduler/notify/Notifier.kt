package com.emtiaj.dndscheduler.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusState
import com.emtiaj.dndscheduler.engine.QuickFocus
import com.emtiaj.dndscheduler.receiver.ActionReceiver
import com.emtiaj.dndscheduler.ui.util.TimeFormat

object Notifier {
    const val CHANNEL_STATUS = "focus_status"
    const val CHANNEL_QUICK = "quick_focus"
    const val CHANNEL_REMINDER = "reminders"
    const val CHANNEL_TIMER = "focus_timer"
    private const val ID_TRANSITION = 10
    private const val ID_QUICK = 11
    private const val ID_REMINDER = 12
    private const val ID_TIMER = 13
    // 14 is the weekly summary (WeeklySummary.ID).
    const val ID_TRAVEL = 18
    const val ID_CHECKIN = 15
    private const val ID_NOTICE_BASE = 20
    private const val ID_MILESTONE = 16
    private const val ID_MISSED = 17
    private const val ID_SLEEP = 19

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_STATUS, context.getString(R.string.channel_status), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_status_desc)
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_QUICK, context.getString(R.string.channel_quick), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_quick_desc)
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER, context.getString(R.string.channel_reminder), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_reminder_desc)
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TIMER, context.getString(R.string.focus_timer), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_timer_desc)
                setShowBadge(false)
            }
        )
        // v1.0 had a foreground-service channel; it isn't used any more.
        nm.notificationChannels.filter { it.id !in setOf(CHANNEL_STATUS, CHANNEL_QUICK, CHANNEL_REMINDER, CHANNEL_TIMER) }.forEach {
            nm.deleteNotificationChannel(it.id)
        }
    }

    private fun canPost(context: Context) =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(context: Context, action: String, code: Int, extra: Long = 0) = PendingIntent.getBroadcast(
        context, code, Intent(context, ActionReceiver::class.java).setAction(action).putExtra(ActionReceiver.EXTRA_AT, extra),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** 4.2: the phone is in a new time zone; offer prayer times for a city there. */
    fun travel(context: Context, city: com.emtiaj.dndscheduler.engine.City) {
        if (!canPost(context)) return
        val name = com.emtiaj.dndscheduler.ui.salah.placeName(context, city)
        val switch = PendingIntent.getBroadcast(
            context, 30, Intent(context, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_TRAVEL_SWITCH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val keep = PendingIntent.getBroadcast(
            context, 31, Intent(context, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_TRAVEL_KEEP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(R.string.travel_title))
            .setContentText(context.getString(R.string.travel_text, name))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.travel_text, name)))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .setColor(0xFF0F8A5F.toInt())
            .addAction(0, context.getString(R.string.travel_switch_short, name), switch)
            .addAction(0, context.getString(R.string.travel_keep), keep)
        try { NotificationManagerCompat.from(context).notify(ID_TRAVEL, b.build()) } catch (_: SecurityException) {}
    }

    /** 4.2: "Did you pray Asr?" with Prayed / Missed, once the prayer's quiet time ends. */
    fun checkIn(context: Context, r: com.emtiaj.dndscheduler.engine.Reminder, zone: java.time.ZoneId) {
        val p = r.window.prayer ?: return
        if (!canPost(context)) return
        val day = r.window.start.atZone(zone).toLocalDate()
        if (com.emtiaj.dndscheduler.engine.PrayerTracker.day(context, day)[p.ordinal] != com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.NONE) return
        fun act(action: String, code: Int) = PendingIntent.getBroadcast(
            context, code, Intent(context, ActionReceiver::class.java).setAction(action)
                .putExtra(ActionReceiver.EXTRA_DAY, day.toEpochDay()).putExtra(ActionReceiver.EXTRA_PRAYER, p.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val streak = com.emtiaj.dndscheduler.engine.PrayerTracker.stats(context, day).streak
        val b = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(R.string.checkin_title, r.window.label))
            .setContentText(if (streak > 0) context.getString(R.string.checkin_streak, com.emtiaj.dndscheduler.ui.util.TimeFormat.number(context, streak)) else context.getString(R.string.checkin_text))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .setSilent(true)
            .setColor(0xFF0F8A5F.toInt())
            .setTimeoutAfter(6 * 3_600_000L)
            .addAction(0, context.getString(R.string.checkin_prayed), act(ActionReceiver.ACTION_PRAYED, 40 + p.ordinal))
            .addAction(0, context.getString(R.string.checkin_missed), act(ActionReceiver.ACTION_MISSED, 50 + p.ordinal))
        try { NotificationManagerCompat.from(context).notify(ID_CHECKIN, b.build()) } catch (_: SecurityException) {}
    }

    /** 5.0: calendar reminders: a fasting day tomorrow, Surah Al-Kahf, Jumu'ah soon, a special night. */
    fun notice(context: Context, n: com.emtiaj.dndscheduler.engine.IslamicCalendar.Notice) {
        if (!canPost(context)) return
        val ev = n.event?.let { com.emtiaj.dndscheduler.engine.FocusEngine.eventName(context, it) } ?: ""
        val (title, text) = when (n.kind) {
            com.emtiaj.dndscheduler.engine.IslamicCalendar.NoticeKind.FAST_EVE -> context.getString(R.string.notice_fast_title, ev) to context.getString(R.string.notice_fast_text)
            com.emtiaj.dndscheduler.engine.IslamicCalendar.NoticeKind.KAHF -> context.getString(R.string.notice_kahf_title) to context.getString(R.string.notice_kahf_text)
            com.emtiaj.dndscheduler.engine.IslamicCalendar.NoticeKind.JUMUAH_PREP -> context.getString(R.string.notice_jumuah_title) to context.getString(R.string.notice_jumuah_text)
            com.emtiaj.dndscheduler.engine.IslamicCalendar.NoticeKind.NIGHT_EVE -> context.getString(R.string.notice_night_title, ev) to context.getString(R.string.notice_night_text)
        }
        val b = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context)).setAutoCancel(true)
            .setColor(0xFF0F8A5F.toInt())
            .setTimeoutAfter(10 * 3_600_000L)
        try { NotificationManagerCompat.from(context).notify(ID_NOTICE_BASE + n.kind.ordinal, b.build()) } catch (_: SecurityException) {}
    }

    /** 5.0: a tracker milestone. Tapping opens the Salah tab, where the share card waits. */
    fun milestone(context: Context, m: Int) {
        if (!canPost(context)) return
        val title = if (m == com.emtiaj.dndscheduler.engine.Milestones.QAZA_CLEAR) context.getString(R.string.ms_qaza_title)
            else context.getString(R.string.ms_streak_title, TimeFormat.number(context, m))
        val text = context.getString(if (m == com.emtiaj.dndscheduler.engine.Milestones.QAZA_CLEAR) R.string.ms_qaza_text else R.string.ms_streak_text)
        val open = PendingIntent.getActivity(context, 60,
            Intent(context, com.emtiaj.dndscheduler.MainActivity::class.java).putExtra(com.emtiaj.dndscheduler.MainActivity.EXTRA_ROUTE, com.emtiaj.dndscheduler.Routes.PRAYER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true)
            .setColor(0xFFF5A524.toInt())
        try { NotificationManagerCompat.from(context).notify(ID_MILESTONE, b.build()) } catch (_: SecurityException) {}
    }

    /** 5.0: "While you were quiet: 2 calls, 14 messages". */
    fun missedSummary(context: Context, t: com.emtiaj.dndscheduler.engine.SmartAuto.Tally) {
        if (!canPost(context)) return
        val pm = context.packageManager
        val parts = buildList {
            if (t.calls > 0) add(context.resources.getQuantityString(R.plurals.missed_calls, t.calls, TimeFormat.number(context, t.calls)))
            if (t.messages > 0) add(context.resources.getQuantityString(R.plurals.missed_messages, t.messages, TimeFormat.number(context, t.messages)))
            if (t.other > 0) add(context.resources.getQuantityString(R.plurals.missed_other, t.other, TimeFormat.number(context, t.other)))
        }
        val apps = t.apps.entries.sortedByDescending { it.value }.take(4).joinToString(", ") { (pkg, n) ->
            val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg.substringAfterLast('.'))
            "$label " + TimeFormat.number(context, n)
        }
        val b = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(R.string.missed_title))
            .setContentText(parts.joinToString(" · "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(parts.joinToString(" · ") + "\n" + apps))
            .setContentIntent(openApp(context)).setAutoCancel(true)
            .setColor(0xFF2F6BFF.toInt())
        try { NotificationManagerCompat.from(context).notify(ID_MISSED, b.build()) } catch (_: SecurityException) {}
    }

    /** "You slept 7 h 40 m" once the watch's night arrives in the morning (opt-in). */
    fun sleepSummary(context: Context, n: com.emtiaj.dndscheduler.engine.WatchSleep.Night) {
        if (!canPost(context)) return
        val zone = java.time.ZoneId.systemDefault()
        val mins = java.time.Duration.between(n.start, n.end).toMinutes().toInt()
        val b = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(R.string.sleep_summary_title, TimeFormat.duration(context, mins)))
            .setContentText(context.getString(R.string.sleep_summary_text,
                TimeFormat.time(context, n.start.atZone(zone).toLocalTime()), TimeFormat.time(context, n.end.atZone(zone).toLocalTime())))
            .setContentIntent(openApp(context)).setAutoCancel(true).setSilent(true)
            .setColor(0xFF6366F1.toInt())
        try { NotificationManagerCompat.from(context).notify(ID_SLEEP, b.build()) } catch (_: SecurityException) {}
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)

    /** Heads-up before a prayer silence, or the bedtime nudge. */
    fun reminder(context: Context, r: com.emtiaj.dndscheduler.engine.Reminder) {
        if (!canPost(context)) return
        val w = r.window
        val start = TimeFormat.time(context, w.start)
        val b = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .setColor(0xFF2F6BFF.toInt())
            .setTimeoutAfter(w.start.toEpochMilli() - System.currentTimeMillis() + 60_000)
        when (r.kind) {
            com.emtiaj.dndscheduler.engine.Reminder.Kind.PRAYER_HEADS_UP -> b
                // 5.0: a live countdown to the silence, on the lock screen and (Android 16) as a status chip.
                .setWhen(w.start.toEpochMilli()).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(true)
                .setOngoing(true).setOnlyAlertOnce(true)
                .setRequestPromotedOngoing(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setColor(0xFF0F8A5F.toInt())
                .setContentTitle(context.getString(R.string.headsup_title, w.label))
                .setContentText(context.getString(R.string.headsup_text, start, TimeFormat.time(context, w.end)))
                .addAction(0, context.getString(R.string.action_skip_this), action(context, ActionReceiver.ACTION_SKIP_WINDOW, 24, w.end.toEpochMilli()))
            com.emtiaj.dndscheduler.engine.Reminder.Kind.PRAYER_CHECKIN -> return
            com.emtiaj.dndscheduler.engine.Reminder.Kind.WIND_DOWN -> b
                .setContentTitle(context.getString(R.string.winddown_title))
                .setContentText(context.getString(R.string.winddown_text, w.label, start))
                .addAction(0, context.getString(R.string.action_start_now), action(context, ActionReceiver.ACTION_START_EARLY, 25, w.end.toEpochMilli()))
        }
        try { NotificationManagerCompat.from(context).notify(ID_REMINDER, b.build()) } catch (_: SecurityException) {}
    }

    /** Ongoing card for the focus timer: which round, work or break, and a countdown. */
    fun updateTimer(context: Context, timer: com.emtiaj.dndscheduler.engine.FocusTimer?, now: java.time.Instant) {
        val nm = NotificationManagerCompat.from(context)
        val phase = timer?.phaseAt(now)
        if (timer == null || phase == null || !canPost(context)) { nm.cancel(ID_TIMER); return }
        val title = context.getString(
            if (phase.working) R.string.timer_focus_round else R.string.timer_break_round,
            TimeFormat.number(context, phase.round), TimeFormat.number(context, timer.rounds),
        )
        val b = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(context.getString(if (phase.working) R.string.timer_focus_text else R.string.timer_break_text, TimeFormat.time(context, phase.endsAt)))
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setColor(0xFF2F6BFF.toInt())
            .setWhen(phase.endsAt.toEpochMilli())
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setShowWhen(true)
            .addAction(0, context.getString(R.string.action_stop), action(context, ActionReceiver.ACTION_TIMER_STOP, 26))
        Live.timer(context, b, timer, phase, now)
        try { nm.notify(ID_TIMER, b.build()) } catch (_: SecurityException) {}
    }

    /** Silent heads-up when a schedule or prayer window starts or ends. */
    fun onTransition(context: Context, state: FocusState?, wasActive: Boolean) {
        if (!canPost(context) || !Prefs.get(context).current.notifyTransitions) return
        val nm = NotificationManagerCompat.from(context)
        if (state == null) {
            Prefs.get(context).liveCard = ""
            if (!wasActive) { nm.cancel(ID_TRANSITION); return }
            val n = NotificationCompat.Builder(context, CHANNEL_STATUS)
                .setSmallIcon(R.drawable.ic_stat_focus)
                .setContentTitle(context.getString(R.string.notif_ended_title))
                .setContentText(context.getString(R.string.notif_ended_text))
                .setContentIntent(openApp(context))
                .setAutoCancel(true)
                .setTimeoutAfter(10 * 60_000L)
                .setSilent(true)
                .build()
            try { nm.notify(ID_TRANSITION, n) } catch (_: SecurityException) {}
            return
        }
        val src = state.primary.source
        if (src == com.emtiaj.dndscheduler.engine.QuietSource.QUICK || src == com.emtiaj.dndscheduler.engine.QuietSource.TIMER) {
            // Those two have their own live cards.
            Prefs.get(context).liveCard = ""
            nm.cancel(ID_TRANSITION); return
        }
        Prefs.get(context).liveCard = listOf(
            state.primary.label.replace("|", " "),
            state.primary.start.toEpochMilli(),
            state.until?.toEpochMilli() ?: 0L,
            if (src == com.emtiaj.dndscheduler.engine.QuietSource.PRAYER) "mosque" else state.primary.icon,
            state.primary.marker?.toEpochMilli() ?: 0L,
            src.name,
        ).joinToString("|")
        postWindowCard(context, java.time.Instant.now())
    }

    /**
     * The schedule or prayer card. While the window runs it is a live card: a countdown,
     * a bar that fills as time passes and, on Android 16, a chip in the status bar.
     */
    fun postWindowCard(context: Context, now: java.time.Instant) {
        val nm = NotificationManagerCompat.from(context)
        val parts = Prefs.get(context).liveCard.split("|")
        if (parts.size < 3 || !canPost(context) || !Prefs.get(context).current.notifyTransitions) { nm.cancel(ID_TRANSITION); return }
        val kind = parts.getOrNull(3) ?: ""
        val marker = parts.getOrNull(4)?.toLongOrNull()?.takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it) }
        val start = java.time.Instant.ofEpochMilli(parts[1].toLongOrNull() ?: 0)
        val until = parts[2].toLongOrNull()?.takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it) }
        if (until != null && !now.isBefore(until)) { nm.cancel(ID_TRANSITION); return }
        val b = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(R.string.notif_started_title, parts[0]))
            .setContentText(until?.let { context.getString(R.string.notif_until, TimeFormat.time(context, it)) }
                ?: parts.getOrNull(5)?.let { n -> runCatching { com.emtiaj.dndscheduler.engine.QuietSource.valueOf(n) }.getOrNull() }
                    ?.takeIf { it in com.emtiaj.dndscheduler.engine.FocusPlanner.OPEN_ENDED }
                    ?.let { com.emtiaj.dndscheduler.engine.FocusEngine.noEndText(context, it) }
                ?: context.getString(R.string.notif_no_end))
            .setContentIntent(openApp(context))
            .addAction(0, context.getString(R.string.action_turn_off_now), action(context, ActionReceiver.ACTION_END, 21))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setColor(0xFF2F6BFF.toInt())
        if (until != null) {
            // A long khutbah or a late jamaat: ten more minutes for this window only.
            b.addAction(0, context.getString(R.string.action_plus_10), action(context, ActionReceiver.ACTION_PLUS_TEN, 27))
            b.setWhen(until.toEpochMilli()).setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true)
                .setTimeoutAfter(until.toEpochMilli() - System.currentTimeMillis() + 5_000)
            Live.window(context, b, start, until, now, kind, marker)
            if (marker != null) b.setSubText(context.getString(R.string.live_jamaat_x, TimeFormat.time(context, marker)))
        }
        try { nm.notify(ID_TRANSITION, b.build()) } catch (_: SecurityException) {}
    }

    /** Re-draws every live card so the bars keep moving. Called about once a minute while one is showing. */
    fun refreshLive(context: Context) {
        val prefs = Prefs.get(context)
        val now = java.time.Instant.now()
        updateQuickFocus(context, prefs.current.quick)
        updateTimer(context, prefs.current.timer, now)
        if (prefs.liveCard.isNotEmpty()) postWindowCard(context, now)
        Live.scheduleTick(context)
    }

    /** Ongoing card with a live countdown while Quick Focus runs. */
    fun updateQuickFocus(context: Context, quick: QuickFocus?) {
        val nm = NotificationManagerCompat.from(context)
        if (quick == null || !canPost(context)) { nm.cancel(ID_QUICK); return }
        val b = NotificationCompat.Builder(context, CHANNEL_QUICK)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(if (quick.atMosque) R.string.at_mosque else R.string.quick_focus_on))
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setColor(0xFF2F6BFF.toInt())
            .addAction(0, context.getString(R.string.action_end), action(context, ActionReceiver.ACTION_END, 22))
        if (quick.until != null) {
            b.setContentText(context.getString(R.string.notif_until, TimeFormat.time(context, quick.until)))
                .setWhen(quick.until.toEpochMilli())
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .addAction(0, context.getString(R.string.action_plus_15), action(context, ActionReceiver.ACTION_EXTEND, 23))
                .setTimeoutAfter(quick.until.toEpochMilli() - System.currentTimeMillis() + 5_000)
            Live.window(context, b, quick.startedAt, quick.until, java.time.Instant.now(), "quick", null)
        } else {
            b.setContentText(context.getString(R.string.notif_no_end))
        }
        try { nm.notify(ID_QUICK, b.build()) } catch (_: SecurityException) {}
    }
}
