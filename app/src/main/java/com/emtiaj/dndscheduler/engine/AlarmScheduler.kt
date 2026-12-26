package com.emtiaj.dndscheduler.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.getSystemService
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.receiver.DndReceiver
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Wakes the engine on time.
 *
 * - The next start or end uses a clock-style alarm ([AlarmManager.setAlarmClock]). Android
 *   never postpones those, and takes the phone out of deep sleep just before.
 * - The two changes after it get ordinary exact alarms as a backup, so one lost alarm
 *   can't break the chain.
 * - Heads-up reminders, live-card updates and the one-minute check use separate alarms,
 *   so they can never push a start back (3.0 shared one alarm for all of them).
 * - A WorkManager job every 15 minutes is the last safety net.
 */
object AlarmScheduler {
    private const val REQ_CHANGE = 4100     // 4100, 4101, 4102: the next three changes
    private const val REQ_CHECK = 4110
    private const val REQ_SOFT = 4120
    private const val REQ_SHOW = 4199
    const val KIND_CHANGE = "alarm"
    const val KIND_CHECK = "check"
    const val KIND_SOFT = "soft"

    private fun pi(context: Context, code: Int, kind: String): PendingIntent {
        val intent = Intent(context, DndReceiver::class.java)
            .setAction(DndReceiver.ACTION_TICK)
            .putExtra(DndReceiver.EXTRA_KIND, kind)
        return PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun showIntent(context: Context) = PendingIntent.getActivity(
        context, REQ_SHOW, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /**
     * Sets every alarm from scratch. [changes] are the next starts and ends (sorted),
     * [check] the one-minute check, [soft] the next reminder or live-card update.
     */
    fun plan(context: Context, changes: List<Instant>, check: Instant?, soft: Instant?) {
        val am = context.getSystemService<AlarmManager>() ?: return
        val prefs = Prefs.get(context)
        val precise = prefs.current.preciseTiming
        for (i in 0 until 3) {
            val at = changes.getOrNull(i)
            val p = pi(context, REQ_CHANGE + i, KIND_CHANGE)
            if (at == null) { am.cancel(p); continue }
            set(context, am, at, p, clock = i == 0 && precise)
        }
        prefs.nextChangeAt = changes.firstOrNull()?.toEpochMilli() ?: 0L
        pi(context, REQ_CHECK, KIND_CHECK).let { p -> if (check == null) am.cancel(p) else set(context, am, check, p, clock = false) }
        pi(context, REQ_SOFT, KIND_SOFT).let { p -> if (soft == null) am.cancel(p) else set(context, am, soft, p, clock = false) }
    }

    private fun set(context: Context, am: AlarmManager, at: Instant, p: PendingIntent, clock: Boolean) {
        val t = at.toEpochMilli().coerceAtLeast(System.currentTimeMillis() + 1000)
        try {
            when {
                clock && DndController.canScheduleExact(context) ->
                    am.setAlarmClock(AlarmManager.AlarmClockInfo(t, showIntent(context)), p)
                DndController.canScheduleExact(context) -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
                // Without "Alarms & reminders" access Android may delay this; the home screen warns about it.
                else -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
            }
        } catch (e: SecurityException) {
            Log.w("AlarmScheduler", "Exact alarm refused, using inexact", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
        }
    }

    /**
     * The person's own next alarm (for "Quiet until my alarm"). The app's clock-style
     * alarm would hide it, so that one is lifted for a moment and put straight back.
     */
    fun userNextAlarm(context: Context): Long? {
        val am = context.getSystemService<AlarmManager>() ?: return null
        val now = System.currentTimeMillis()
        val mine = Prefs.get(context).nextChangeAt
        fun isMine(i: AlarmManager.AlarmClockInfo) = i.triggerTime == mine && i.showIntent?.creatorPackage == context.packageName
        var info = am.nextAlarmClock ?: return null
        if (!isMine(info)) return info.triggerTime.takeIf { it > now }
        val ours = pi(context, REQ_CHANGE, KIND_CHANGE)
        am.cancel(ours)
        info = am.nextAlarmClock ?: run { restore(context, am, ours); return null }
        restore(context, am, ours)
        return info.triggerTime.takeIf { it > now && !isMine(info) }
    }

    private fun restore(context: Context, am: AlarmManager, p: PendingIntent) {
        val at = Prefs.get(context).nextChangeAt
        if (at > System.currentTimeMillis()) set(context, am, Instant.ofEpochMilli(at), p, clock = Prefs.get(context).current.preciseTiming)
    }

    fun ensureSafetyNet(context: Context) {
        val req = PeriodicWorkRequestBuilder<SafetyWorker>(15, TimeUnit.MINUTES).build()
        try {
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("focus-safety-net", ExistingPeriodicWorkPolicy.KEEP, req)
        } catch (e: IllegalStateException) {
            // WorkManager not ready (only happens in tests or a broken install); alarms still run.
            Log.w("AlarmScheduler", "Safety net not scheduled", e)
        }
    }
}
