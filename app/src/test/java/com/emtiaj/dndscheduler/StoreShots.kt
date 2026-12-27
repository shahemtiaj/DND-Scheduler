package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerTiming
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Whole-screen captures (a very tall phone) for the usability review.
 * Run: ./gradlew testDebugUnitTest --tests '*AuditShots*' -Proborazzi.record=true
 * Output: app/build/outputs/roborazzi/store/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class StoreShots {
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }
    @Before fun onlyWhenRecording() { Assume.assumeTrue(System.getProperty("roborazzi.test.record") == "true") }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = Prefs.get(ctx)

    private fun base(setUp: Boolean) = runBlocking {
        shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Dhaka"))
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit(); Prefs.resetForTests()
        prefs.setOnboardingDone(); prefs.setSeenVersion(MainViewModel.WHATS_NEW_VERSION); prefs.setTutorialDone(true); TestPerms.grant(ctx)
        prefs.setupNudgeDismissed = System.currentTimeMillis()
        org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
        if (setUp) {
            val dao = DndDatabase.get(ctx).dndDao()
            dao.insert(DndSchedule(name = if (ctx.resources.configuration.locales[0].language == "bn") "ঘুম" else "Sleep", startHour = 23, startMinute = 0, endHour = 6, endMinute = 30, mode = FocusMode.PRIORITY.id, icon = "moon", color = 1))
            dao.insert(DndSchedule(name = if (ctx.resources.configuration.locales[0].language == "bn") "অফিস" else "Office", startHour = 10, startMinute = 0, endHour = 13, endMinute = 0, days = DndSchedule.ALL_DAYS, mode = FocusMode.ALARMS.id, icon = "work", color = 0))
            prefs.setPrayer(PrayerConfig(enabled = true, timing = PrayerTiming.JAMAAT))
            val today = java.time.LocalDate.now()
            for (d in 1..12L) for (p in com.emtiaj.dndscheduler.engine.Prayer.entries)
                com.emtiaj.dndscheduler.engine.PrayerTracker.set(ctx, today.minusDays(d), p, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED)
            for (p in listOf(com.emtiaj.dndscheduler.engine.Prayer.FAJR, com.emtiaj.dndscheduler.engine.Prayer.DHUHR, com.emtiaj.dndscheduler.engine.Prayer.ASR))
                com.emtiaj.dndscheduler.engine.PrayerTracker.set(ctx, today, p, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED)
            val bn = ctx.resources.configuration.locales[0].language == "bn"
            shadowOf(ctx as Application).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_BACKGROUND_LOCATION, android.Manifest.permission.ACTIVITY_RECOGNITION)
            val M = com.emtiaj.dndscheduler.engine.MosquePlaces
            M.add(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Mosque("osm:1", if (bn) "বায়তুল মোকাররম জাতীয় মসজিদ" else "Baitul Mukarram National Mosque", 23.7290, 90.4126))
            M.add(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Mosque("osm:2", if (bn) "গুলশান সেন্ট্রাল মসজিদ" else "Gulshan Central Mosque", 23.7925, 90.4078))
            M.add(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Mosque("osm:3", if (bn) "তারা মসজিদ" else "Star Mosque", 23.7146, 90.4005))
            M.setSettings(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Settings(enabled = true))
            com.emtiaj.dndscheduler.engine.SmartAuto.setSettings(ctx, com.emtiaj.dndscheduler.engine.SmartAuto.Settings(driving = true, summary = true))
            com.emtiaj.dndscheduler.engine.WatchSleep.setLiveEnabled(ctx, true)
        }
    }

    private fun shoot(name: String, setUp: Boolean = true, route: String? = null, tab: Int? = null, onboarding: Boolean = false, steps: () -> Unit = {}) {
        base(setUp)
        val vm = MainViewModel(ctx as Application)
        val pending = mutableStateOf<String?>(null)
        compose.setContent { DNDSchedulerTheme { AppRoot(vm, startOnboarding = onboarding, pendingRoute = pending) } }
        Thread.sleep(1500); compose.waitForIdle()
        tab?.let { compose.onNodeWithTag("tab-$it").performClick(); compose.waitForIdle(); Thread.sleep(500) }
        route?.let { compose.runOnUiThread { pending.value = it }; compose.waitForIdle(); Thread.sleep(800) }
        steps()
        Thread.sleep(900); compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/store/$name.png")
    }

    private fun scrollTo(tag: String) { compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag(tag)) }
    private fun auto() { compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-sleep-settings")); compose.onNodeWithTag("open-sleep-settings").performClick(); compose.waitForIdle(); Thread.sleep(400); scrollTo("sleep-live") }
    private fun trk() = scrollTo("tracker-more")
    @Test fun s1_today() = shoot("1_today")
    @Test fun s2_salah() = shoot("2_salah", tab = 1)
    @Test fun s3_mosques() = shoot("3_mosques", route = Routes.MOSQUES)
    @Test fun s4_calendar() = shoot("4_calendar", route = Routes.CALENDAR)
    @Test fun s5_tracker() = shoot("5_tracker", tab = 1) { trk() }
    @Test fun s6_sleep() = shoot("6_sleep", tab = 3) { auto() }
    @Test fun s7_search() = shoot("7_search", tab = 3) { compose.onNodeWithTag("search-field").performTextInput(if ("" == "") "qibla" else "কিবলা") }
    @Test @Config(qualifiers = "+bn") fun s1_today_bn() = shoot("1_today_bn")
    @Test @Config(qualifiers = "+bn") fun s2_salah_bn() = shoot("2_salah_bn", tab = 1)
    @Test @Config(qualifiers = "+bn") fun s3_mosques_bn() = shoot("3_mosques_bn", route = Routes.MOSQUES)
    @Test @Config(qualifiers = "+bn") fun s4_calendar_bn() = shoot("4_calendar_bn", route = Routes.CALENDAR)
    @Test @Config(qualifiers = "+bn") fun s5_tracker_bn() = shoot("5_tracker_bn", tab = 1) { trk() }
    @Test @Config(qualifiers = "+bn") fun s6_sleep_bn() = shoot("6_sleep_bn", tab = 3) { auto() }
    @Test @Config(qualifiers = "+bn") fun s7_search_bn() = shoot("7_search_bn", tab = 3) { compose.onNodeWithTag("search-field").performTextInput(if ("_bn" == "") "qibla" else "কিবলা") }
}
