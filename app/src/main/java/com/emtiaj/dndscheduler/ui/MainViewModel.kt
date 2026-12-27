package com.emtiaj.dndscheduler.ui

import android.app.Application
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.emtiaj.dndscheduler.data.AppSettings
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.DndController
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusPlanner
import com.emtiaj.dndscheduler.engine.FocusStatus
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.model.FocusMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

data class Permissions(
    val dnd: Boolean = true,
    val exactAlarms: Boolean = true,
    val notifications: Boolean = true,
    val battery: Boolean = true,
)

/** The UI's view of [FocusStatus]. Kept as its own name so screens read naturally. */
typealias TimelineUi = FocusStatus

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication()
    private val db = DndDatabase.get(app)
    private val prefs = Prefs.get(app)

    val settings: StateFlow<AppSettings> = prefs.settings

    val schedules: StateFlow<List<DndSchedule>> =
        db.dndDao().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** False until the first real check, so the permission sheet never flashes on a default value. */
    private val _permissionsChecked = MutableStateFlow(false)
    val permissionsChecked = _permissionsChecked.asStateFlow()
    private val _permissions = MutableStateFlow(Permissions())
    val permissions = _permissions.asStateFlow()

    private val tick = MutableStateFlow(0L)

    /** Every step of the reliability setup, refreshed whenever the app comes back. */
    private val _health = MutableStateFlow<List<com.emtiaj.dndscheduler.engine.HealthItem>>(emptyList())
    val health = _health.asStateFlow()

    /** The last 14 days of planned changes, newest first. */
    val reliabilityLog: StateFlow<List<com.emtiaj.dndscheduler.model.ReliabilityEvent>> =
        db.reliabilityDao().observeSince(System.currentTimeMillis() - com.emtiaj.dndscheduler.engine.ReliabilityLog.KEEP_DAYS * 86_400_000L)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** History plus the quiet time that is running right now, so Insights is never behind. */
    val usage: StateFlow<List<DndUsage>> =
        combine(db.usageDao().observeSince(System.currentTimeMillis() - 35L * 86_400_000), tick) { list, _ ->
            val now = System.currentTimeMillis()
            if (prefs.sessionActive && prefs.sessionStart in 1 until now) {
                list + DndUsage(startTimeMillis = prefs.sessionStart, endTimeMillis = now, durationMillis = now - prefs.sessionStart,
                    label = prefs.sessionLabel, kind = prefs.sessionKind)
            } else list
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val timeline: StateFlow<TimelineUi> = combine(schedules, settings, tick) { _, _, t -> t }
        .mapLatest { withContext(Dispatchers.Default) { FocusStatus.load(ctx) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FocusStatus())

    private val filterReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refresh()
        }
    }

    init {
        ContextCompat.registerReceiver(
            app, filterReceiver,
            IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED).apply {
                addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        viewModelScope.launch {
            // Refresh at the top of every minute so countdowns stay right.
            while (true) {
                delay(60_000 - System.currentTimeMillis() % 60_000 + 200)
                tick.value++
            }
        }
        refreshPermissions()
    }

    override fun onCleared() {
        runCatching { ctx.unregisterReceiver(filterReceiver) }
    }

    fun refresh() {
        refreshPermissions()
        tick.value++
        // 5.0: keep the Sleep schedule matched to the watch, at most once a day.
        viewModelScope.launch {
            // The sleep tracker checks on every app start, and every 30 minutes in the background.
            runCatching { com.emtiaj.dndscheduler.engine.SleepTracker.refresh(ctx) }
            runCatching { com.emtiaj.dndscheduler.engine.SleepTracker.schedule(ctx) }
        }
    }

    fun lastPermissionAsk(): Long = prefs.lastPermissionAsk
    fun salahTipShown(): Boolean = prefs.salahTipShown
    fun markSalahTip() { prefs.salahTipShown = true }
    fun markPermissionAsk() { prefs.lastPermissionAsk = System.currentTimeMillis() }

    fun refreshPermissions() {
        _permissionsChecked.value = true
        _permissions.value = Permissions(
            dnd = DndController(ctx).hasAccess,
            exactAlarms = DndController.canScheduleExact(ctx),
            notifications = DndController.canPostNotifications(ctx),
            battery = DndController.ignoresBatteryOptimizations(ctx),
        )
        _health.value = com.emtiaj.dndscheduler.engine.Health.check(ctx)
        viewModelScope.launch(Dispatchers.IO) {
            val before = com.emtiaj.dndscheduler.engine.Health.proven(ctx)
            val after = runCatching { com.emtiaj.dndscheduler.engine.Health.learnFrom(ctx, com.emtiaj.dndscheduler.engine.ReliabilityLog(ctx).recent(7)) }.getOrDefault(before)
            if (after != before) _health.value = com.emtiaj.dndscheduler.engine.Health.check(ctx)
        }
    }

    /** Runs a change in the background, re-plans, then refreshes the UI. [done] runs on the main thread. */
    private fun <T> launchAction(reason: String?, block: suspend () -> T, done: ((T) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.Default) {
            val r = block()
            if (reason != null) FocusEngine.reconcile(ctx, reason)
            tick.value++
            if (done != null) withContext(Dispatchers.Main) { done(r) }
        }
    }

    fun saveSchedule(s: DndSchedule) = launchAction("save", {
        if (s.id == 0L) db.dndDao().insert(s) else db.dndDao().update(s.copy(skipUntil = 0))
    })

    fun setEnabled(id: Long, enabled: Boolean) = launchAction("toggle", { db.dndDao().setEnabled(id, enabled) })

    /** Soft delete so the snackbar can undo it. */
    fun delete(id: Long) = launchAction("delete", { db.dndDao().setDeleted(id, true) })
    fun undoDelete(id: Long) = launchAction("undo", { db.dndDao().setDeleted(id, false) })
    fun purgeDeleted() = viewModelScope.launch(Dispatchers.Default) { db.dndDao().purgeDeleted() }

    fun duplicate(s: DndSchedule, copyName: String) = launchAction("duplicate", {
        db.dndDao().insert(s.copy(id = 0, name = copyName, skipUntil = 0))
    })

    fun skipNext(id: Long, done: (QuietWindow?) -> Unit = {}) = launchAction(null, { FocusActions.skipNext(ctx, id) }, done)
    fun clearSkip(id: Long) = launchAction(null, { FocusActions.clearSkip(ctx, id) })
    fun setMaster(v: Boolean) = launchAction(null, { FocusActions.setMaster(ctx, v) })

    fun startQuick(minutes: Int?, mode: FocusMode? = null, done: (Instant?) -> Unit = {}) =
        launchAction(null, { FocusActions.startQuick(ctx, minutes, mode); prefs.current.quick?.until }, done)

    fun startAtMosque(done: (Instant?) -> Unit = {}) = launchAction(null, { FocusActions.startAtMosque(ctx) }, done)

    fun startUntilAlarm(done: (Instant?) -> Unit) = launchAction(null, {
        if (FocusActions.startUntilAlarm(ctx)) prefs.current.quick?.until else null
    }, done)

    fun extendQuick(minutes: Int, done: (Instant?) -> Unit = {}) =
        launchAction(null, { FocusActions.extendQuick(ctx, minutes); prefs.current.quick?.until }, done)

    /** Returns (via [done]) the moment a paused schedule would end, or null. */
    fun endNow(done: (Instant?) -> Unit = {}) = launchAction(null, { FocusActions.endNow(ctx) }, done)
    fun resumeAfterPause() = launchAction(null, { FocusActions.resume(ctx) })

    fun nextAlarm(): Long? = FocusActions.nextAlarm(ctx)

    /** "+10 min" on a running prayer, schedule or Quick Focus. [done] gets the new end, or null if it couldn't. */
    fun extendCurrent(minutes: Int, done: (Instant?) -> Unit = {}) = launchAction(null, {
        if (FocusActions.extendCurrent(ctx, minutes)) FocusStatus.load(ctx).state?.until else null
    }, done)

    // ---- 4.0 reliability ----
    fun setPreciseTiming(v: Boolean) { prefs.setPreciseTiming(v); launchAction("settings", {}) }
    fun setAutostartDone(v: Boolean) { prefs.setAutostartDone(v); refreshPermissions() }
    fun setRecentsLockDone(v: Boolean) { prefs.setRecentsLockDone(v); refreshPermissions() }
    fun modeDisabledLabel(): String = prefs.modeDisabledLabel
    fun clearModeWarning() { prefs.modeDisabledLabel = ""; refreshPermissions(); launchAction("app", {}) }

    /** The log and setup as plain text, to send to the developer. */
    fun reliabilityReport(done: (String) -> Unit) = launchAction(null, {
        com.emtiaj.dndscheduler.engine.ReliabilityLog.report(ctx, com.emtiaj.dndscheduler.engine.ReliabilityLog(ctx).recent(), com.emtiaj.dndscheduler.engine.Health.check(ctx))
    }, done)

    // ---- 4.0 quiet modes ----
    fun setPeople(p: com.emtiaj.dndscheduler.data.PeopleRules) { prefs.setPeople(p); launchAction("settings", {}) }
    fun setCalm(c: com.emtiaj.dndscheduler.data.CalmScreen) { prefs.setCalm(c); launchAction("settings", {}) }
    fun setWeeklySummary(v: Boolean) = prefs.setWeeklySummary(v)

    fun clearHistory() = viewModelScope.launch(Dispatchers.Default) { db.usageDao().clear() }

    // ---- settings ----
    // Saved straight away on the calling (main) thread so fast taps never read a stale value,
    // then the engine re-plans in the background.
    fun updatePrayer(cfg: com.emtiaj.dndscheduler.engine.PrayerConfig) {
        prefs.setPrayer(cfg)
        launchAction("prayer", {})
    }
    fun setTheme(v: com.emtiaj.dndscheduler.data.ThemeMode) = prefs.setTheme(v)
    fun setDynamic(v: Boolean) = prefs.setDynamic(v)
    fun setHaptics(v: Boolean) = prefs.setHaptics(v)
    fun setNotify(v: Boolean) = prefs.setNotify(v)
    fun setQuickDefaultMode(v: FocusMode) = prefs.setQuickDefaultMode(v)
    fun setTileMinutes(v: Int) {
        prefs.setTileMinutes(v)
        launchAction("tile", {})
    }
    /** Set when the guided Salah setup should open (after first run with prayer picked). */
    private val _pendingSalahWizard = MutableStateFlow(false)
    val pendingSalahWizard = _pendingSalahWizard.asStateFlow()
    fun requestSalahWizard() { _pendingSalahWizard.value = true }
    fun consumeSalahWizard() { _pendingSalahWizard.value = false }
    /** Opens the Salah tab on its Setup part (from Settings search). */
    private val _pendingSalahSetup = MutableStateFlow(false)
    val pendingSalahSetup = _pendingSalahSetup.asStateFlow()
    fun requestSalahSetup() { _pendingSalahSetup.value = true }
    fun consumeSalahSetup() { _pendingSalahSetup.value = false }

    fun finishOnboarding() {
        prefs.setOnboardingDone()
        prefs.setSeenVersion(WHATS_NEW_VERSION)
        launchAction("onboarding", {})
    }
    fun markWhatsNewSeen() = prefs.setSeenVersion(WHATS_NEW_VERSION)

    // ---- v3 features ----
    fun setCharging(c: com.emtiaj.dndscheduler.data.ChargingSleep) {
        prefs.setCharging(c)
        launchAction("charging-settings", { com.emtiaj.dndscheduler.engine.BackgroundJobs.sync(ctx, prefs, replace = true) })
    }
    fun setCalendar(c: com.emtiaj.dndscheduler.data.CalendarQuiet) {
        prefs.setCalendar(c)
        launchAction("calendar-settings", {})
    }
    fun setTimerDefaults(t: com.emtiaj.dndscheduler.data.TimerDefaults) = prefs.setTimerDefaults(t)
    fun startTimer(done: (Boolean) -> Unit = {}) = launchAction(null, { FocusActions.startTimer(ctx) }, done)
    fun stopTimer() = launchAction(null, { FocusActions.stopTimer(ctx) })
    fun setVacation(until: Long, keepPrayer: Boolean) = launchAction(null, { FocusActions.setVacation(ctx, until, keepPrayer) })
    fun setWindDown(w: com.emtiaj.dndscheduler.data.WindDown) {
        prefs.setWindDown(w)
        launchAction("winddown", {})
    }
    fun finishTutorial() = prefs.setTutorialDone(true)
    fun replayTutorial() = prefs.setTutorialDone(false)

    /** Backup as JSON text. */
    fun exportBackup(done: (String) -> Unit) = launchAction(null, { com.emtiaj.dndscheduler.data.Backup.export(ctx) }, done)

    /** Restores a backup. [done] gets the number of schedules restored, or -1 if the file was not a backup. */
    fun importBackup(json: String, done: (Int) -> Unit) = launchAction("restore", { com.emtiaj.dndscheduler.data.Backup.import(ctx, json) }, done)

    fun conflicts(candidate: DndSchedule): List<DndSchedule> =
        FocusPlanner.conflictsWith(candidate, schedules.value, ZoneId.systemDefault(), Instant.now())

    companion object {
        /** Bump when there is something new to show in the "What's new" sheet. */
        const val WHATS_NEW_VERSION = 7
    }
}
