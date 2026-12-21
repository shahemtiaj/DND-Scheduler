package com.emtiaj.dndscheduler

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.WheelTimePicker
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import com.emtiaj.dndscheduler.ui.today.TodayTags
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalTime

/**
 * Taps every button on the home screen and checks the phone really changed.
 * (The user reported "some buttons on the home screen don't work properly".)
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class TodayButtonsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val nm: NotificationManager get() = ctx.getSystemService(NotificationManager::class.java)
    private val prefs get() = Prefs.get(ctx)
    private val dndOn get() = nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
    private lateinit var office: DndSchedule

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun seed() = runBlocking {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        DndDatabase.resetForTests()
        Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        prefs.setQuick(null); prefs.managedFilter = 0; prefs.overrideUntil = 0
        prefs.setOnboardingDone(); prefs.setSeenVersion(MainViewModel.WHATS_NEW_VERSION); prefs.setTutorialDone(true); TestPerms.grant(ctx)
        val dao = DndDatabase.get(ctx).dndDao()
        // a schedule that is NOT running now, so the phone starts quiet-free
        val h = LocalTime.now().hour
        val id = dao.insert(DndSchedule(name = "Office", startHour = (h + 3) % 24, startMinute = 0, endHour = (h + 5) % 24, endMinute = 0, mode = FocusMode.ALARMS.id))
        office = dao.getById(id)!!
    }

    private fun launch() {
        val vm = MainViewModel(ctx as Application)
        compose.setContent { DNDSchedulerTheme { AppRoot(vm, startOnboarding = false) } }
        compose.waitForIdle()
    }

    private fun waitFor(what: String, cond: () -> Boolean) {
        try { compose.waitUntil(8_000) { cond() } } catch (e: Throwable) { throw AssertionError("Timed out waiting for: $what", e) }
        compose.waitForIdle()
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** Real touch tap (goes through hit testing, like a finger). */
    private fun tap(tag: String) {
        val inSheet = (tag.startsWith(TodayTags.QUICK_PREFIX) && tag != TodayTags.QUICK_END && !tag.startsWith(TodayTags.QUICK_EXTEND) &&
            tag != TodayTags.QUICK_START && tag != TodayTags.QUICK_MORE) || tag == TodayTags.TIMER || tag == TodayTags.VACATION
        if (inSheet && !exists("quick-row")) {
            // 4.0: every way to go quiet lives in a sheet behind "More".
            waitFor("quick card shown") { exists(TodayTags.QUICK_MORE) }
            compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag(TodayTags.QUICK_MORE)); compose.waitForIdle()
            compose.onNodeWithTag(TodayTags.QUICK_MORE, useUnmergedTree = true).performClick(); compose.waitForIdle()
        }
        if (inSheet && tag.startsWith(TodayTags.QUICK_PREFIX)) {
            waitFor("quick tiles shown") { exists("quick-row") }
            if (!exists(tag) && tag != TodayTags.QUICK_PREFIX + "alarm") {
                // tiles further right in the side-scrolling row aren't composed until scrolled to
                compose.onNodeWithTag("quick-row").performScrollToNode(hasTestTag(tag))
                compose.waitForIdle()
            }
        } else {
            waitFor("'$tag' shown") { exists(tag) }
        }
        compose.onNodeWithTag(tag, useUnmergedTree = true).performClick(); compose.waitForIdle()
    }

    /**
     * Click for rows lower in the list. In the 393×852 test window the bottom navigation
     * bar can sit on top of a freshly scrolled-to row, so send the click to the row itself.
     */
    private fun press(tag: String) {
        waitFor("'$tag' shown") { exists(tag) }
        compose.onNodeWithTag(tag, useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
    }

    private fun scrollTo(tag: String) {
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag(tag))
        compose.waitForIdle()
    }

    private fun seeText(text: String) = waitFor("text '$text'") {
        compose.onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    // ---------- Quick Focus tiles ----------

    @Test fun every_quick_tile_turns_dnd_on_and_end_turns_it_off() {
        launch()
        for (m in listOf(15, 30, 60, 120)) {
            tap(TodayTags.QUICK_PREFIX + m)
            waitFor("DND on after $m min tile") { dndOn && prefs.current.quick != null }
            seeText("Quiet for")
            tap(TodayTags.HERO_PRIMARY)                       // "End" on the status card
            waitFor("DND off after End") { !dndOn && prefs.current.quick == null }
        }
    }

    @Test fun no_end_tile_and_hero_end_button() {
        launch()
        tap(TodayTags.QUICK_PREFIX + "open")
        waitFor("Quick Focus with no end") { dndOn && prefs.current.quick != null && prefs.current.quick!!.until == null }
        seeText("Quiet until you turn it off")
        tap(TodayTags.QUICK_END)                          // End tile (no end time to extend)
        waitFor("off") { !dndOn }
        tap(TodayTags.QUICK_PREFIX + "open")
        waitFor("on again") { dndOn }
        tap(TodayTags.HERO_PRIMARY)                       // End on the status card
        waitFor("off again") { !dndOn }
    }

    @Test fun plus15_buttons_extend() {
        launch()
        tap(TodayTags.QUICK_PREFIX + 30)
        waitFor("on") { prefs.current.quick?.until != null }
        val first = prefs.current.quick!!.until!!
        tap(TodayTags.HERO_EXTEND)
        waitFor("hero +15") { prefs.current.quick!!.until == first.plusSeconds(900) }
        tap(TodayTags.QUICK_EXTEND)
        waitFor("tile +15") { prefs.current.quick!!.until == first.plusSeconds(1800) }
        seeText("Extended until")
        tap(TodayTags.QUICK_EXTEND + "-30")
        waitFor("tile +30") { prefs.current.quick!!.until == first.plusSeconds(3600) }
        tap(TodayTags.QUICK_EXTEND + "-60")
        waitFor("tile +1h") { prefs.current.quick!!.until == first.plusSeconds(7200) }
    }

    @Test fun until_alarm_tile_with_and_without_alarm() {
        launch()
        tap(TodayTags.QUICK_PREFIX + "alarm")
        seeText("No alarm is set")
        // set an alarm clock 3 hours from now
        val am = ctx.getSystemService(AlarmManager::class.java)
        val at = System.currentTimeMillis() + 3 * 3_600_000L
        val pi = PendingIntent.getActivity(ctx, 1, Intent(), PendingIntent.FLAG_IMMUTABLE)
        am.setAlarmClock(AlarmManager.AlarmClockInfo(at, pi), pi)
        tap(TodayTags.QUICK_PREFIX + "alarm")
        waitFor("quiet until alarm") { prefs.current.quick?.until?.toEpochMilli() == at }
        seeText("Quiet until your alarm")
    }

    @Test fun custom_tile_opens_dialog_and_starts() {
        launch()
        tap(TodayTags.QUICK_PREFIX + "custom")
        compose.onNodeWithText("Start").performClick()
        waitFor("custom quick 45 min") {
            val q = prefs.current.quick ?: return@waitFor false
            q.until != null && java.time.Duration.between(q.startedAt, q.until).toMinutes() == 45L
        }
        waitFor("dnd on") { dndOn }
    }

    // ---------- Status card ----------

    @Test fun turn_off_works_when_dnd_was_turned_on_elsewhere() {
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        launch()
        seeText("Do Not Disturb is on")
        tap(TodayTags.HERO_PRIMARY)
        waitFor("DND really off") { !dndOn }
    }

    @Test fun quick_focus_works_when_dnd_was_turned_on_elsewhere() {
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        launch()
        tap(TodayTags.QUICK_PREFIX + 30)
        waitFor("quick active") { prefs.current.quick != null }
        tap(TodayTags.HERO_PRIMARY)
        waitFor("DND off (v2 left it on)") { !dndOn }
    }

    @Test fun turn_off_now_pauses_schedule_then_resume() = runBlocking {
        val h = LocalTime.now().hour
        DndDatabase.get(ctx).dndDao().update(office.copy(startHour = (h + 23) % 24, endHour = (h + 2) % 24))
        FocusEngine.reconcile(ctx, "test")
        assertTrue(dndOn)
        launch()
        tap(TodayTags.HERO_PRIMARY)                       // "Turn off now"
        waitFor("paused + off") { !dndOn && prefs.overrideUntil > 0 }
        seeText("Paused until")
        seeText("Office paused")
        tap(TodayTags.HERO_PRIMARY)                       // "Resume schedule"
        waitFor("back on") { dndOn && prefs.overrideUntil == 0L }
    }

    @Test fun without_access_buttons_ask_for_it_instead_of_pretending() {
        shadowOf(nm).setNotificationPolicyAccessGranted(false)
        launch()
        compose.onNodeWithTag(TodayTags.ACCESS_ALLOW, useUnmergedTree = true).assertExists()
        tap(TodayTags.QUICK_PREFIX + 30)
        compose.onNodeWithTag(TodayTags.ACCESS_ALLOW + "-dialog").assertExists()
        assertEquals(null, prefs.current.quick)
    }

    // ---------- Schedules ----------

    @Test fun master_and_schedule_switches() {
        launch()
        scrollTo(TodayTags.MASTER)
        press(TodayTags.MASTER)
        waitFor("master off") { !prefs.current.masterEnabled }
        press(TodayTags.MASTER)
        waitFor("master on") { prefs.current.masterEnabled }
        scrollTo(TodayTags.SCHEDULE_SWITCH_PREFIX + office.id)
        press(TodayTags.SCHEDULE_SWITCH_PREFIX + office.id)
        waitFor("schedule off") { runBlocking { DndDatabase.get(ctx).dndDao().getById(office.id)!!.isEnabled } == false }
    }

    @Test fun more_menu_skip_duplicate_delete_undo_edit() {
        launch()
        val dao = DndDatabase.get(ctx).dndDao()
        scrollTo(TodayTags.SCHEDULE_MORE_PREFIX + office.id)

        press(TodayTags.SCHEDULE_MORE_PREFIX + office.id)
        compose.onNodeWithText("Skip next time").performClick()
        waitFor("skipped") { runBlocking { dao.getById(office.id)!!.skipUntil } > System.currentTimeMillis() }
        seeText("Skipping Office")

        press(TodayTags.SCHEDULE_MORE_PREFIX + office.id)
        compose.onNodeWithText("Don’t skip", substring = true, ignoreCase = true).let { n ->
            runCatching { n.performClick() }.onFailure { compose.onNodeWithText("Don't skip").performClick() }
        }
        waitFor("unskipped") { runBlocking { dao.getById(office.id)!!.skipUntil } == 0L }

        press(TodayTags.SCHEDULE_MORE_PREFIX + office.id)
        compose.onNodeWithText("Duplicate").performClick()
        waitFor("duplicated") { runBlocking { dao.getAll().size } == 2 }

        press(TodayTags.SCHEDULE_MORE_PREFIX + office.id)
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithText("Edit schedule").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        press(TodayTags.SCHEDULE_MORE_PREFIX + office.id)
        compose.onNodeWithText("Delete").performClick()
        waitFor("deleted") { runBlocking { dao.getAll().none { it.id == office.id } } }
        compose.onNodeWithText("Undo").performClick()
        waitFor("restored") { runBlocking { dao.getAll().any { it.id == office.id } } }
    }

    @Test fun skip_with_master_off_explains_why() {
        launch()
        scrollTo(TodayTags.MASTER)
        press(TodayTags.MASTER)
        waitFor("master off") { !prefs.current.masterEnabled }
        scrollTo(TodayTags.SCHEDULE_MORE_PREFIX + office.id)
        press(TodayTags.SCHEDULE_MORE_PREFIX + office.id)
        compose.onNodeWithText("Skip next time").performClick()
        seeText("Turn on Automatic schedules first")
    }

    @Test fun add_button_and_card_open_the_editor() {
        launch()
        tap(TodayTags.ADD)
        compose.onNodeWithText("New schedule").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        scrollTo(TodayTags.SCHEDULE_PREFIX + office.id)
        press(TodayTags.SCHEDULE_PREFIX + office.id)
        compose.onNodeWithText("Edit schedule").assertExists()
    }

    @Test fun prayer_card_opens_salah_tab() {
        prefs.setPrayer(PrayerConfig(enabled = true))
        launch()
        scrollTo("coming-prayer")
        press("coming-prayer")
        compose.waitForIdle(); Thread.sleep(600); compose.waitForIdle()
        waitFor("salah tab") { exists("salah-part") }
    }

    @Test fun focus_timer_starts_and_stops() {
        launch()
        tap(TodayTags.TIMER)
        waitFor("timer running and DND on") { prefs.current.timer != null && dndOn }
        waitFor("timer card shown") { exists("timer-card") }
        scrollTo(TodayTags.TIMER_STOP)
        press(TodayTags.TIMER_STOP)
        waitFor("timer stopped and DND off") { prefs.current.timer == null && !dndOn }
    }

    @Test fun vacation_pauses_a_running_schedule() = runBlocking {
        val dao = DndDatabase.get(ctx).dndDao()
        val h = LocalTime.now().hour
        dao.update(office.copy(startHour = (h + 23) % 24, endHour = (h + 2) % 24))
        com.emtiaj.dndscheduler.engine.FocusEngine.reconcile(ctx, "test")
        launch()
        waitFor("schedule on") { dndOn }
        tap(TodayTags.VACATION)
        compose.onNodeWithTag("vacation-confirm").performClick(); compose.waitForIdle()
        waitFor("paused and off") { prefs.current.vacationUntil > System.currentTimeMillis() && !dndOn }
    }

    @Test fun permission_sheet_shows_on_open_when_dnd_access_is_missing() {
        shadowOf(nm).setNotificationPolicyAccessGranted(false)
        launch()
        waitFor("sheet shown") { exists("permission-sheet") }
        assertFalse("tour waits for the sheet", exists("tutorial"))
        compose.onNodeWithTag("perm-continue").performClick(); compose.waitForIdle()
        waitFor("sheet closed") { !exists("permission-sheet") }
    }

    @Test fun no_permission_sheet_when_everything_is_allowed() {
        launch()
        Thread.sleep(500); compose.waitForIdle()
        assertFalse(exists("permission-sheet"))
    }

    @Test fun tutorial_shows_for_new_users_and_skip_ends_it() {
        prefs.setTutorialDone(false)
        launch()
        waitFor("tour shown") { exists("tutorial") }
        tap("tutorial-next")
        tap("tutorial-skip")
        waitFor("tour gone") { !exists("tutorial") && prefs.current.tutorialDone }
    }

    @Test fun whats_new_shows_once_for_updating_users() {
        prefs.setSeenVersion(0)
        launch()
        seeText("What’s new in 4.0")
        compose.onNodeWithTag("whats-new-ok").performClick()
        waitFor("seen saved") { prefs.current.seenVersion == MainViewModel.WHATS_NEW_VERSION }
    }

    // ---------- Editor time wheels (v2 bug: minutes jumped back after turning the hour wheel) ----------

    @Test fun time_wheels_keep_each_others_value() {
        var hour by mutableIntStateOf(9)
        var minute by mutableIntStateOf(0)
        compose.setContent {
            DNDSchedulerTheme {
                WheelTimePicker(hour, minute, is24h = true, amPm = "AM" to "PM", digits = { it }, onChange = { h, m -> hour = h; minute = m })
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("wheel-minute").performTouchInput { swipeUp(startY = centerY + 40f, endY = centerY - 80f, durationMillis = 600) }
        compose.waitForIdle(); Thread.sleep(500); compose.waitForIdle()
        val pickedMinute = minute
        assertNotEquals("minute wheel moved", 0, pickedMinute)
        compose.onNodeWithTag("wheel-hour").performTouchInput { swipeUp(startY = centerY + 40f, endY = centerY - 80f, durationMillis = 600) }
        compose.waitForIdle(); Thread.sleep(500); compose.waitForIdle()
        assertNotEquals("hour wheel moved", 9, hour)
        assertEquals("minute kept after turning hours", pickedMinute, minute)
    }
}
