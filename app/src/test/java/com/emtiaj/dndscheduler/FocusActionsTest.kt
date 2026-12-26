package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusStatus
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalTime

/**
 * The "button does nothing" cases from v2, run against the real engine with a
 * simulated Do Not Disturb switch.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FocusActionsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val nm: NotificationManager get() = ctx.getSystemService(NotificationManager::class.java)
    private val filter get() = nm.currentInterruptionFilter
    private val prefs get() = Prefs.get(ctx)

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun reset() = runBlocking {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        DndDatabase.resetForTests()
        Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        prefs.setQuick(null)
        prefs.managedFilter = 0
        prefs.overrideUntil = 0
        prefs.setMaster(true)
    }

    private suspend fun addRunningSchedule(mode: FocusMode = FocusMode.ALARMS): DndSchedule {
        val h = LocalTime.now().hour
        val s = DndSchedule(name = "Office", startHour = (h + 23) % 24, startMinute = 0, endHour = (h + 2) % 24, endMinute = 0, mode = mode.id)
        val id = DndDatabase.get(ctx).dndDao().insert(s)
        return s.copy(id = id)
    }

    /**
     * The main v2 bug behind "buttons don't work": the app starts Quick Focus from a
     * background thread, and the engine read a stale copy of the settings, so DND
     * often never switched on. Run it exactly like the app does.
     */
    @Test fun quickFocusFromBackgroundThreadReallyTurnsDndOn() = runBlocking {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { FocusActions.startQuick(ctx, 30, FocusMode.PRIORITY) }
        assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, filter)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { FocusActions.endNow(ctx) }
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, filter)
    }

    @Test fun masterSwitchFromBackgroundThreadTakesEffect() = runBlocking {
        addRunningSchedule()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { FocusEngine.reconcile(ctx, "t") }
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALARMS, filter)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { FocusActions.setMaster(ctx, false) }
        assertEquals("pausing all schedules turns DND off", NotificationManager.INTERRUPTION_FILTER_ALL, filter)
    }

    @Test fun quickFocusStartsAndEnds() = runBlocking {
        assertTrue(FocusActions.startQuick(ctx, 30, FocusMode.PRIORITY))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, filter)
        FocusActions.endNow(ctx)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, filter)
        assertNull(prefs.current.quick)
    }

    /** v2 bug: DND already on from Quick Settings → End did nothing. */
    @Test fun quickFocusTakesOverDndFromQuickSettings() = runBlocking {
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) // user turned DND on by hand
        FocusActions.startQuick(ctx, 30, FocusMode.ALARMS)
        assertEquals("Quick Focus applies its own level", NotificationManager.INTERRUPTION_FILTER_ALARMS, filter)
        FocusActions.endNow(ctx)
        assertEquals("End really turns DND off", NotificationManager.INTERRUPTION_FILTER_ALL, filter)
    }

    /** v2 bug: "Turn off now" left DND on when the app didn't switch it on. */
    @Test fun turnOffWorksForDndFromElsewhere() = runBlocking {
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        assertTrue(FocusStatus.load(ctx).externalDnd)
        FocusActions.endNow(ctx)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, filter)
    }

    @Test fun turnOffPausesScheduleAndUndoResumes() = runBlocking {
        addRunningSchedule()
        FocusEngine.reconcile(ctx, "test")
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALARMS, filter)

        val pausedUntil = FocusActions.endNow(ctx)
        assertNotNull(pausedUntil)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, filter)
        val st = FocusStatus.load(ctx)
        assertTrue(st.isPaused)
        assertNull(st.state)

        FocusActions.resume(ctx)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALARMS, filter)
    }

    /** v2 bug: the Quick Settings tile stayed "on" during a pause and tapping it did nothing. */
    @Test fun toggleDuringPauseStartsQuickFocus() = runBlocking {
        addRunningSchedule()
        FocusEngine.reconcile(ctx, "test")
        FocusActions.endNow(ctx)
        assertFalse(FocusStatus.load(ctx).anyQuiet)
        assertTrue(FocusActions.toggle(ctx))       // turns on
        assertTrue(FocusStatus.load(ctx).isQuick)
        assertTrue(nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
        assertFalse(FocusActions.toggle(ctx))      // turns off again
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, filter)
    }

    @Test fun skipCurrentTurnsOffAndUnskipRestores() = runBlocking {
        val s = addRunningSchedule()
        FocusEngine.reconcile(ctx, "test")
        val skipped = FocusActions.skipNext(ctx, s.id)
        assertNotNull(skipped)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, filter)
        FocusActions.clearSkip(ctx, s.id)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALARMS, filter)
    }

    @Test fun skipWithAutomaticSchedulesOffFindsNothing() = runBlocking {
        val s = addRunningSchedule()
        FocusActions.setMaster(ctx, false)
        assertNull(FocusActions.skipNext(ctx, s.id))
    }

    @Test fun noAccessNeverPretends() = runBlocking {
        shadowOf(nm).setNotificationPolicyAccessGranted(false)
        assertFalse(FocusActions.startQuick(ctx, 30))
        assertFalse(FocusStatus.load(ctx).hasAccess)
    }

    @Test fun extendMovesEndBy15Minutes() = runBlocking {
        FocusActions.startQuick(ctx, 30)
        val before = prefs.current.quick!!.until!!
        FocusActions.extendQuick(ctx, 15)
        assertEquals(before.plusSeconds(15 * 60), prefs.current.quick!!.until)
    }

    /** v2 bug: fast taps on +/− in Salah Silence were lost. Settings are now saved straight away. */
    @Test fun prayerSettingsSaveImmediately() {
        prefs.setPrayer(PrayerConfig(enabled = true, delayMinutes = 10))
        prefs.setPrayer(prefs.current.prayer.copy(delayMinutes = prefs.current.prayer.delayMinutes + 5))
        prefs.setPrayer(prefs.current.prayer.copy(delayMinutes = prefs.current.prayer.delayMinutes + 5))
        assertEquals(20, prefs.current.prayer.delayMinutes)
    }
}
