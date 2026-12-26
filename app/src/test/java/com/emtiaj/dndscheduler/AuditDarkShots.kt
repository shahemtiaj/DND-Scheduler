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
 * Output: app/build/outputs/roborazzi/audit_dark/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h3000dp-night-xhdpi")
class AuditDarkShots {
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
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/audit_dark/$name.png")
    }

    @Test fun a01_today() = shoot("a01_today")
    @Test fun a02_today_new_user() = shoot("a02_today_new_user", setUp = false)
    @Test fun a03_salah() = shoot("a03_salah", tab = 1)
    @Test fun a04_salah_setup() = shoot("a04_salah_setup", tab = 1) { compose.onNodeWithText(ctx.getString(R.string.salah_part_setup)).performClick(); compose.waitForIdle() }
    @Test fun a05_salah_new_user() = shoot("a05_salah_new_user", setUp = false, tab = 1)
    @Test fun a06_insights() = shoot("a06_insights", tab = 2)
    @Test fun a07_settings() = shoot("a07_settings", tab = 3)
    @Test fun a08_automations() = shoot("a08_automations", route = null, tab = 3) {
        compose.onNodeWithTag("open-automations").performClick(); compose.waitForIdle()
    }
    @Test fun a18_more() = shoot("a18_more", route = Routes.MORE)
    @Test fun a19_about() = shoot("a19_about", route = Routes.ABOUT)
    @Test fun a20_insights_new() = shoot("a20_insights_new", setUp = false, tab = 2)
    @Test fun a16_search() = shoot("a16_search", tab = 3) { compose.onNodeWithTag("search-field").performTextInput("sleep") }
    @Test fun a17_reliability_gaps() = shoot("a17_reliability_gaps", route = Routes.RELIABILITY) { }
    @Test fun a09_reliability() = shoot("a09_reliability", route = Routes.RELIABILITY)
    @Test fun a10_mosques() = shoot("a10_mosques", route = Routes.MOSQUES)
    @Test fun a11_calendar() = shoot("a11_calendar", route = Routes.CALENDAR)
    @Test fun a12_calls() = shoot("a12_calls", route = Routes.CALLS)
    @Test fun a13_onboarding() = shoot("a13_onboarding", setUp = false, onboarding = true)
    @Test @Config(qualifiers = "+bn") fun a14_today_bn() = shoot("a14_today_bn")
    @Test @Config(qualifiers = "+bn") fun a15_salah_bn() = shoot("a15_salah_bn", tab = 1)
}
