package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerTiming
import com.emtiaj.dndscheduler.engine.SeasonSet
import com.emtiaj.dndscheduler.engine.Seasons
import com.emtiaj.dndscheduler.engine.ZenModes
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.model.ReliabilityEvent
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume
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
 * 4.0 screens for design review.
 * Run: ./gradlew testDebugUnitTest --tests '*V4Shots*' -Proborazzi.record=true
 * Output: app/build/outputs/roborazzi/v4/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class V4Shots {
    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun onlyWhenRecording() {
        Assume.assumeTrue(System.getProperty("roborazzi.test.record") == "true")
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = Prefs.get(ctx)

    @Before fun seed() = runBlocking {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Dhaka"))
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit(); Prefs.resetForTests()
        prefs.setOnboardingDone(); prefs.setSeenVersion(MainViewModel.WHATS_NEW_VERSION); prefs.setTutorialDone(true); TestPerms.grant(ctx)
        prefs.setupNudgeDismissed = System.currentTimeMillis()
        org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val db = DndDatabase.get(ctx)
        val dao = db.dndDao()
        val h = LocalTime.now().hour
        dao.insert(DndSchedule(name = "Sleep", startHour = 23, startMinute = 0, endHour = 6, endMinute = 30, mode = FocusMode.PRIORITY.id, icon = "moon", color = 1))
        dao.insert(DndSchedule(name = "Office", startHour = (h + 23) % 24, startMinute = 0, endHour = (h + 2) % 24, endMinute = 30, days = DndSchedule.ALL_DAYS, mode = FocusMode.ALARMS.id, icon = "work", color = 0))
        dao.insert(DndSchedule(name = "Study", startHour = 19, startMinute = 30, endHour = 21, endMinute = 0, days = "6,7,1,2,3", mode = FocusMode.ALARMS.id, icon = "book", color = 2, isEnabled = false))
        val day = 86_400_000L
        val t0 = System.currentTimeMillis()
        for (d in 0..6) {
            val start = t0 - d * day - 8 * 3_600_000L
            db.usageDao().insert(DndUsage(startTimeMillis = start, endTimeMillis = start + 4 * 3_600_000L, durationMillis = 4 * 3_600_000L, label = "Office", kind = DndUsage.KIND_SCHEDULE))
            db.usageDao().insert(DndUsage(startTimeMillis = start - 7_200_000L, endTimeMillis = start - 5_400_000L, durationMillis = 1_800_000L, label = "Asr", kind = DndUsage.KIND_PRAYER))
        }
        // A realistic log: on time, one late start, a fix, and a hand turn-off.
        val log = db.reliabilityDao()
        val names = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
        for (d in 0..2) for ((i, n) in names.withIndex()) {
            val planned = t0 - d * day - (10 - i * 2) * 3_600_000L
            val delay = if (d == 1 && i == 2) 190_000L else (2_000L + i * 700)
            log.insert(ReliabilityEvent(plannedAt = planned, ranAt = planned + delay, type = ReliabilityEvent.STARTED, label = n, trigger = "alarm"))
            log.insert(ReliabilityEvent(plannedAt = planned + 1_800_000L, ranAt = planned + 1_801_500L, type = ReliabilityEvent.ENDED, label = n, trigger = "alarm"))
        }
        log.insert(ReliabilityEvent(plannedAt = 0, ranAt = t0 - day - 3_000_000L, type = ReliabilityEvent.FIXED, label = "Maghrib", trigger = "check", detail = "mode was off, switched back on"))
        log.insert(ReliabilityEvent(plannedAt = 0, ranAt = t0 - 2 * day, type = ReliabilityEvent.TURNED_OFF_BY_YOU, label = "Isha", trigger = "check"))
        prefs.setPrayer(PrayerConfig(enabled = true, timing = PrayerTiming.JAMAAT))
    }

    @After fun clearFake() { ZenModes.override = null }

    private fun shoot(name: String, onboarding: Boolean = false, before: suspend () -> Unit = {}, steps: () -> Unit = {}) {
        runBlocking { before() }
        val vm = MainViewModel(ctx as Application)
        compose.setContent { DNDSchedulerTheme { AppRoot(vm, startOnboarding = onboarding) } }
        Thread.sleep(1500); compose.waitForIdle()
        steps()
        Thread.sleep(900); compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/v4/$name.png")
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag, useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle(); Thread.sleep(300)
    }

    private fun scrollTo(tag: String) {
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag(tag)); compose.waitForIdle()
    }

    private fun settings() { compose.onNodeWithTag("tab-3").performClick(); compose.waitForIdle(); Thread.sleep(400) }
    private fun salah() { compose.onNodeWithTag("tab-1").performClick(); compose.waitForIdle(); Thread.sleep(400) }
    private fun setup() { compose.onNodeWithTag("salah-part").let { _ -> }; compose.onNodeWithText(ctx.getString(R.string.salah_part_setup)).performClick(); compose.waitForIdle(); Thread.sleep(300) }
    /** Scrolls the screen's list by roughly a screen per step. */
    private fun swipe(n: Int) {
        compose.onNodeWithTag("screen-list").performScrollToIndex(n * 2); compose.waitForIdle()
    }

    // ---- Home ----
    @Test fun home() = shoot("01_home")
    /** Nothing running: the one-tap lengths on the top card. */
    private val quietOff: suspend () -> Unit = {
        val dao = DndDatabase.get(ctx).dndDao()
        dao.getAll().filter { it.name == "Office" }.forEach { dao.setEnabled(it.id, false) }
        prefs.setPrayer(PrayerConfig(enabled = false))
        com.emtiaj.dndscheduler.engine.FocusEngine.reconcile(ctx, "test")
    }
    @Test fun homeOff() = shoot("58_home_off", before = quietOff)
    @Test @Config(qualifiers = "+night") fun homeOffDark() = shoot("59_home_off_dark", before = quietOff)
    @Test @Config(qualifiers = "+bn") fun homeOffBangla() = shoot("60_home_off_bn", before = quietOff)
    @Test @Config(qualifiers = "+night") fun homeDark() = shoot("02_home_dark")
    @Test @Config(qualifiers = "+bn") fun homeBangla() = shoot("03_home_bn")
    @Test fun homeLower() = shoot("04_home_lower") { swipe(1) }
    @Test fun quickSheet() = shoot("05_quick_sheet", before = { com.emtiaj.dndscheduler.engine.FocusActions.endNow(ctx) }) { scrollTo("quick-more"); click("quick-more") }
    @Test fun attentionExact() = shoot("06_home_attention", before = {
        org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(false)
    })
    @Test fun quickOn() = shoot("07_quick_on", before = { com.emtiaj.dndscheduler.engine.FocusActions.startQuick(ctx, 45) })

    // ---- Salah ----
    @Test fun salahToday() = shoot("10_salah_today") { salah() }
    @Test @Config(qualifiers = "+bn") fun salahTodayBangla() = shoot("11_salah_today_bn") { salah() }
    @Test fun salahSetup() = shoot("12_salah_setup") { salah(); setup() }
    @Test fun salahSetupLower() = shoot("13_salah_setup_lower") { salah(); setup(); swipe(2) }
    @Test @Config(qualifiers = "+bn") fun salahSetupBangla() = shoot("14_salah_setup_bn") { salah(); setup() }
    @Test fun wizard1() = shoot("15_wizard_1") { salah(); setup(); click("salah-wizard") }
    @Test fun wizard2() = shoot("16_wizard_2") { salah(); setup(); click("salah-wizard"); click("wizard-next") }
    @Test fun wizard3() = shoot("17_wizard_3") { salah(); setup(); click("salah-wizard"); click("wizard-next"); click("wizard-next") }
    @Test @Config(qualifiers = "+bn") fun wizard2Bangla() = shoot("18_wizard_2_bn") { salah(); setup(); click("salah-wizard"); click("wizard-next") }
    @Test fun timetables() = shoot("19_timetables", before = {
        prefs.setPrayer(prefs.current.prayer.copy(seasons = Seasons(summer = SeasonSet.BANGLADESH_SUMMER)))
    }) { salah(); setup(); scrollTo("salah-timetables"); click("salah-timetables") }
    @Test fun shareQr() = shoot("20_share_qr") { salah(); setup(); scrollTo("salah-share"); click("salah-share") }
    @Test @Config(qualifiers = "+bn-night") fun shareQrBanglaDark() = shoot("21_share_qr_bn_dark") { salah(); setup(); scrollTo("salah-share"); click("salah-share") }

    // ---- Settings ----
    @Test fun settingsMain() = shoot("30_settings") { settings() }
    @Test fun settingsLower() = shoot("31_settings_lower") { settings(); swipe(2) }
    @Test @Config(qualifiers = "+bn") fun settingsBangla() = shoot("32_settings_bn") { settings() }
    @Test fun reliability() = shoot("33_reliability") { settings(); click("open-reliability") }
    @Test fun reliabilityLower() = shoot("34_reliability_lower") { settings(); click("open-reliability"); swipe(2) }
    @Test @Config(qualifiers = "+bn") fun reliabilityBangla() = shoot("35_reliability_bn") { settings(); click("open-reliability") }
    @Test @Config(qualifiers = "+night") fun reliabilityDark() = shoot("36_reliability_dark") { settings(); click("open-reliability") }
    @Test fun log() = shoot("37_log") { settings(); click("open-reliability"); scrollTo("see-log"); click("see-log") }
    @Test fun quietModes() = shoot("38_who_can_reach", before = {
        ZenModes.override = { FakeZen() }
        prefs.setPeople(com.emtiaj.dndscheduler.data.PeopleRules(custom = true))
    }) { settings(); scrollTo("open-calls"); click("open-calls") }
    @Test fun quietModesLower() = shoot("39_who_can_reach_lower", before = {
        ZenModes.override = { FakeZen() }
        prefs.setPeople(com.emtiaj.dndscheduler.data.PeopleRules(custom = true))
        prefs.setCalm(com.emtiaj.dndscheduler.data.CalmScreen(grayscale = true))
    }) { settings(); scrollTo("open-calls"); click("open-calls"); swipe(3) }
    @Test fun about() = shoot("41_about") { settings(); scrollTo("open-about"); click("open-about") }
    @Test fun aboutLower() = shoot("42_about_lower") { settings(); scrollTo("open-about"); click("open-about"); swipe(2) }
    @Test @Config(qualifiers = "+bn") fun aboutBangla() = shoot("43_about_bn") { settings(); scrollTo("open-about"); click("open-about") }
    @Test @Config(qualifiers = "+bn") fun homeLowerBangla() = shoot("44_home_lower_bn") { swipe(1) }
    @Test @Config(qualifiers = "+bn") fun settingsLowerBangla() = shoot("45_settings_lower_bn") { settings(); swipe(2) }
    @Test @Config(qualifiers = "+bn") fun quickSheetBangla() = shoot("46_quick_sheet_bn", before = { com.emtiaj.dndscheduler.engine.FocusActions.endNow(ctx) }) { scrollTo("quick-more"); click("quick-more") }
    @Test @Config(qualifiers = "+bn") fun logBangla() = shoot("47_log_bn") { settings(); click("open-reliability"); scrollTo("see-log"); click("see-log") }
    @Test @Config(qualifiers = "+bn") fun aboutLowerBangla() = shoot("48_about_lower_bn") { settings(); scrollTo("open-about"); click("open-about"); swipe(2) }
    @Test @Config(qualifiers = "+bn") fun salahSetupLowerBangla() = shoot("49_salah_setup_lower_bn") { salah(); setup(); swipe(2) }
    @Test @Config(qualifiers = "+bn") fun reliabilityLowerBangla() = shoot("55_reliability_lower_bn") { settings(); click("open-reliability"); swipe(2) }
    @Test @Config(qualifiers = "+bn") fun moreBangla() = shoot("56_more_bn") { settings(); scrollTo("open-more"); click("open-more") }
    @Test @Config(qualifiers = "+bn") fun whoCanReachBangla() = shoot("57_who_can_reach_bn", before = {
        ZenModes.override = { FakeZen() }
        prefs.setPeople(com.emtiaj.dndscheduler.data.PeopleRules(custom = true))
    }) { settings(); scrollTo("open-calls"); click("open-calls") }
    @Test fun more() = shoot("40_more") { settings(); scrollTo("open-more"); click("open-more") }

    // ---- First run and What's new ----
    @Test fun onboardingChoose() = shoot("50_onboarding_choose", onboarding = true) {
        compose.onNodeWithText(ctx.getString(R.string.continue_)).performClick(); compose.waitForIdle()
    }
    @Test @Config(qualifiers = "+bn") fun onboardingChooseBangla() = shoot("51_onboarding_choose_bn", onboarding = true) {
        compose.onNodeWithText(ctx.getString(R.string.continue_)).performClick(); compose.waitForIdle()
    }
    @Test fun onboardingPermissions() = shoot("52_onboarding_permissions", onboarding = true) {
        repeat(2) { compose.onNodeWithText(ctx.getString(R.string.continue_)).performClick(); compose.waitForIdle(); Thread.sleep(400) }
    }
    @Test fun whatsNew() = shoot("53_whats_new", before = { prefs.setSeenVersion(0) })
    @Test @Config(qualifiers = "+bn") fun whatsNewBangla() = shoot("54_whats_new_bn", before = { prefs.setSeenVersion(0) })
}
