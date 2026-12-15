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
import com.emtiaj.dndscheduler.engine.FocusState
import com.emtiaj.dndscheduler.engine.QuietSource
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

data class TimelineUi(
    val now: Instant = Instant.now(),
    val windows: List<QuietWindow> = emptyList(),
    val state: FocusState? = null,
    val next: QuietWindow? = null,
    val pausedByUser: Boolean = false,
    val systemDndOn: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication()
    private val db = DndDatabase.get(app)
    private val prefs = Prefs.get(app)

    val settings: StateFlow<AppSettings> = prefs.settings

    val schedules: StateFlow<List<DndSchedule>> =
        db.dndDao().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val usage: StateFlow<List<DndUsage>> =
        db.usageDao().observeSince(System.currentTimeMillis() - 35L * 86_400_000)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _permissions = MutableStateFlow(Permissions())
    val permissions = _permissions.asStateFlow()

    private val tick = MutableStateFlow(0L)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val timeline: StateFlow<TimelineUi> = combine(schedules, settings, tick) { _, _, t -> t }
        .mapLatest {
            withContext(Dispatchers.Default) {
                val now = Instant.now()
                val ws = FocusEngine.timeline(ctx, now)
                val raw = FocusPlanner.stateAt(ws, now)
                val paused = raw != null && raw.primary.source != QuietSource.QUICK && prefs.overrideUntil > now.toEpochMilli()
                TimelineUi(
                    now = now,
                    windows = ws,
                    state = if (paused) null else raw,
                    next = FocusPlanner.nextWindow(ws, now),
                    pausedByUser = paused,
                    systemDndOn = DndController(ctx).isDndOn,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, TimelineUi())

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
            while (true) { delay(30_000); tick.value++ }
        }
        refreshPermissions()
    }

    override fun onCleared() {
        runCatching { ctx.unregisterReceiver(filterReceiver) }
    }

    fun refresh() {
        refreshPermissions()
        tick.value++
    }

    fun refreshPermissions() {
        _permissions.value = Permissions(
            dnd = DndController(ctx).hasAccess,
            exactAlarms = DndController.canScheduleExact(ctx),
            notifications = DndController.canPostNotifications(ctx),
            battery = DndController.ignoresBatteryOptimizations(ctx),
        )
    }

    /** Runs a change, then re-plans so the phone matches right away. */
    private fun act(reason: String, block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            block()
            FocusEngine.reconcile(ctx, reason)
            tick.value++
        }
    }

    fun saveSchedule(s: DndSchedule) = act("save") {
        if (s.id == 0L) db.dndDao().insert(s) else db.dndDao().update(s.copy(skipUntil = 0))
    }

    fun setEnabled(id: Long, enabled: Boolean) = act("toggle") { db.dndDao().setEnabled(id, enabled) }

    /** Soft delete so the snackbar can undo it. */
    fun delete(id: Long) = act("delete") { db.dndDao().setDeleted(id, true) }
    fun undoDelete(id: Long) = act("undo") { db.dndDao().setDeleted(id, false) }
    fun purgeDeleted() = viewModelScope.launch(Dispatchers.Default) { db.dndDao().purgeDeleted() }

    fun duplicate(s: DndSchedule, copyName: String) = act("duplicate") {
        db.dndDao().insert(s.copy(id = 0, name = copyName, skipUntil = 0))
    }

    fun skipNext(id: Long) = viewModelScope.launch(Dispatchers.Default) { FocusActions.skipNext(ctx, id); tick.value++ }
    fun clearSkip(id: Long) = viewModelScope.launch(Dispatchers.Default) { FocusActions.clearSkip(ctx, id); tick.value++ }
    fun setMaster(v: Boolean) = viewModelScope.launch(Dispatchers.Default) { FocusActions.setMaster(ctx, v); tick.value++ }

    fun startQuick(minutes: Int?, mode: FocusMode? = null) =
        viewModelScope.launch(Dispatchers.Default) { FocusActions.startQuick(ctx, minutes, mode); tick.value++ }

    fun startUntilAlarm(onNoAlarm: () -> Unit) = viewModelScope.launch(Dispatchers.Default) {
        if (!FocusActions.startUntilAlarm(ctx)) withContext(Dispatchers.Main) { onNoAlarm() }
        tick.value++
    }

    fun extendQuick(minutes: Int) = viewModelScope.launch(Dispatchers.Default) { FocusActions.extendQuick(ctx, minutes); tick.value++ }
    fun endNow() = viewModelScope.launch(Dispatchers.Default) { FocusActions.endNow(ctx); tick.value++ }
    fun resumeAfterPause() = act("resume") { prefs.overrideUntil = 0 }

    fun nextAlarm(): Long? = FocusActions.nextAlarm(ctx)

    fun clearHistory() = viewModelScope.launch(Dispatchers.Default) { db.usageDao().clear() }

    // settings passthroughs
    fun updatePrayer(cfg: com.emtiaj.dndscheduler.engine.PrayerConfig) = act("prayer") { prefs.setPrayer(cfg) }
    fun setTheme(v: com.emtiaj.dndscheduler.data.ThemeMode) = prefs.setTheme(v)
    fun setDynamic(v: Boolean) = prefs.setDynamic(v)
    fun setHaptics(v: Boolean) = prefs.setHaptics(v)
    fun setNotify(v: Boolean) = prefs.setNotify(v)
    fun setQuickDefaultMode(v: FocusMode) = prefs.setQuickDefaultMode(v)
    fun setTileMinutes(v: Int) = prefs.setTileMinutes(v)
    fun finishOnboarding() = act("onboarding") { prefs.setOnboardingDone() }

    fun conflicts(candidate: DndSchedule): List<DndSchedule> =
        FocusPlanner.conflictsWith(candidate, schedules.value, ZoneId.systemDefault(), Instant.now())
}
