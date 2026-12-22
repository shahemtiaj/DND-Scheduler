package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Assume
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalTime

/**
 * Renders the main screens to PNGs for design review.
 * Run: ./gradlew testDebugUnitTest --tests '*ScreenshotTest*' -Proborazzi.record=true
 * Output: app/build/outputs/roborazzi/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {
    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun onlyWhenRecording() {
        // Image renders are for design review; skip them in normal test runs.
        Assume.assumeTrue(System.getProperty("roborazzi.test.record") == "true")
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun seed() = runBlocking {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        nm.notificationPolicy = NotificationManager.Policy(
            NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS or NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS,
            NotificationManager.Policy.PRIORITY_SENDERS_STARRED, NotificationManager.Policy.PRIORITY_SENDERS_CONTACTS)
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Dhaka"))
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit(); Prefs.resetForTests()
        Prefs.get(ctx).setOnboardingDone(); Prefs.get(ctx).setSeenVersion(MainViewModel.WHATS_NEW_VERSION); Prefs.get(ctx).setTutorialDone(true); TestPerms.grant(ctx)
        val db = DndDatabase.get(ctx)
        val dao = db.dndDao()
        if (dao.getAll().isEmpty()) {
            val now = LocalTime.now()
            val h = now.hour
            dao.insert(DndSchedule(name = "Sleep", startHour = 23, startMinute = 0, endHour = 6, endMinute = 30, mode = FocusMode.PRIORITY.id, icon = "moon", color = 1))
            dao.insert(DndSchedule(name = "Office", startHour = (h + 23) % 24, startMinute = 0, endHour = (h + 2) % 24, endMinute = 30, days = DndSchedule.ALL_DAYS, mode = FocusMode.ALARMS.id, icon = "work", color = 0))
            dao.insert(DndSchedule(name = "Study", startHour = 19, startMinute = 30, endHour = 21, endMinute = 0, days = "6,7,1,2,3", mode = FocusMode.ALARMS.id, icon = "book", color = 2, isEnabled = false))
            dao.insert(DndSchedule(name = "Jumu'ah", startHour = 12, startMinute = 45, endHour = 14, endMinute = 0, days = "5", mode = FocusMode.SILENCE.id, icon = "mosque", color = 5))
            val day = 86_400_000L
            val t0 = System.currentTimeMillis()
            for (d in 0..12) {
                val start = t0 - d * day - 8 * 3_600_000L
                val len = (4 + (d * 37) % 5) * 3_600_000L + (d % 3) * 1_200_000L
                db.usageDao().insert(DndUsage(startTimeMillis = start, endTimeMillis = start + len, durationMillis = len, label = if (d % 2 == 0) "Sleep" else "Office", kind = DndUsage.KIND_SCHEDULE))
                if (d % 3 == 0) db.usageDao().insert(DndUsage(startTimeMillis = start + len, endTimeMillis = start + len + 3_600_000L, durationMillis = 3_600_000L, label = "Quick Focus", kind = DndUsage.KIND_QUICK))
                if (d % 2 == 1) db.usageDao().insert(DndUsage(startTimeMillis = start - 7_200_000L, endTimeMillis = start - 6_000_000L, durationMillis = 1_200_000L, label = "Asr", kind = DndUsage.KIND_PRAYER))
            }
        }
        Prefs.get(ctx).setPrayer(PrayerConfig(enabled = true, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT))
    }

    private fun shoot(name: String, onboarding: Boolean = false, before: suspend () -> Unit = {}, steps: () -> Unit = {}) {
        runBlocking { before() }
        val vm = MainViewModel(ctx as Application)
        compose.setContent { DNDSchedulerTheme { AppRoot(vm, startOnboarding = onboarding) } }
        Thread.sleep(1500); compose.waitForIdle()
        steps()
        Thread.sleep(800); compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun today() = shoot("01_today")
    @Test fun permissions() = shoot("42_permissions", before = { shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(false); Prefs.get(ctx).lastPermissionAsk = 0 })
    @Test @Config(qualifiers = "+bn") fun permissionsBangla() = shoot("42b_permissions_bn", before = { shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(false); Prefs.get(ctx).lastPermissionAsk = 0 })
    @Test fun salahTip() = shoot("44_salah_tip", before = { Prefs.get(ctx).salahTipShown = false; Prefs.get(ctx).setPrayer(com.emtiaj.dndscheduler.engine.PrayerConfig(enabled = false)) }) {
        compose.onNodeWithTag("tab-1").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("salah-master").performClick()
    }
    @Test @Config(qualifiers = "+bn") fun salahTipBangla() = shoot("44b_salah_tip_bn", before = { Prefs.get(ctx).salahTipShown = false; Prefs.get(ctx).setPrayer(com.emtiaj.dndscheduler.engine.PrayerConfig(enabled = false)) }) {
        compose.onNodeWithTag("tab-1").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("salah-master").performClick()
    }
    @Test @Config(qualifiers = "+bn-night") fun insightsBangla() = shoot("45_insights_bn") { compose.onNodeWithTag("tab-2").performClick() }
    @Test fun jamaatDialog() = shoot("43_jamaat_dialog") {
        compose.onNodeWithTag("tab-1").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("jamaat-fajr"))
        compose.onNodeWithTag("jamaat-fajr").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }
    @Test fun v3QuickOn() = shoot("20_quick_on", before = { com.emtiaj.dndscheduler.engine.FocusActions.startQuick(ctx, 45) })
    @Test fun v3External() = shoot("21_dnd_from_elsewhere", before = {
        com.emtiaj.dndscheduler.engine.FocusActions.setMaster(ctx, false)
        ctx.getSystemService(NotificationManager::class.java).setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    })
    @Test fun v3Paused() = shoot("22_paused", before = { com.emtiaj.dndscheduler.engine.FocusEngine.reconcile(ctx, "t"); com.emtiaj.dndscheduler.engine.FocusActions.endNow(ctx) })
    @Test fun v3NoAccess() = shoot("23_no_access", before = { shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(false) })
    @Test fun v3WhatsNew() = shoot("24_whats_new", before = { Prefs.get(ctx).setSeenVersion(0) })
    @Test fun v3Menu() = shoot("25_schedule_menu", steps = {
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("master-switch"))
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("More options")[0].performClick()
    })
    @Test @Config(qualifiers = "+night") fun v3QuickOnDark() = shoot("26_quick_on_dark", before = { com.emtiaj.dndscheduler.engine.FocusActions.startQuick(ctx, 45) })
    @Test @Config(qualifiers = "+bn") fun v3PausedBangla() = shoot("27_paused_bn", before = { com.emtiaj.dndscheduler.engine.FocusEngine.reconcile(ctx, "t"); com.emtiaj.dndscheduler.engine.FocusActions.endNow(ctx) })
    @Test @Config(qualifiers = "+bn") fun v3WhatsNewBangla() = shoot("28_whats_new_bn", before = { Prefs.get(ctx).setSeenVersion(0) })
    @Test @Config(qualifiers = "+night") fun todayDark() = shoot("02_today_dark")
    @Test fun editor() = shoot("03_editor") { compose.onNodeWithContentDescription("New schedule").performClick() }
    @Test fun insights() = shoot("04_insights") { compose.onNodeWithText("Insights").performClick() }
    @Test fun settings() = shoot("05_settings") { compose.onNodeWithText("Settings").performClick() }
    @Test fun prayer() = shoot("06_salah") { compose.onNodeWithTag("tab-1").performClick() }
    @Test fun prayerLower() = shoot("06b_salah_lower") {
        compose.onNodeWithTag("tab-1").performClick(); compose.waitForIdle(); Thread.sleep(500)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("salah-method"))
    }
    @Test @Config(qualifiers = "+night") fun prayerDark() = shoot("06c_salah_dark") { compose.onNodeWithTag("tab-1").performClick() }
    @Test @Config(qualifiers = "+bn") fun prayerBangla() = shoot("06d_salah_bn") { compose.onNodeWithTag("tab-1").performClick() }
    @Test fun ramadan() = shoot("30_ramadan", before = {
        Prefs.get(ctx).setPrayer(PrayerConfig(enabled = true, ramadan = com.emtiaj.dndscheduler.engine.RamadanMode.ON))
    }) { compose.onNodeWithTag("tab-1").performClick() }
    @Test fun ramadanHome() = shoot("31_ramadan_home", before = {
        Prefs.get(ctx).setPrayer(PrayerConfig(enabled = true, ramadan = com.emtiaj.dndscheduler.engine.RamadanMode.ON))
    }) { compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("next-prayer-card")) }
    @Test fun placeDialog() = shoot("32_place_dialog") {
        compose.onNodeWithTag("tab-1").performClick(); compose.waitForIdle(); Thread.sleep(400)
        compose.onNodeWithTag("salah-location").performClick(); compose.waitForIdle()
    }
    @Test fun timer() = shoot("33_timer", before = { com.emtiaj.dndscheduler.engine.FocusActions.startTimer(ctx) })
    @Test fun homeLower() = shoot("34_home_lower") {
        repeat(2) { compose.onNodeWithTag("screen-list").performTouchInput { swipeUp() }; compose.waitForIdle() }
    }
    @Test fun automations() = shoot("35_automations", before = {
        Prefs.get(ctx).setCharging(com.emtiaj.dndscheduler.data.ChargingSleep(enabled = true))
    }) {
        compose.onNodeWithText("Settings").performClick(); compose.waitForIdle(); Thread.sleep(400)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-automations"))
        compose.onNodeWithTag("open-automations").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }
    @Test fun calls() = shoot("36_important_calls") {
        compose.onNodeWithText("Settings").performClick(); compose.waitForIdle(); Thread.sleep(400)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-calls"))
        compose.onNodeWithTag("open-calls").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }
    @Test fun about() = shoot("37_about") {
        compose.onNodeWithText("Settings").performClick(); compose.waitForIdle(); Thread.sleep(400)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-about"))
        compose.onNodeWithTag("open-about").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }
    @Test fun aboutLower() = shoot("37b_about_lower") {
        compose.onNodeWithText("Settings").performClick(); compose.waitForIdle(); Thread.sleep(400)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-about"))
        compose.onNodeWithTag("open-about").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); compose.waitForIdle(); Thread.sleep(400)
        repeat(3) { compose.onNodeWithTag("screen-list").performTouchInput { swipeUp() }; compose.waitForIdle() }
    }
    @Test @Config(qualifiers = "+night") fun aboutDark() = shoot("37c_about_dark") {
        compose.onNodeWithText("Settings").performClick(); compose.waitForIdle(); Thread.sleep(400)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-about"))
        compose.onNodeWithTag("open-about").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }
    @Test fun tutorial1() = shoot("38_tutorial_1", before = { Prefs.get(ctx).setTutorialDone(false) })
    @Test fun tutorial2() = shoot("38_tutorial_2", before = { Prefs.get(ctx).setTutorialDone(false) }) { compose.onNodeWithTag("tutorial-next").performClick() }
    @Test fun tutorial3() = shoot("38_tutorial_3", before = { Prefs.get(ctx).setTutorialDone(false) }) {
        compose.onNodeWithTag("tutorial-next").performClick(); compose.waitForIdle(); compose.onNodeWithTag("tutorial-next").performClick()
    }
    @Test fun tutorial4() = shoot("38_tutorial_4", before = { Prefs.get(ctx).setTutorialDone(false) }) {
        repeat(3) { compose.onNodeWithTag("tutorial-next").performClick(); compose.waitForIdle() }
    }
    @Test @Config(qualifiers = "+bn") fun tutorialBangla() = shoot("38_tutorial_bn", before = { Prefs.get(ctx).setTutorialDone(false) }) { compose.onNodeWithTag("tutorial-next").performClick() }
    @Test fun vacation() = shoot("39_vacation_dialog") { compose.onNodeWithTag("action-vacation").performClick() }
    @Test fun vacationOn() = shoot("40_vacation_on", before = {
        com.emtiaj.dndscheduler.engine.FocusActions.setVacation(ctx, System.currentTimeMillis() + 3 * 86_400_000L, true)
        Prefs.get(ctx).setCharging(com.emtiaj.dndscheduler.data.ChargingSleep(enabled = true))
    })
    @Test @Config(qualifiers = "+bn") fun settingsBangla() = shoot("41_settings_bn") { compose.onNodeWithText("সেটিংস").performClick() }
    @Test fun todaySchedules() = shoot("10_today_schedules") {
        compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.85f, endY = top + 100f, durationMillis = 400) }
    }
    @Test fun editorLower() = shoot("11_editor_lower") {
        compose.onNodeWithContentDescription("New schedule").performClick(); compose.waitForIdle(); Thread.sleep(500)
        compose.onNodeWithText("Starts").performClick(); compose.waitForIdle()
    }
    @Test fun onboarding() = shoot("07_onboarding", onboarding = true)
    @Test @Config(qualifiers = "+bn") fun todayBangla() = shoot("08_today_bn")
    @Test @Config(qualifiers = "+night") fun insightsDark() = shoot("09_insights_dark") { compose.onNodeWithText("Insights").performClick() }
}
