package com.emtiaj.dndscheduler.engine

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.notify.Notifier
import com.emtiaj.dndscheduler.tile.FocusTileService
import com.emtiaj.dndscheduler.widget.WidgetSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId

/**
 * The single place that decides whether DND should be on.
 *
 * Every trigger (alarm, boot, time change, app open, widget tap, tile, safety
 * worker) calls [reconcile]. It works out the desired state from scratch, so a
 * missed alarm can never leave the phone stuck in the wrong mode.
 *
 * It only turns DND off if it was the one that turned it on, and if the user
 * switches DND off by hand during a schedule, it respects that until the
 * schedule ends.
 */
object FocusEngine {
    private const val TAG = "FocusEngine"
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun reconcileAsync(context: Context, reason: String, done: (() -> Unit)? = null) {
        val app = context.applicationContext
        scope.launch {
            try { reconcile(app, reason) } finally { done?.invoke() }
        }
    }

    /** Builds the full timeline for the next week. Used by the engine, the UI and widgets. */
    suspend fun timeline(context: Context, now: Instant = Instant.now()): List<QuietWindow> {
        val prefs = Prefs.get(context)
        val s = prefs.current
        val from = now.minusSeconds(86_400)
        val to = now.plusSeconds(8 * 86_400L)
        val schedules = if (s.masterEnabled) DndDatabase.get(context).dndDao().getAll() else emptyList()
        val extra = ArrayList<QuietWindow>()
        if (s.masterEnabled) {
            extra += PrayerSilence.windows(s.prayer, from, to) { p, j -> prayerLabel(context, p, j) }
            extra += CalendarSource.windows(context, s.calendar, from, to, context.getString(R.string.calendar_event_untitled))
            ChargingSource.window(s.charging, prefs.chargingFrom, prefs.chargingUntil, context.getString(R.string.charging_sleep_label))?.let { extra += it }
        }
        // The focus timer is started by hand, so it runs even when automatic schedules are off.
        s.timer?.takeIf { it.endsAt.isAfter(now) }?.let { extra += it.workBlocks(context.getString(R.string.focus_timer)) }
        val quick = s.quick?.takeIf { it.until == null || it.until.isAfter(now) }
        val vacation = s.vacationUntil.takeIf { it > now.toEpochMilli() } ?: 0L
        return FocusPlanner.allWindows(schedules, extra, quick, ZoneId.systemDefault(), from, to)
            .withoutVacation(vacation, s.vacationKeepPrayer)
    }

