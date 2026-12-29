package com.emtiaj.dndscheduler.engine

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.model.ReliabilityEvent
import com.emtiaj.dndscheduler.notify.Notifier
import com.emtiaj.dndscheduler.tile.FocusTileService
import com.emtiaj.dndscheduler.widget.WidgetSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId

/**
 * The single place that decides whether the phone should be quiet.
 *
 * Every trigger (alarm, one-minute check, boot, time change, app open, widget tap, tile,
 * safety net) calls [reconcile]. It works the wanted state out from scratch, so a missed
 * alarm can never leave the phone stuck.
 *
 * 4.0 changes how DND is switched:
 * - On Android 10+ the app runs its own named modes ("Salah time", "Sleep", "Focus") and
 *   turns those on and off. The phone keeps them apart from the person's own DND and other
 *   modes, so a slightly different filter reported back (Xiaomi, Android 15 modes) can no
 *   longer look like a hand change and stop the app from ending the window (the 3.0 bug).
 * - If a person switches the app's quiet off by hand, only that one window is skipped.
 * - Android 8 and 9 (and phones that ignore the modes) keep the classic switch, but only
 *   "DND is off" counts as a hand change now, never a different filter.
 * - The switch happens first; notifications and widgets come after, so a phone that cuts
 *   the app short still got the change.
 * - One minute after every change a check makes sure it stuck, and every change is logged.
 */
object FocusEngine {
    private const val TAG = "FocusEngine"
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** How long to wait for the phone to confirm a change; short in tests. */
    @VisibleForTesting
    var confirmSteps: List<Long> = if (android.os.Build.FINGERPRINT == "robolectric") listOf(0L) else listOf(0, 120, 300, 600, 1200)

    /** Taps and settings changes: no "planned" time, so no delay is counted. */
    private val USER_REASONS = setOf(
        "quick-start", "quick-alarm", "quick-extend", "quick-stop", "end-now", "timer-start", "timer-stop",
        "vacation", "skip-upcoming", "start-early", "resume", "skip", "unskip", "master", "extend",
        "settings", "charging",
    )

    fun reconcileAsync(context: Context, reason: String, done: (() -> Unit)? = null) {
        val app = context.applicationContext
        scope.launch {
            try { reconcile(app, reason) } catch (e: Exception) { Log.e(TAG, "reconcile failed ($reason)", e) } finally { done?.invoke() }
        }
    }

    private fun s0MasterEnabled(prefs: Prefs) = prefs.current.masterEnabled

    /** What to say instead of an end time, for windows that end when something happens. */
    fun noEndText(context: Context, source: QuietSource?): String = context.getString(when (source) {
        QuietSource.PLACE -> R.string.until_leave
        QuietSource.DRIVING -> R.string.while_driving
        QuietSource.SLEEP_TRACK -> R.string.until_wake
        else -> R.string.until_off
    })

    /** The name of an Islamic calendar day, for labels and notifications. */
    fun eventName(context: Context, k: IslamicCalendar.Kind): String = context.getString(when (k) {
        IslamicCalendar.Kind.NEW_YEAR -> R.string.ev_new_year
        IslamicCalendar.Kind.ASHURA -> R.string.ev_ashura
        IslamicCalendar.Kind.SHAB_E_MIRAJ -> R.string.ev_miraj
        IslamicCalendar.Kind.SHAB_E_BARAT -> R.string.ev_barat
        IslamicCalendar.Kind.RAMADAN_START -> R.string.ev_ramadan
        IslamicCalendar.Kind.QADR_NIGHT -> R.string.ev_qadr
        IslamicCalendar.Kind.EID_FITR -> R.string.eid_fitr
        IslamicCalendar.Kind.ARAFAH -> R.string.ev_arafah
        IslamicCalendar.Kind.EID_ADHA -> R.string.eid_adha
        IslamicCalendar.Kind.WHITE_DAY -> R.string.ev_white
    })

