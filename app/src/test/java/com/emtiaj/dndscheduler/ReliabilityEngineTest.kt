package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.AlarmScheduler
import com.emtiaj.dndscheduler.engine.Extensions
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusPlanner
import com.emtiaj.dndscheduler.engine.ModeGroup
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.engine.ReliabilityLog
import com.emtiaj.dndscheduler.engine.RuleKey
import com.emtiaj.dndscheduler.engine.ZenModes
import com.emtiaj.dndscheduler.engine.group
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.model.ReliabilityEvent
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalTime

/**
 * The 4.0 engine against a phone that behaves like the real one. Each test is one of the
 * ways prayer silence went wrong in 3.0.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ReliabilityEngineTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val nm: NotificationManager get() = ctx.getSystemService(NotificationManager::class.java)
    private val prefs get() = Prefs.get(ctx)
    private lateinit var zen: FakeZen

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun reset() = runBlocking {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        DndDatabase.resetForTests()
        Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        prefs.setMaster(true)
        zen = FakeZen()
        ZenModes.override = { zen }
        FocusEngine.confirmSteps = listOf(0L)
    }

    @After fun clear() { ZenModes.override = null }

    private suspend fun schedule(mode: FocusMode = FocusMode.ALARMS, icon: String = "work", running: Boolean = true): DndSchedule {
        val h = LocalTime.now().hour
        val start = if (running) (h + 23) % 24 else (h + 3) % 24
        val s = DndSchedule(name = "Office", startHour = start, startMinute = 0, endHour = (start + 3) % 24, endMinute = 0, mode = mode.id, icon = icon)
        val id = DndDatabase.get(ctx).dndDao().insert(s)
        return s.copy(id = id)
    }

    private suspend fun log() = ReliabilityLog(ctx).recent()
    private suspend fun types() = log().map { it.type }

    @Test fun windowStartTurnsOnTheAppsOwnModeAndLogsIt() = runBlocking {
        schedule(FocusMode.ALARMS)
        FocusEngine.reconcile(ctx, "alarm")
        assertTrue(zen.isOn(FocusMode.ALARMS))
        assertEquals(RuleKey(ModeGroup.FOCUS, FocusMode.ALARMS).encode(), prefs.activeRule)
        assertEquals("the classic switch is not touched", NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
        val e = log().single()
        assertEquals(ReliabilityEvent.STARTED, e.type)
        assertEquals("Office", e.label)
        assertTrue("planned time is the window start", e.plannedAt in 1..e.ranAt)
        assertTrue("a one-minute check is planned", prefs.verifyAt > System.currentTimeMillis())
    }

    /** 3.0: Xiaomi reported "Alarms only" as "Priority", the app thought you changed it, and never ended the window. */
    @Test fun differentFilterReportedBackNoLongerStopsTheEnd() = runBlocking {
        zen.reportsAlarmsAsPriority = true
        val s = schedule(FocusMode.ALARMS)
        FocusEngine.reconcile(ctx, "alarm")
        FocusEngine.reconcile(ctx, AlarmScheduler.KIND_CHECK)
        assertTrue("still managed after the check", prefs.activeRule.isNotEmpty())
        assertFalse(types().contains(ReliabilityEvent.TURNED_OFF_BY_YOU))
        // The window ends.
        DndDatabase.get(ctx).dndDao().setEnabled(s.id, false)
        FocusEngine.reconcile(ctx, "alarm")
        assertFalse("DND is off at the end", zen.quiet)
        assertEquals("", prefs.activeRule)
        assertEquals(ReliabilityEvent.ENDED, log().first().type)
    }

    @Test fun turningItOffByHandSkipsOnlyThisWindow() = runBlocking {
        schedule(FocusMode.PRIORITY)
        FocusEngine.reconcile(ctx, "alarm")
        zen.personTurnsDndOff()
        FocusEngine.reconcile(ctx, AlarmScheduler.KIND_CHECK)
        assertFalse(zen.quiet)
        assertEquals("", prefs.activeRule)
        assertTrue("paused until the window ends", prefs.overrideUntil > System.currentTimeMillis())
        assertEquals(ReliabilityEvent.TURNED_OFF_BY_YOU, log().first().type)
        // Later wake-ups don't switch it back on.
        FocusEngine.reconcile(ctx, "safety-net")
        assertFalse(zen.quiet)
    }

    /** 3.0 left everything alone when DND was already on; the window then never ended cleanly. */
    @Test fun ownDndAlreadyOnStillGetsAWindowThatEndsAndLeavesYoursAlone() = runBlocking {
        zen.manualFilter = NotificationManager.INTERRUPTION_FILTER_PRIORITY
        val s = schedule(FocusMode.ALARMS)
        FocusEngine.reconcile(ctx, "alarm")
        assertTrue(prefs.activeRule.isNotEmpty())
        assertEquals("DND was already on", log().single().detail)
        DndDatabase.get(ctx).dndDao().setEnabled(s.id, false)
        FocusEngine.reconcile(ctx, "alarm")
        assertTrue(zen.active.isEmpty())
        assertEquals("your own DND stays", NotificationManager.INTERRUPTION_FILTER_PRIORITY, zen.currentFilter())
    }

    @Test fun rebootInTheMiddleOfAPrayerPutsTheModeBack() = runBlocking {
        schedule()
        FocusEngine.reconcile(ctx, "alarm")
        zen.reboot()
        FocusEngine.reconcile(ctx, "boot")
        assertTrue(zen.quiet)
        assertEquals(ReliabilityEvent.FIXED, log().first().type)
    }

    @Test fun aPhoneThatIgnoresModesFallsBackToTheClassicSwitch() = runBlocking {
        zen.ignoresModes = true
        schedule(FocusMode.ALARMS)
        FocusEngine.reconcile(ctx, "alarm")
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALARMS, nm.currentInterruptionFilter)
        assertEquals(ZenModes.appVersion(ctx), prefs.modesBrokenOnVersion)
        assertTrue(types().containsAll(listOf(ReliabilityEvent.FALLBACK, ReliabilityEvent.STARTED)))
        assertFalse(ZenModes.inUse(ctx, prefs, zen))
    }

    @Test fun aModeSwitchedOffInPhoneSettingsIsRespectedAndReported() = runBlocking {
        val key = RuleKey(ModeGroup.FOCUS, FocusMode.ALARMS)
        val id = zen.ensure(key)!!
        zen.enabled[id] = false
        schedule(FocusMode.ALARMS)
        FocusEngine.reconcile(ctx, "alarm")
        assertFalse(zen.quiet)
        assertEquals("no fallback: the person chose this", 0, prefs.modesBrokenOnVersion)
        assertTrue(prefs.modeDisabledLabel.isNotEmpty())
        assertEquals(ReliabilityEvent.MODE_DISABLED, log().single().type)
        FocusEngine.reconcile(ctx, "safety-net")
        assertEquals("logged once per window", 1, log().size)
    }

    @Test fun overlappingWindowsSwitchBetweenModesWithoutAGap() = runBlocking {
        schedule(FocusMode.PRIORITY, icon = "moon")
        FocusEngine.reconcile(ctx, "alarm")
        assertEquals(RuleKey(ModeGroup.SLEEP, FocusMode.PRIORITY).encode(), prefs.activeRule)
        schedule(FocusMode.SILENCE, icon = "work")
        FocusEngine.reconcile(ctx, "alarm")
        assertEquals(setOf(RuleKey(ModeGroup.FOCUS, FocusMode.SILENCE)), zen.active)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_NONE, zen.currentFilter())
    }

    @Test fun quickFocusUsesTheModeAndEndNowTurnsItOff() = runBlocking {
        FocusActions.startQuick(ctx, 30, FocusMode.PRIORITY)
        assertTrue(zen.quiet)
        FocusActions.endNow(ctx)
        assertFalse(zen.quiet)
        assertEquals(listOf(ReliabilityEvent.ENDED, ReliabilityEvent.STARTED), types())
        assertTrue("taps have no planned time", log().all { it.plannedAt == 0L })
    }

    @Test fun plusTenMinutesExtendsOnlyTheRunningWindow() = runBlocking {
        schedule()
        FocusEngine.reconcile(ctx, "alarm")
        val before = FocusPlanner.stateAt(FocusEngine.timeline(ctx), Instant.now())!!.until!!
        assertTrue(FocusActions.extendCurrent(ctx, 10))
        val after = FocusPlanner.stateAt(FocusEngine.timeline(ctx), Instant.now())!!.until!!
        assertEquals(600, after.epochSecond - before.epochSecond)
        // Tomorrow's window keeps its normal length.
        val tomorrow = FocusEngine.timeline(ctx).filter { it.source == QuietSource.SCHEDULE && it.start.isAfter(Instant.now().plusSeconds(3600)) }.first()
        assertEquals(3 * 3600L, tomorrow.end.epochSecond - tomorrow.start.epochSecond)
    }

    @Test fun plusTenStopsAtTwoHours() = runBlocking {
        schedule()
        repeat(12) { assertTrue(FocusActions.extendCurrent(ctx, 10)) }
        assertFalse(FocusActions.extendCurrent(ctx, 10))
    }

    @Test fun strayModesAreSwitchedOffOnChecks() = runBlocking {
        val stray = RuleKey(ModeGroup.PRAYER, FocusMode.PRIORITY)
        zen.setActive(stray, zen.ensure(stray)!!, true)
        FocusEngine.reconcile(ctx, "boot")
        assertTrue(zen.active.isEmpty())
    }

    @Test fun nextThreeChangesAreAllPlanned() = runBlocking {
        schedule(running = true)
        schedule(running = false)
        val changes = FocusEngine.upcomingChanges(FocusEngine.timeline(ctx), Instant.now(), prefs)
        assertEquals(3, changes.size)
        assertEquals(changes.sorted(), changes)
        assertNotEquals(changes[0], changes[1])
    }

    @Test fun comingFrom30MidWindowHandsTheClassicSwitchBack() = runBlocking {
        // 3.0 had switched DND on with the classic switch.
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
        prefs.managedFilter = NotificationManager.INTERRUPTION_FILTER_ALARMS
        prefs.sessionStart = System.currentTimeMillis() - 600_000
        schedule(FocusMode.ALARMS)
        FocusEngine.reconcile(ctx, "updated")
        assertEquals(0, prefs.managedFilter)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
        assertTrue(zen.isOn(FocusMode.ALARMS))
    }

    @Test fun noAccessIsLoggedOncePerWindow() = runBlocking {
        shadowOf(nm).setNotificationPolicyAccessGranted(false)
        schedule()
        FocusEngine.reconcile(ctx, "alarm")
        FocusEngine.reconcile(ctx, "safety-net")
        assertEquals(listOf(ReliabilityEvent.NO_ACCESS), types())
    }

    @Test fun windowsMapToTheRightMode() {
        fun w(src: QuietSource, icon: String = "work") = QuietWindow(Instant.EPOCH, Instant.EPOCH.plusSeconds(60), FocusMode.PRIORITY, src, "x", icon = icon)
        assertEquals(ModeGroup.PRAYER, w(QuietSource.PRAYER).group())
        assertEquals(ModeGroup.SLEEP, w(QuietSource.SCHEDULE, "moon").group())
        assertEquals(ModeGroup.SLEEP, w(QuietSource.CHARGING).group())
        assertEquals(ModeGroup.FOCUS, w(QuietSource.SCHEDULE, "book").group())
        assertEquals(ModeGroup.FOCUS, w(QuietSource.QUICK).group())
        val k = RuleKey(ModeGroup.PRAYER, FocusMode.SILENCE)
        assertEquals(k, RuleKey.decode(k.encode()))
    }

    @Test fun extensionKeysSurviveRoundTrip() {
        val m = mapOf("PRAYER:0:1700000000" to 10, "SCHEDULE:4:1700003600" to 20)
        assertEquals(m, Extensions.parse(Extensions.encode(m)))
    }

    @Test fun reportListsEveryChange() = runBlocking {
        schedule()
        FocusEngine.reconcile(ctx, "alarm")
        val text = ReliabilityLog.report(ctx, log(), emptyList())
        assertTrue(text.contains("START  Office  (alarm)"))
    }
}