    suspend fun reconcile(context: Context, reason: String) = mutex.withLock {
        val app = context.applicationContext
        val prefs = Prefs.get(app)
        val dnd = DndController(app)
        val now = Instant.now()

        // Expire finished things.
        prefs.current.quick?.let { q -> if (q.until != null && !q.until.isAfter(now)) prefs.setQuick(null) }
        prefs.current.timer?.let { t -> if (!t.endsAt.isAfter(now)) prefs.setTimer(null) }
        if (prefs.current.vacationUntil in 1..now.toEpochMilli()) prefs.setVacation(0, prefs.current.vacationKeepPrayer)
        if (prefs.chargingUntil != 0L && kotlin.math.abs(prefs.chargingUntil) <= now.toEpochMilli()) { prefs.chargingUntil = 0; prefs.chargingFrom = 0 }
        if (!prefs.current.charging.enabled && prefs.chargingUntil > 0) { prefs.chargingUntil = 0; prefs.chargingFrom = 0 }

        val windows = timeline(app, now)
        var desired = FocusPlanner.stateAt(windows, now)

        if (dnd.hasAccess) {
            val current = dnd.currentFilter
            val managed = prefs.managedFilter

            // Did the user change DND by hand while we were in charge?
            if (managed != 0 && current != managed) {
                Log.i(TAG, "User changed DND ($managed to $current); handing control back")
                closeSession(app, prefs, now)
                prefs.managedFilter = 0
                if (desired != null) {
                    if (desired.primary.source == QuietSource.QUICK) {
                        prefs.setQuick(null)              // turning DND off ends Quick Focus
                    } else if (desired.primary.source == QuietSource.TIMER) {
                        prefs.setTimer(null)              // and the focus timer
                    } else {
                        prefs.overrideUntil = (desired.until ?: now.plusSeconds(3600)).toEpochMilli()
                    }
                }
                desired = null
            }

            // Respect an earlier manual override until that stretch is over.
            if (prefs.overrideUntil > 0) {
                if (now.toEpochMilli() >= prefs.overrideUntil) prefs.overrideUntil = 0
                else if (desired != null && desired.primary.source != QuietSource.QUICK && desired.primary.source != QuietSource.TIMER) desired = null
            }

            val nowManaged = prefs.managedFilter
            if (desired != null) {
                val target = desired.mode.interruptionFilter
                when {
                    nowManaged != 0 && current != target -> {
                        if (dnd.setFilter(target)) prefs.managedFilter = readBack(dnd, target)
                    }
                    nowManaged == 0 && current == NotificationManager.INTERRUPTION_FILTER_ALL -> {
                        if (dnd.setFilter(target)) {
                            prefs.managedFilter = readBack(dnd, target)
                            prefs.sessionStart = now.toEpochMilli()
                            prefs.sessionLabel = desired.primary.label
                            prefs.sessionKind = when (desired.primary.source) {
                                QuietSource.SCHEDULE -> DndUsage.KIND_SCHEDULE
                                QuietSource.QUICK -> DndUsage.KIND_QUICK
                                QuietSource.PRAYER -> DndUsage.KIND_PRAYER
                                QuietSource.TIMER -> DndUsage.KIND_TIMER
                                QuietSource.CALENDAR -> DndUsage.KIND_CALENDAR
                                QuietSource.CHARGING -> DndUsage.KIND_CHARGING
                            }
                        }
                    }
                    // else: DND is already on and the user owns it, so leave it alone.
                }
            } else if (nowManaged != 0) {
                if (dnd.currentFilter == nowManaged) dnd.turnOff()
                closeSession(app, prefs, now)
                prefs.managedFilter = 0
            }
        }

        // Notifications for start / end and the live Quick Focus card.
        val activeKey = desired?.let { "${it.primary.source}:${it.primary.scheduleId}:${it.primary.start.epochSecond}" } ?: ""
        val previousKey = prefs.lastActiveKey
        if (activeKey != previousKey) {
            prefs.lastActiveKey = activeKey
            if (reason != "boot") Notifier.onTransition(app, desired, previousKey.isNotEmpty())
        }
        Notifier.updateQuickFocus(app, prefs.current.quick)
        Notifier.updateTimer(app, prefs.current.timer, now)

        // Heads-up before prayers and the bedtime nudge.
        val reminders = Reminders.upcoming(app, prefs.current, windows, now)
        Reminders.due(reminders, now)?.let { r ->
            if (r.key != prefs.lastReminderKey) {
                prefs.lastReminderKey = r.key
                Notifier.reminder(app, r)
            }
        }
        val nextReminder = reminders.map { it.at }.filter { it.isAfter(now) }.minOrNull()
        val nextTimer = prefs.current.timer?.phaseAt(now)?.endsAt
        val next = listOfNotNull(FocusPlanner.nextTransition(windows, now), nextReminder, nextTimer).minOrNull()
        AlarmScheduler.scheduleAt(app, next)
        AlarmScheduler.ensureSafetyNet(app)
        BackgroundJobs.sync(app, prefs)
        WidgetSync.updateAll(app)
        FocusTileService.requestUpdate(app)
        Log.d(TAG, "reconciled ($reason): desired=${desired?.mode} until=${desired?.until}")
    }

    /** Some phones report a slightly different filter than the one we set; remember what they report. */
    private fun readBack(dnd: DndController, target: Int): Int {
        val actual = dnd.currentFilter
        return if (actual > NotificationManager.INTERRUPTION_FILTER_ALL) actual else target
    }

    private suspend fun closeSession(context: Context, prefs: Prefs, now: Instant) {
        val start = prefs.sessionStart
        if (start <= 0) return
        val dur = now.toEpochMilli() - start
        if (dur >= 60_000) {
            DndDatabase.get(context).usageDao().insert(
                DndUsage(startTimeMillis = start, endTimeMillis = now.toEpochMilli(), durationMillis = dur,
                    label = prefs.sessionLabel, kind = prefs.sessionKind)
            )
        }
        prefs.sessionStart = 0
    }

    fun prayerLabel(context: Context, p: Prayer, jumuah: Boolean): String = context.getString(
        if (jumuah) R.string.prayer_jumuah else when (p) {
            Prayer.FAJR -> R.string.prayer_fajr
            Prayer.DHUHR -> R.string.prayer_dhuhr
            Prayer.ASR -> R.string.prayer_asr
            Prayer.MAGHRIB -> R.string.prayer_maghrib
            Prayer.ISHA -> R.string.prayer_isha
        }
    )
}
