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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.filter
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
 * 5.0 screens for design review.
 * Run: ./gradlew testDebugUnitTest --tests '*V50Shots*' -Proborazzi.record=true
 * Output: app/build/outputs/roborazzi/v50/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class V50Shots {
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
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/v50/$name.png")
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

    private fun nav(route: String) {
        compose.runOnIdle { }
    }

    private val seedAll: suspend () -> Unit = {
        val T = com.emtiaj.dndscheduler.engine.PrayerTracker
        ctx.getSharedPreferences("v42_tracker", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("v50_milestones", Context.MODE_PRIVATE).edit().clear().commit()
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Dhaka"))
        for (i in 1..8) com.emtiaj.dndscheduler.engine.Prayer.entries.forEach { p -> T.set(ctx, today.minusDays(i.toLong()), p, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED) }
        T.set(ctx, today.minusDays(12), com.emtiaj.dndscheduler.engine.Prayer.FAJR, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED)
        T.set(ctx, today.minusDays(14), com.emtiaj.dndscheduler.engine.Prayer.ASR, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED)
        T.set(ctx, today.minusDays(15), com.emtiaj.dndscheduler.engine.Prayer.ISHA, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED)
        com.emtiaj.dndscheduler.engine.Milestones.setGoal(ctx, 2)
        com.emtiaj.dndscheduler.engine.Milestones.check(ctx, today)
        ctx.getSharedPreferences("v50_places", Context.MODE_PRIVATE).edit().clear().commit()
        com.emtiaj.dndscheduler.engine.MosquePlaces.add(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Mosque("m:1", "Baitul Mukarram National Mosque", 23.7296, 90.4126))
        com.emtiaj.dndscheduler.engine.MosquePlaces.add(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Mosque("m:2", "Lalmatia C Block Jame Masjid", 23.7553, 90.3707))
        com.emtiaj.dndscheduler.engine.MosquePlaces.setSettings(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Settings(enabled = true))
    }

    private fun open(route: String) {
        compose.runOnUiThread { }
    }

    @Test fun salahTracker() = shoot("01_salah_tracker", before = seedAll) { salah() }
    @Test fun salahCards() = shoot("02_salah_cards", before = seedAll) { salah(); scrollTo("cal-card") }
    @Test @Config(qualifiers = "+bn") fun salahTrackerBangla() = shoot("03_salah_tracker_bn", before = seedAll) { salah() }
    @Test fun mosques() = shoot("04_mosques", before = seedAll) { salah(); scrollTo("places-card"); click("places-card") }
    @Test fun mosquesSearch() = shoot("05_mosques_search", before = seedAll) {
        salah(); scrollTo("places-card"); click("places-card")
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("places-search"))
        compose.onNodeWithTag("places-search").performTextInput("mosque")
        Thread.sleep(1500); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("places-results"))
    }
    @Test @Config(qualifiers = "+bn") fun mosquesBangla() = shoot("06_mosques_bn", before = seedAll) { salah(); scrollTo("places-card"); click("places-card") }
    @Test fun calendar() = shoot("07_calendar", before = seedAll) { salah(); scrollTo("cal-card"); click("cal-card") }
    @Test fun calendarLower() = shoot("08_calendar_lower", before = seedAll) { salah(); scrollTo("cal-card"); click("cal-card"); swipe(1) }
    @Test @Config(qualifiers = "+bn") fun calendarBangla() = shoot("09_calendar_bn", before = seedAll) { salah(); scrollTo("cal-card"); click("cal-card") }
    @Test @Config(qualifiers = "+night") fun calendarDark() = shoot("10_calendar_dark", before = seedAll) { salah(); scrollTo("cal-card"); click("cal-card") }

    private fun automations() {
        settings()
        val t = ctx.getString(R.string.automations)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasText(t))
        compose.onAllNodesWithText(t).filter(androidx.compose.ui.test.hasClickAction()).onFirst().performClick(); compose.waitForIdle(); Thread.sleep(400)
    }
    @Test fun automationsSmart() = shoot("12_automations_smart") { automations() }
    @Test fun automationsSleep() = shoot("13_automations_sleep") { automations(); compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasText(ctx.getString(R.string.sleep_watch_section))) }
    @Test @Config(qualifiers = "+bn") fun automationsBangla() = shoot("14_automations_bn") { automations() }
    @Test fun about() = shoot("15_about_translate") { settings(); val t = ctx.getString(R.string.about_developer); compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasText(t)); compose.onAllNodesWithText(t).onFirst().performClick(); compose.waitForIdle(); Thread.sleep(400); compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("help-translate")) }

    @Test fun mosqueFromMaps() = shoot("16_mosque_from_maps", before = seedAll) {
        com.emtiaj.dndscheduler.ui.salah.MosqueInbox.pending = "Baitul Mukarram National Mosque\nhttps://www.google.com/maps/place/B/@23.72,90.41,17z/data=!3d23.7296!4d90.4126"
        salah(); scrollTo("places-card"); click("places-card"); compose.waitForIdle(); Thread.sleep(500)
    }

    @Test fun milestoneCard() {
        val bmp = com.emtiaj.dndscheduler.ui.salah.MilestoneCard.render(ctx, 40)
        java.io.File("build/outputs/roborazzi/v50").mkdirs()
        java.io.FileOutputStream("build/outputs/roborazzi/v50/11_milestone_card.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