    /** Builds the full timeline for the next week. Used by the engine, the UI and widgets. */
    suspend fun timeline(context: Context, now: Instant = Instant.now()): List<QuietWindow> {
        val prefs = Prefs.get(context)
        val s = prefs.current
        val from = now.minusSeconds(86_400)
        val to = now.plusSeconds(8 * 86_400L)
        val schedules = if (s.masterEnabled) DndDatabase.get(context).dndDao().getAll() else emptyList()
        val extra = ArrayList<QuietWindow>()
        if (s.masterEnabled) {
            val prayerWindows = PrayerSilence.windows(
                s.prayer, from, to,
                ExtraLabels(context.getString(R.string.tahajjud), context.getString(R.string.eid_fitr), context.getString(R.string.eid_adha)),
            ) { p, j -> prayerLabel(context, p, j) }
            extra += prayerWindows
            // 5.0: quiet for ibadah on the special nights, if chosen.
            extra += IslamicCalendar.nightWindows(s.prayer, IslamicCalendar.settings(context), from, to) { k -> eventName(context, k) }
            // 5.0: at a saved mosque. Prayer windows are computed even if Salah silence is off,
            // for the "only around prayer times" option.
            val places = MosquePlaces.settings(context)
            MosquePlaces.presence(context)?.let { p ->
                val m = MosquePlaces.mosques(context).firstOrNull { it.id == p.mosqueId }
                val pw = if (places.onlyPrayerTimes && prayerWindows.isEmpty())
                    PrayerSilence.windows(s.prayer.copy(enabled = true, enabledPrayers = Prayer.entries.toSet()), from, to) { pr, j -> prayerLabel(context, pr, j) } else prayerWindows
                extra += MosquePlaces.windows(places, p, m?.name ?: "", context.getString(R.string.at_mosque), pw, now)
            }
            extra += CalendarSource.windows(context, s.calendar, from, to, context.getString(R.string.calendar_event_untitled))
            // 5.0: asleep, as the phone's sleep detection says.
            WatchSleep.liveWindow(WatchSleep.liveEnabled(context), WatchSleep.asleepSince(context), now, context.getString(R.string.sleep_watch_label))?.let { extra += it }
            // 5.0: driving.
            SmartAuto.drivingWindow(SmartAuto.settings(context), SmartAuto.drivingSince(context), now, context.getString(R.string.driving_label))?.let { extra += it }
            ChargingSource.window(s.charging, prefs.chargingFrom, prefs.chargingUntil, context.getString(R.string.charging_sleep_label))?.let { extra += it }
        }
        // The focus timer is started by hand, so it runs even when automatic schedules are off.
        s.timer?.takeIf { it.endsAt.isAfter(now) }?.let { extra += it.workBlocks(context.getString(R.string.focus_timer)) }
        val quick = s.quick?.takeIf { it.until == null || it.until.isAfter(now) }
        val vacation = s.vacationUntil.takeIf { it > now.toEpochMilli() } ?: 0L
        return Extensions.apply(
            FocusPlanner.allWindows(schedules, extra, quick, ZoneId.systemDefault(), from, to)
                .withoutVacation(vacation, s.vacationKeepPrayer),
            Extensions.parse(prefs.extensions),
        )
    }

