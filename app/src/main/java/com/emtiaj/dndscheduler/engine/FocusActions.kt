package com.emtiaj.dndscheduler.engine

import android.app.NotificationManager
import android.content.Context
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.model.FocusMode
import java.time.Instant

/**
 * User actions shared by the app, widgets, notification buttons and the Quick Settings tile.
 *
 * A tap is a clear instruction, so these always win: starting Quick Focus takes
 * over DND even if it was already on from somewhere else, and "turn off" turns
 * the phone's DND off no matter who switched it on. (Before 3.0 both could look
 * like they did nothing when DND had been turned on outside the app.)
 */
object FocusActions {

    /** Start Quick Focus. [minutes] null = until turned off. Returns false without DND access. */
    suspend fun startQuick(context: Context, minutes: Int?, mode: FocusMode? = null): Boolean {
        val prefs = Prefs.get(context)
        val now = Instant.now()
        val m = mode ?: prefs.current.quickDefaultMode
        prefs.overrideUntil = 0
        prefs.setQuick(QuickFocus(now, minutes?.let { now.plusSeconds(it * 60L) }, m))
        takeOver(context, prefs)
        FocusEngine.reconcile(context, "quick-start")
        return DndController(context).hasAccess
    }

    /**
     * "I'm at the mosque": quiet until the current (or next, within the hour) prayer's quiet
     * ends, plus 10 minutes; 45 minutes otherwise. Uses the prayer settings even when automatic
     * Salah silence is off, so the button works for anyone.
     */
    suspend fun startAtMosque(context: Context): Instant {
        val prefs = Prefs.get(context)
        val now = Instant.now()
        val cfg = prefs.current.prayer.copy(enabled = true, enabledPrayers = Prayer.entries.toSet())
        val windows = PrayerSilence.windows(cfg, now.minusSeconds(3 * 3600), now.plusSeconds(3 * 3600)) { p, _ -> p.name }
        val until = MosqueQuiet.until(windows, now).truncatedTo(java.time.temporal.ChronoUnit.MILLIS)
        prefs.overrideUntil = 0
        prefs.setQuick(QuickFocus(now, until, cfg.mode, atMosque = true))
        takeOver(context, prefs)
        FocusEngine.reconcile(context, "quick-mosque")
        return until
    }

    /** Quiet until the user's next alarm clock. Returns false if no alarm is set. */
    suspend fun startUntilAlarm(context: Context, mode: FocusMode? = null): Boolean {
        val next = nextAlarm(context) ?: return false
        val prefs = Prefs.get(context)
        val now = Instant.now()
        prefs.overrideUntil = 0
        prefs.setQuick(QuickFocus(now, Instant.ofEpochMilli(next), mode ?: prefs.current.quickDefaultMode))
        takeOver(context, prefs)
        FocusEngine.reconcile(context, "quick-alarm")
        return true
    }

    suspend fun extendQuick(context: Context, minutes: Int) {
        val prefs = Prefs.get(context)
        val q = prefs.current.quick ?: return
        val base = maxOf(q.until ?: return, Instant.now())
        prefs.setQuick(q.copy(until = base.plusSeconds(minutes * 60L)))
        FocusEngine.reconcile(context, "quick-extend")
    }

    /**
     * "+10 min" for whatever is running: Quick Focus, a prayer or a schedule. Only this
     * occurrence gets longer. Returns false when nothing is running or the limit is reached.
     */
    suspend fun extendCurrent(context: Context, minutes: Int): Boolean {
        val prefs = Prefs.get(context)
        val now = Instant.now()
        val windows = FocusEngine.timeline(context, now)
        val st = FocusPlanner.stateAt(windows, now) ?: return false
        if (prefs.overrideUntil > now.toEpochMilli() && st.primary.source != QuietSource.QUICK) return false
        return when (st.primary.source) {
            QuietSource.QUICK -> { if (prefs.current.quick?.until == null) false else { extendQuick(context, minutes); true } }
            QuietSource.TIMER -> false
            else -> {
                val ok = Extensions.add(prefs, windows, st, minutes)
                if (ok) FocusEngine.reconcile(context, "extend")
                ok
            }
        }
    }

