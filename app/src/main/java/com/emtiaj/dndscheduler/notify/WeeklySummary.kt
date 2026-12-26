package com.emtiaj.dndscheduler.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.DndController
import com.emtiaj.dndscheduler.engine.ReliabilityLog
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

/** One short note on Friday afternoon: prayers kept quiet, focus time, and whether everything ran on time. */
object WeeklySummary {
    private const val ID = 14

    data class Week(val prayers: Int, val focusMinutes: Int, val onTime: Int, val planned: Int)

    /** Called by the safety net; posts at most once each Friday, after Jumu'ah. */
    suspend fun maybePost(context: Context, now: LocalDateTime = LocalDateTime.now(ZoneId.systemDefault())) {
        val prefs = Prefs.get(context)
        if (!prefs.current.weeklySummary || !DndController.canPostNotifications(context)) return
        if (now.dayOfWeek != DayOfWeek.FRIDAY || now.hour !in 15..21) return
        val today = now.toLocalDate().toEpochDay()
        if (prefs.lastWeeklyDay == today) return
        val week = load(context)
        prefs.lastWeeklyDay = today
        if (week.prayers == 0 && week.focusMinutes < 30) return
        post(context, week)
    }

    suspend fun load(context: Context): Week {
        val since = System.currentTimeMillis() - 7 * 86_400_000L
        val usage = DndDatabase.get(context).usageDao().getSince(since)
        val prayers = usage.count { it.kind == DndUsage.KIND_PRAYER || it.kind == DndUsage.KIND_PLACE }
        val focus = usage.filter { it.kind !in setOf(DndUsage.KIND_PRAYER, DndUsage.KIND_CHARGING, DndUsage.KIND_PLACE, DndUsage.KIND_DRIVING, DndUsage.KIND_SLEEP_WATCH) }
            .sumOf { it.durationMillis } / 60_000
        val (onTime, planned) = ReliabilityLog.score(ReliabilityLog(context).recent(7))
        return Week(prayers, focus.toInt(), onTime, planned)
    }

    fun text(context: Context, w: Week): String {
        val parts = ArrayList<String>()
        if (w.prayers > 0) parts += context.resources.getQuantityString(R.plurals.weekly_prayers, w.prayers, TimeFormat.number(context, w.prayers))
        if (w.focusMinutes >= 30) parts += context.getString(R.string.weekly_focus, TimeFormat.duration(context, w.focusMinutes))
        if (w.planned > 0) {
            val late = w.planned - w.onTime
            parts += if (late == 0) context.getString(R.string.weekly_all_on_time)
            else context.resources.getQuantityString(R.plurals.weekly_late, late, TimeFormat.number(context, late))
        }
        return parts.joinToString(" · ")
    }

    private fun post(context: Context, w: Week) {
        val open = PendingIntent.getActivity(
            context, 30, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = text(context, w)
        val n = NotificationCompat.Builder(context, Notifier.CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(R.string.weekly_notif_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setSilent(true)
            .setColor(0xFF12A150.toInt())
            .build()
        try { NotificationManagerCompat.from(context).notify(ID, n) } catch (_: SecurityException) {}
    }
}