    /** Tests only: wait until every background run has finished, so none spills into the next test. */
    @androidx.annotation.VisibleForTesting
    fun awaitIdleForTests(timeoutMs: Long = 10_000) = kotlinx.coroutines.runBlocking {
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            while (true) {
                val running = scope.coroutineContext[kotlinx.coroutines.Job]!!.children.toList()
                if (running.isEmpty() && !mutex.isLocked) break
                running.forEach { it.join() }
                kotlinx.coroutines.delay(10)
            }
        }
        Unit
    }

    suspend fun reconcile(context: Context, reason: String) = mutex.withLock {
        val app = context.applicationContext
        val prefs = Prefs.get(app)
        val now = Instant.now()
        if (reason == AlarmScheduler.KIND_CHECK) prefs.verifyAt = 0
        // 5.0: geofences don't survive a reboot or an update; put them back.
        if (reason == "boot" || reason == "updated" || reason == "places") runCatching { MosquePlaces.sync(app) }
        if (reason == "boot" || reason == "updated" || reason == "auto") { runCatching { SmartAuto.syncDriving(app) }; runCatching { WatchSleep.syncLive(app) }; runCatching { SleepTracker.schedule(app) } }
        WatchSleep.asleepSince(app)?.let { if (!it.plusSeconds(WatchSleep.MAX_HOURS * 3600).isAfter(now)) WatchSleep.setAsleep(app, null) }
        SmartAuto.drivingSince(app)?.let { if (!it.plusSeconds(SmartAuto.DRIVE_MAX_HOURS * 3600).isAfter(now)) SmartAuto.setDriving(app, null) }
        // A stay that ran past the safety cap ends here, so the next arrival counts fresh.
        MosquePlaces.presence(app)?.let { if (!it.since.plusSeconds(MosquePlaces.MAX_HOURS * 3600).isAfter(now)) MosquePlaces.setPresence(app, null) }

        // Expire finished things.
        prefs.current.quick?.let { q -> if (q.until != null && !q.until.isAfter(now)) prefs.setQuick(null) }
        prefs.current.timer?.let { t -> if (!t.endsAt.isAfter(now)) prefs.setTimer(null) }
        if (prefs.current.vacationUntil in 1..now.toEpochMilli()) prefs.setVacation(0, prefs.current.vacationKeepPrayer)
        if (prefs.chargingUntil != 0L && kotlin.math.abs(prefs.chargingUntil) <= now.toEpochMilli()) { prefs.chargingUntil = 0; prefs.chargingFrom = 0 }
        if (!prefs.current.charging.enabled && prefs.chargingUntil > 0) { prefs.chargingUntil = 0; prefs.chargingFrom = 0 }
        if (prefs.overrideUntil in 1..now.toEpochMilli()) prefs.overrideUntil = 0
        Extensions.prune(prefs, now)

        val windows = timeline(app, now)
        // 5.0.2: a prayer's quiet time is starting: look whether the phone is at a saved mosque.
        if (reason != "mosque-place" && windows.any { it.prayer != null && kotlin.math.abs(it.start.epochSecond - now.epochSecond) <= 180 })
            runCatching { MosqueCheck.runNow(app) }
        val ctx = Run(app, prefs, now, reason, windows, ReliabilityLog(app))
        var desired = withOverride(prefs, FocusPlanner.stateAt(windows, now), now)

        // ---- 1. Switch DND (first, before anything slow) ----
        val dnd = DndController(app)
        var changed = false
        if (!dnd.hasAccess) {
            if (desired != null) ctx.noteOnce("noaccess:${windowKey(desired)}", ReliabilityEvent.NO_ACCESS, desired.primary.label)
        } else {
            val api = ZenModes.api(app)
            val (d, c) = if (ZenModes.inUse(app, prefs, api)) applyModes(ctx, api, desired) else applyClassic(ctx, dnd, desired)
            desired = d; changed = c
        }

        // ---- 2. Alarms: the next changes, the one-minute check, reminders ----
        if (changed) prefs.verifyAt = now.plusSeconds(60).toEpochMilli()
        val reminders = Reminders.upcoming(app, prefs.current, windows, now)
        // 5.0: calendar reminders (fasting days, Surah Al-Kahf, Jumu'ah, special nights).
        val cal = prefs.current.prayer
        val notices = if (cal.enabled && s0MasterEnabled(prefs))
            IslamicCalendar.notices(cal, IslamicCalendar.settings(app), now) { d ->
                java.time.ZonedDateTime.of(d, java.time.LocalTime.of(cal.jumuahTime(d) / 60, cal.jumuahTime(d) % 60), cal.zone).toInstant()
            } else emptyList()
        IslamicCalendar.due(notices, now).forEach { n ->
            if (!IslamicCalendar.wasShown(app, n.key)) { IslamicCalendar.markShown(app, n.key); Notifier.notice(app, n) }
        }
        val nextReminder = (reminders.map { it.at } + notices.map { it.at }).filter { it.isAfter(now) }.minOrNull()
        val nextTimer = prefs.current.timer?.phaseAt(now)?.endsAt
        AlarmScheduler.plan(
            app,
            changes = upcomingChanges(windows, now, prefs),
            check = prefs.verifyAt.takeIf { it > now.toEpochMilli() }?.let(Instant::ofEpochMilli),
            soft = listOfNotNull(nextReminder, nextTimer).minOrNull(),
        )
        AlarmScheduler.ensureSafetyNet(app)

        // ---- 3. Everything people see ----
        try {
            val activeKey = desired?.let { windowKey(it) } ?: ""
            val previousKey = prefs.lastActiveKey
            if (activeKey != previousKey) {
                prefs.lastActiveKey = activeKey
                // 5.0: quiet began → start counting; quiet ended → one summary.
                if (previousKey.isEmpty() && activeKey.isNotEmpty()) SmartAuto.reset(app)
                if (previousKey.isNotEmpty() && activeKey.isEmpty()) SmartAuto.flush(app)
                if (reason != "boot") Notifier.onTransition(app, desired, previousKey.isNotEmpty())
            } else if (desired != null && reason == "extend") {
                Notifier.onTransition(app, desired, true)
            }
            Notifier.updateQuickFocus(app, prefs.current.quick)
            Notifier.updateTimer(app, prefs.current.timer, now)
            Reminders.due(reminders, now)?.let { r ->
                if (r.key != prefs.lastReminderKey) {
                    prefs.lastReminderKey = r.key
                    Notifier.reminder(app, r)
                }
            }
            Reminders.dueCheckIn(reminders, now)?.let { r ->
                if (r.key != prefs.lastCheckInKey) {
                    prefs.lastCheckInKey = r.key
                    Notifier.checkIn(app, r, prefs.current.prayer.zone)
                }
            }
            BackgroundJobs.sync(app, prefs)
            WidgetSync.updateAll(app)
            FocusTileService.requestUpdate(app)
        } catch (e: Exception) {
            Log.w(TAG, "UI update failed after reconcile", e)
        }
        Log.d(TAG, "reconciled ($reason): desired=${desired?.mode} until=${desired?.until} changed=$changed")
    }

    /** A paused window (turned off by hand, skipped, "turn off now") stays off until its end. */
    private fun withOverride(prefs: Prefs, state: FocusState?, now: Instant): FocusState? {
        if (state == null) return null
        val src = state.primary.source
        if (src == QuietSource.QUICK || src == QuietSource.TIMER) return state
        return if (prefs.overrideUntil > now.toEpochMilli()) null else state
    }

    // ---------------------------------------------------------------------------------
    // Android 10+: the app's own modes
    // ---------------------------------------------------------------------------------

    private suspend fun applyModes(run: Run, api: ZenApi, desired: FocusState?): Pair<FocusState?, Boolean> {
        val prefs = run.prefs
        val active = RuleKey.decode(prefs.activeRule)
        // Coming from 3.0 in the middle of a window: hand the classic switch back first.
        if (prefs.managedFilter != 0) {
            val dnd = DndController(run.app)
            if (dnd.currentFilter != NotificationManager.INTERRUPTION_FILTER_ALL) dnd.turnOff()
            prefs.managedFilter = 0
        }
        // Once per version: tidy the leftover mode 3.0's classic switch created on Android 15+.
        val version = ZenModes.appVersion(run.app)
        if (prefs.leftoversCleanedOn != version) {
            api.removeLeftovers()
            prefs.leftoversCleanedOn = version
        }
        val target = desired?.let { RuleKey(it.primary.group(), it.mode) }

        if (target == null) {
            var changed = false
            if (active != null) {
                api.ensure(active)?.let { api.setActive(active, it, false) }
                prefs.activeRule = ""
                val label = prefs.sessionLabel
                closeSession(run.app, prefs, run.now)
                run.log(ReliabilityEvent.ENDED, label)
                changed = true
            }
            // On checks and restarts, make sure no stray mode of ours is left on.
            if (active != null || run.reason in SWEEP_REASONS) {
                api.allRules().forEach { (id, key) -> if (key != active) api.setActive(key, id, false) }
            }
            if (prefs.modeDisabledLabel.isNotEmpty() && run.reason in SWEEP_REASONS) prefs.modeDisabledLabel = ""
            return null to changed
        }

        val id = api.ensure(target)
        if (id == null) {
            // The phone refused to create the mode: use the classic switch from now on.
            prefs.modesBrokenOnVersion = ZenModes.appVersion(run.app)
            run.log(ReliabilityEvent.FALLBACK, desired.primary.label, "mode could not be created")
            return applyClassic(run, DndController(run.app), desired)
        }

        if (active != target) {
            val wasOff = active == null
            val quietBefore = api.currentFilter() != NotificationManager.INTERRUPTION_FILTER_ALL
            api.setActive(target, id, true)
            if (active != null) api.ensure(active)?.let { api.setActive(active, it, false) }
            val quiet = confirm { api.currentFilter() != NotificationManager.INTERRUPTION_FILTER_ALL }
            if (!quiet && !quietBefore) {
                api.setActive(target, id, false)
                if (!api.isEnabled(id)) {
                    // The person turned this mode off in the phone's settings. Respect it, but say so.
                    if (active != null) { prefs.activeRule = ""; closeSession(run.app, prefs, run.now) }
                    prefs.modeDisabledLabel = ZenModes.name(run.app, target)
                    run.noteOnce("disabled:${windowKey(desired)}", ReliabilityEvent.MODE_DISABLED, desired.primary.label, ZenModes.name(run.app, target))
                    return null to (active != null)
                }
                // The phone ignored a fresh mode: it doesn't really support them. Classic switch from now on.
                if (active != null) prefs.activeRule = ""
                prefs.modesBrokenOnVersion = ZenModes.appVersion(run.app)
                run.log(ReliabilityEvent.FALLBACK, desired.primary.label, "phone ignored the DND mode")
                return applyClassic(run, DndController(run.app), desired)
            }
            prefs.modeDisabledLabel = ""
            prefs.activeRule = target.encode()
            if (wasOff) {
                startSession(prefs, desired, run.now)
                run.log(ReliabilityEvent.STARTED, desired.primary.label, if (quietBefore) "DND was already on" else "")
            } else {
                prefs.sessionLabel = desired.primary.label
                run.log(ReliabilityEvent.STARTED, desired.primary.label, "switched from ${active?.encode()}")
            }
            return desired to true
        }

        // Already on. Is the phone really quiet?
        if (api.currentFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) return desired to false
        api.setActive(target, id, true)
        if (confirm { api.currentFilter() != NotificationManager.INTERRUPTION_FILTER_ALL }) {
            // Lost after a restart or by the phone; put back.
            run.log(ReliabilityEvent.FIXED, desired.primary.label, "mode was off, switched back on")
            return desired to true
        }
        if (!api.isEnabled(id)) {
            prefs.activeRule = ""
            closeSession(run.app, prefs, run.now)
            prefs.modeDisabledLabel = ZenModes.name(run.app, target)
            run.noteOnce("disabled:${windowKey(desired)}", ReliabilityEvent.MODE_DISABLED, desired.primary.label, ZenModes.name(run.app, target))
            return null to true
        }
        // The phone keeps it off: the person turned it off by hand. Skip only this window.
        api.setActive(target, id, false)
        prefs.activeRule = ""
        turnedOffByHand(prefs, desired, run.now)
        closeSession(run.app, prefs, run.now)
        run.log(ReliabilityEvent.TURNED_OFF_BY_YOU, desired.primary.label)
        return null to true
    }

    // ---------------------------------------------------------------------------------
    // Android 8-9 (or phones that ignore modes): the classic DND switch
    // ---------------------------------------------------------------------------------

    private suspend fun applyClassic(run: Run, dnd: DndController, desired: FocusState?): Pair<FocusState?, Boolean> {
        val prefs = run.prefs
        val ALL = NotificationManager.INTERRUPTION_FILTER_ALL
        // Leaving modes (fallback just found): make sure none of ours is left on.
        if (prefs.activeRule.isNotEmpty()) {
            RuleKey.decode(prefs.activeRule)?.let { k -> ZenModes.api(run.app).let { api -> api.ensure(k)?.let { api.setActive(k, it, false) } } }
            prefs.activeRule = ""
        }
        val owned = prefs.managedFilter
        val current = dnd.currentFilter

        // Only "DND is off" counts as a hand change. A different filter (Xiaomi reports
        // "Alarms only" as "Priority") is still quiet and still ours.
        if (owned != 0 && current == ALL) {
            prefs.managedFilter = 0
            if (desired != null) {
                turnedOffByHand(prefs, desired, run.now)
                closeSession(run.app, prefs, run.now)
                run.log(ReliabilityEvent.TURNED_OFF_BY_YOU, desired.primary.label)
                return null to true
            }
            val label = prefs.sessionLabel
            closeSession(run.app, prefs, run.now)
            run.log(ReliabilityEvent.ENDED, label, "DND was already off")
            return null to true
        }

        if (desired != null) {
            val target = desired.mode.interruptionFilter
            if (owned == 0) {
                if (current != ALL) {
                    // Someone else's DND is on; the classic switch can't layer on top of it.
                    run.noteOnce("ext:${windowKey(desired)}", ReliabilityEvent.ALREADY_ON, desired.primary.label)
                    return desired to false
                }
                var ok = dnd.setFilter(target) && confirm { dnd.currentFilter != ALL }
                if (!ok) ok = dnd.setFilter(target) && confirm { dnd.currentFilter != ALL }
                if (!ok) {
                    run.log(ReliabilityEvent.FAILED, desired.primary.label, "phone kept DND off")
                    return desired to true
                }
                prefs.managedFilter = target
                startSession(prefs, desired, run.now)
                run.log(ReliabilityEvent.STARTED, desired.primary.label)
                return desired to true
            }
            if (owned != target) {
                // Overlapping windows changed how quiet it should be.
                dnd.setFilter(target)
                prefs.managedFilter = target
                return desired to true
            }
            return desired to false
        }

        if (owned != 0) {
            dnd.turnOff()
            if (!confirm { dnd.currentFilter == ALL }) dnd.turnOff()
            prefs.managedFilter = 0
            val label = prefs.sessionLabel
            closeSession(run.app, prefs, run.now)
            run.log(ReliabilityEvent.ENDED, label)
            return null to true
        }
        return null to false
    }

    // ---------------------------------------------------------------------------------

    private val SWEEP_REASONS = setOf(AlarmScheduler.KIND_CHECK, "boot", "updated", "safety-net", "time-change", "app")

    /** Waits a moment for the phone to report the change. */
    private suspend fun confirm(check: () -> Boolean): Boolean {
        for (wait in confirmSteps) {
            if (wait > 0) delay(wait)
            if (check()) return true
        }
        return false
    }

    /** A person switched the quiet off: Quick Focus and the timer end, anything else waits for its next window. */
    private fun turnedOffByHand(prefs: Prefs, desired: FocusState, now: Instant) {
        when (desired.primary.source) {
            QuietSource.QUICK -> prefs.setQuick(null)
            QuietSource.TIMER -> prefs.setTimer(null)
            else -> prefs.overrideUntil = (desired.until ?: now.plusSeconds(3600)).toEpochMilli()
        }
    }

    private fun startSession(prefs: Prefs, desired: FocusState, now: Instant) {
        prefs.sessionStart = now.toEpochMilli()
        prefs.sessionLabel = desired.primary.label
        prefs.sessionKind = when (desired.primary.source) {
            QuietSource.SCHEDULE -> DndUsage.KIND_SCHEDULE
            QuietSource.QUICK -> DndUsage.KIND_QUICK
            QuietSource.PRAYER -> DndUsage.KIND_PRAYER
            QuietSource.TIMER -> DndUsage.KIND_TIMER
            QuietSource.CALENDAR -> DndUsage.KIND_CALENDAR
            QuietSource.CHARGING -> DndUsage.KIND_CHARGING
            QuietSource.PLACE -> DndUsage.KIND_PLACE
            QuietSource.DRIVING -> DndUsage.KIND_DRIVING
            QuietSource.SLEEP_TRACK -> DndUsage.KIND_SLEEP_WATCH
        }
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

    fun windowKey(s: FocusState): String = "${s.primary.source}:${s.primary.scheduleId}:${s.primary.start.epochSecond}"

    /** The next three moments where something starts or ends, plus pause and vacation ends. */
    fun upcomingChanges(windows: List<QuietWindow>, now: Instant, prefs: Prefs): List<Instant> {
        val list = ArrayList<Instant>()
        windows.forEach { w -> list += w.start; list += w.end }
        prefs.overrideUntil.takeIf { it > 0 }?.let { list += Instant.ofEpochMilli(it) }
        prefs.current.vacationUntil.takeIf { it > 0 }?.let { list += Instant.ofEpochMilli(it) }
        return list.filter { it.isAfter(now) && it != Instant.MAX }.distinct().sorted().take(3)
    }

    /** When a start was due: the latest start among the windows running now. */
    private fun startDue(windows: List<QuietWindow>, now: Instant): Instant? =
        windows.filter { now in it && it.source != QuietSource.QUICK }.maxOfOrNull { it.start }

    /** When an end was due: the latest end before now (within a day). */
    private fun endDue(windows: List<QuietWindow>, now: Instant): Instant? =
        windows.map { it.end }.filter { !it.isAfter(now) && it.isAfter(now.minusSeconds(86_400)) }.maxOrNull()

    /** Everything one reconcile needs to log what it did. */
    private class Run(
        val app: Context, val prefs: Prefs, val now: Instant, val reason: String,
        val windows: List<QuietWindow>, val logger: ReliabilityLog,
    ) {
        suspend fun log(type: Int, label: String, detail: String = "") {
            val due = when {
                reason in USER_REASONS -> null
                type == ReliabilityEvent.STARTED -> startDue(windows, now)
                type == ReliabilityEvent.ENDED -> endDue(windows, now)
                else -> null
            }
            val planned = due?.toEpochMilli() ?: 0L
            logger.add(ReliabilityEvent(plannedAt = planned, ranAt = now.toEpochMilli(), type = type, label = label, trigger = reason, detail = detail))
        }

        /** Logs a skip only once per window. */
        suspend fun noteOnce(key: String, type: Int, label: String, detail: String = "") {
            if (prefs.externalNoteKey == key) return
            prefs.externalNoteKey = key
            log(type, label, detail)
        }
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