    suspend fun stopQuick(context: Context) {
        Prefs.get(context).setQuick(null)
        FocusEngine.reconcile(context, "quick-stop")
    }

    /**
     * "Turn off now": ends Quick Focus, or pauses the running schedule until it
     * would end, and in every case makes sure the phone's DND is really off.
     * Returns when the pause ends (null if nothing was paused).
     */
    suspend fun endNow(context: Context): Instant? {
        val prefs = Prefs.get(context)
        var pausedUntil: Instant? = null
        if (prefs.current.quick != null) prefs.setQuick(null)
        if (prefs.current.timer != null) prefs.setTimer(null)
        // 5.0: turning it off at the mosque, in the car or in bed ends that stay until the next one.
        MosquePlaces.presence(context)?.let { MosquePlaces.setPresence(context, null) }
        SmartAuto.drivingSince(context)?.let { SmartAuto.setDriving(context, null) }
        WatchSleep.asleepSince(context)?.let { WatchSleep.setAsleep(context, null) }
        // Ending a charging sleep keeps it off for the rest of the night (stored as a negative end time).
        if (prefs.chargingUntil > 0) { prefs.chargingUntil = -prefs.chargingUntil; prefs.chargingFrom = 0 }
        // If a schedule or prayer window is still running underneath, pause it until it ends.
        val st = FocusPlanner.stateAt(FocusEngine.timeline(context), Instant.now())
        if (st != null && st.primary.source != QuietSource.QUICK && st.primary.source != QuietSource.TIMER) {
            val until = st.until ?: Instant.now().plusSeconds(3600)
            prefs.overrideUntil = until.toEpochMilli()
            pausedUntil = until
        }
        FocusEngine.reconcile(context, "end-now")
        // DND that the app doesn't own (Quick Settings, another app) is switched off too.
        val dnd = DndController(context)
        if (dnd.hasAccess && dnd.isDndOn) {
            prefs.managedFilter = 0
            dnd.turnOff()
        }
        return pausedUntil
    }

    /** Start a focus timer run with the saved lengths. */
    suspend fun startTimer(context: Context, mode: FocusMode? = null): Boolean {
        val prefs = Prefs.get(context)
        val d = prefs.current.timerDefaults
        prefs.overrideUntil = 0
        prefs.setQuick(null)
        prefs.setTimer(FocusTimer(Instant.now(), d.workMinutes, d.breakMinutes, d.rounds, mode ?: prefs.current.quickDefaultMode))
        takeOver(context, prefs, DndUsage.KIND_TIMER, "Focus timer")
        FocusEngine.reconcile(context, "timer-start")
        return DndController(context).hasAccess
    }

    suspend fun stopTimer(context: Context) {
        Prefs.get(context).setTimer(null)
        FocusEngine.reconcile(context, "timer-stop")
    }

    /** Pause every schedule until [until] (epoch ms). 0 resumes now. */
    suspend fun setVacation(context: Context, until: Long, keepPrayer: Boolean) {
        val prefs = Prefs.get(context)
        prefs.setVacation(until, keepPrayer)
        prefs.overrideUntil = 0
        FocusEngine.reconcile(context, "vacation")
    }

    /** Called when the phone starts charging inside the night window. */
    suspend fun startChargingSleep(context: Context): Boolean {
        val prefs = Prefs.get(context)
        val cfg = prefs.current.charging
        val now = zoneNow(Instant.now())
        if (!cfg.enabled || !ChargingSource.inWindow(cfg, now) || kotlin.math.abs(prefs.chargingUntil) > System.currentTimeMillis()) return false
        prefs.chargingFrom = System.currentTimeMillis()
        prefs.chargingUntil = ChargingSource.endAfter(cfg, now).toInstant().toEpochMilli()
        FocusEngine.reconcile(context, "charging")
        return true
    }

