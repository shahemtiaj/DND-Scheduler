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
 * Output: app/build/outputs/roborazzi/readme/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class ReadmeShots {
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
            dao.insert(DndSchedule(name = "Sleep", startHour = 23, startMinute = 0, endHour = 6, endMinute = 30, mode = FocusMode.PRIORITY.id, icon = "moon", color = 1))
            dao.insert(DndSchedule(name = "Office", startHour = 10, startMinute = 0, endHour = 13, endMinute = 0, days = DndSchedule.ALL_DAYS, mode = FocusMode.ALARMS.id, icon = "work", color = 0))
            prefs.setPrayer(PrayerConfig(enabled = true, timing = PrayerTiming.JAMAAT))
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
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/readme/$name.png")
    }

    private fun watchShot(id: String) {
        com.emtiaj.dndscheduler.engine.WatchSleep.setWatch(ctx, com.emtiaj.dndscheduler.engine.WatchSleep.Watch.entries.first { it.id == id })
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-sleep-settings")); compose.onNodeWithTag("open-sleep-settings").performClick(); compose.waitForIdle(); Thread.sleep(400)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("sleep-live"))
    }
    @Test fun w1_watch_xiaomi() = shoot("w1_watch_xiaomi", tab = 3) { watchShot("xiaomi") }
    @Test fun w2_watch_wearos() = shoot("w2_watch_wearos", tab = 3) { watchShot("wearos") }
    @Test @Config(qualifiers = "+bn") fun w3_watch_xiaomi_bn() = shoot("w3_watch_xiaomi_bn", tab = 3) { watchShot("xiaomi") }
    @Test fun w4_picker() = shoot("w4_picker", tab = 3) {
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-sleep-settings")); compose.onNodeWithTag("open-sleep-settings").performClick(); compose.waitForIdle(); Thread.sleep(400)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("watch-pick"))
        compose.onNodeWithTag("watch-pick").performClick()
    }
    private fun sleepData() {
        val zone = java.time.ZoneId.of("Asia/Dhaka")
        val today = java.time.LocalDate.now(zone)
        val beds = listOf(23 * 60 + 40, 23 * 60 + 10, 22 * 60 + 55, 23 * 60 + 25, 0 * 60 + 15, 23 * 60 + 5, 23 * 60 + 30)
        val wakes = listOf(6 * 60 + 50, 6 * 60 + 30, 6 * 60 + 40, 7 * 60 + 5, 7 * 60 + 45, 6 * 60 + 20, 6 * 60 + 35)
        val arr = (0..6).joinToString(",", "[", "]") { d ->
            val wakeDay = today.minusDays(d.toLong())
            val end = wakeDay.atTime(wakes[d] / 60, wakes[d] % 60).atZone(zone).toInstant()
            val bedDay = if (beds[d] < 12 * 60) wakeDay else wakeDay.minusDays(1)
            val start = bedDay.atTime(beds[d] / 60, beds[d] % 60).atZone(zone).toInstant()
            "{\"s\":${start.toEpochMilli()},\"e\":${end.toEpochMilli()},\"a\":\"com.xiaomi.wearable\"}"
        }
        ctx.getSharedPreferences("v50_sleep", Context.MODE_PRIVATE).edit().clear().putString("nights", arr)
            .putLong("checked", System.currentTimeMillis() - 12 * 60_000L).commit()
        com.emtiaj.dndscheduler.engine.WatchSleep.setWatch(ctx, com.emtiaj.dndscheduler.engine.WatchSleep.Watch.XIAOMI)
    }
    private fun openSleep() {
        sleepData()
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-sleep-settings")); compose.onNodeWithTag("open-sleep-settings").performClick(); compose.waitForIdle(); Thread.sleep(600)
    }
    @Test fun s1_sleep() = shoot("s1_sleep", tab = 3) { openSleep() }
    @Test @Config(qualifiers = "+night") fun s2_sleep_dark() = shoot("s2_sleep_dark", tab = 3) { openSleep() }
    @Test @Config(qualifiers = "+bn") fun s3_sleep_bn() = shoot("s3_sleep_bn", tab = 3) { openSleep() }
    @Test fun s4_reliability_xiaomi() {
        org.robolectric.shadows.ShadowBuild.setManufacturer("Xiaomi")
        try { shoot("s4_reliability_xiaomi", route = Routes.RELIABILITY) { compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("rel-autostart")) } }
        finally { org.robolectric.shadows.ShadowBuild.setManufacturer("robolectric") }
    }
    @Test @Config(qualifiers = "+bn") fun s5_reliability_samsung_bn() {
        org.robolectric.shadows.ShadowBuild.setManufacturer("samsung")
        try { shoot("s5_reliability_samsung_bn", route = Routes.RELIABILITY) { compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("autostart-done")) } }
        finally { org.robolectric.shadows.ShadowBuild.setManufacturer("robolectric") }
    }
    @Test fun r1_today() = shoot("1_today")
    @Test fun r2_salah() = shoot("2_salah", tab = 1)
    @Test fun r3_salah_tools() = shoot("3_salah_tools", tab = 1) {
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("tool-poster"))
    }
    @Test fun r4_mosques() = shoot("4_mosques", route = Routes.MOSQUES)
    @Test fun r5_calendar() = shoot("5_calendar", route = Routes.CALENDAR)
    @Test fun r6_search() = shoot("6_search", tab = 3) { compose.onNodeWithTag("search-field").performTextInput("sleep") }
    @Test fun r7_insights() = shoot("7_insights", tab = 2)
    @Test @Config(qualifiers = "+bn") fun r8_today_bn() = shoot("8_today_bn")
    @Test @Config(qualifiers = "+bn") fun r9_salah_bn() = shoot("9_salah_bn", tab = 1)
}