    /** "Skip this one" on a prayer heads-up: keeps the phone ringing until [endMillis]. */
    suspend fun skipUpcoming(context: Context, endMillis: Long) {
        if (endMillis <= System.currentTimeMillis()) return
        Prefs.get(context).overrideUntil = endMillis
        FocusEngine.reconcile(context, "skip-upcoming")
    }

    /** "Start now" on the bedtime nudge: quiet from now, through the end of the sleep schedule. */
    suspend fun startEarly(context: Context, endMillis: Long) {
        val prefs = Prefs.get(context)
        val now = Instant.now()
        if (endMillis <= now.toEpochMilli()) return
        prefs.overrideUntil = 0
        prefs.setQuick(QuickFocus(now, Instant.ofEpochMilli(endMillis), prefs.current.quickDefaultMode))
        takeOver(context, prefs)
        FocusEngine.reconcile(context, "start-early")
    }

    /** Undo for "turn off now": lets the paused schedule switch DND back on. */
    suspend fun resume(context: Context) {
        Prefs.get(context).overrideUntil = 0
        FocusEngine.reconcile(context, "resume")
    }

    /** Toggle used by the 1×1 widget and the tile: quiet turns off, off starts Quick Focus. */
    suspend fun toggle(context: Context): Boolean {
        val status = FocusStatus.load(context)
        return if (status.anyQuiet) {
            endNow(context); false
        } else {
            startQuick(context, Prefs.get(context).current.tileMinutes); true
        }
    }

    /** Skip the next (or current) occurrence of a schedule. Returns the skipped window, if any. */
    suspend fun skipNext(context: Context, scheduleId: Long): QuietWindow? {
        val now = Instant.now()
        val windows = FocusEngine.timeline(context, now).filter { it.scheduleId == scheduleId && it.end.isAfter(now) }
        val target = windows.minByOrNull { it.start } ?: return null
        DndDatabase.get(context).dndDao().setSkipUntil(scheduleId, target.end.toEpochMilli())
        FocusEngine.reconcile(context, "skip")
        return target
    }

    suspend fun clearSkip(context: Context, scheduleId: Long) {
        DndDatabase.get(context).dndDao().setSkipUntil(scheduleId, 0)
        FocusEngine.reconcile(context, "unskip")
    }

    suspend fun setMaster(context: Context, enabled: Boolean) {
        Prefs.get(context).apply { setMaster(enabled); overrideUntil = 0 }
        FocusEngine.reconcile(context, "master")
    }

    /** The person's own next alarm clock (the app's own timing alarm is ignored). */
    fun nextAlarm(context: Context): Long? = AlarmScheduler.userNextAlarm(context)

    /**
     * Makes the app the owner of DND before a Quick Focus starts:
     * - if a schedule owns it, the session is relabelled as Quick Focus (keeps stats honest);
     * - if DND was turned on outside the app, the app adopts it so "End" can turn it off later.
     */
    private fun takeOver(context: Context, prefs: Prefs, kind: Int = DndUsage.KIND_QUICK, label: String = "Quick Focus") {
        val dnd = DndController(context)
        if (!dnd.hasAccess) return
        if (ZenModes.inUse(context, prefs)) {
            // The app's own mode runs on top of any other DND, so there is nothing to adopt.
            if (prefs.activeRule.isNotEmpty()) { prefs.sessionKind = kind; prefs.sessionLabel = label }
            return
        }
        val current = dnd.currentFilter
        if (prefs.managedFilter == 0 && current > NotificationManager.INTERRUPTION_FILTER_ALL) {
            prefs.managedFilter = current
            prefs.sessionStart = System.currentTimeMillis()
        }
        if (prefs.managedFilter != 0) {
            prefs.sessionKind = kind
            prefs.sessionLabel = label
        }
    }
}
