package com.emtiaj.dndscheduler

import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithTag
import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Instant
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * Store-screenshot source images with tidy demo data (local time pinned to ~10:40 AM).
 * Run: ./gradlew testDebugUnitTest --tests '*MarketingShots*' -Proborazzi.record=true
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class MarketingShots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun seed() = runBlocking {
        Assume.assumeTrue(System.getProperty("roborazzi.test.record") == "true")
        // pin the local clock to about 10:40 AM whatever time the test runs
        val utc = Instant.now().atOffset(ZoneOffset.UTC)
        val utcMin = utc.hour * 60 + utc.minute
        var offMin = (10 * 60 + 40) - utcMin
        while (offMin > 14 * 60) offMin -= 24 * 60
        while (offMin < -12 * 60) offMin += 24 * 60
        offMin = (offMin / 15) * 15
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofTotalSeconds(offMin * 60)))

        shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(ctx as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        DndDatabase.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        val db = DndDatabase.get(ctx)
        val dao = db.dndDao()
        val bn = ctx.resources.configuration.locales[0].language == "bn"
        fun n(en: String, b: String) = if (bn) b else en
        dao.insert(DndSchedule(name = n("Night sleep", "রাতের ঘুম"), startHour = 23, startMinute = 0, endHour = 6, endMinute = 30, mode = FocusMode.PRIORITY.id, icon = "moon", color = 1))
        dao.insert(DndSchedule(name = n("Deep work", "মন দিয়ে কাজ"), startHour = 10, startMinute = 0, endHour = 12, endMinute = 30, mode = FocusMode.ALARMS.id, icon = "work", color = 0))
        dao.insert(DndSchedule(name = n("Study", "পড়াশোনা"), startHour = 19, startMinute = 30, endHour = 21, endMinute = 0, mode = FocusMode.ALARMS.id, icon = "book", color = 2))
        dao.insert(DndSchedule(name = n("Family dinner", "পরিবারের সাথে ডিনার"), startHour = 21, startMinute = 0, endHour = 22, endMinute = 0, mode = FocusMode.PRIORITY.id, icon = "meal", color = 3))
        dao.insert(DndSchedule(name = n("Jumu'ah", "জুমা"), startHour = 12, startMinute = 45, endHour = 14, endMinute = 0, days = "5", mode = FocusMode.SILENCE.id, icon = "mosque", color = 5))
        dao.insert(DndSchedule(name = n("Gym", "জিম"), startHour = 18, startMinute = 0, endHour = 19, endMinute = 0, days = "6,1,3", mode = FocusMode.ALARMS.id, icon = "fitness", color = 4, isEnabled = false))

        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val sleepH = listOf(7.2, 6.8, 7.5, 7.0, 7.8, 6.5, 7.4, 7.1, 6.9, 7.6, 7.3, 6.7, 7.0, 7.2)
        // last night's sleep, so today's bar isn't empty
        val lastNight = now - 12 * 3_600_000L
        db.usageDao().insert(DndUsage(startTimeMillis = lastNight, endTimeMillis = lastNight + 26_000_000L, durationMillis = 26_000_000L, label = n("Night sleep", "রাতের ঘুম"), kind = DndUsage.KIND_SCHEDULE))
        for (d in 1..13) {
            val base = now - d * day
            val sl = (sleepH[d] * 3_600_000).toLong()
            db.usageDao().insert(DndUsage(startTimeMillis = base - 12 * 3_600_000L, endTimeMillis = base - 12 * 3_600_000L + sl, durationMillis = sl, label = n("Night sleep", "রাতের ঘুম"), kind = DndUsage.KIND_SCHEDULE))
            val wk = ((1.5 + (d % 4) * 0.4) * 3_600_000).toLong()
            db.usageDao().insert(DndUsage(startTimeMillis = base - 40 * 60_000L, endTimeMillis = base - 40 * 60_000L + wk, durationMillis = wk, label = n("Deep work", "মন দিয়ে কাজ"), kind = DndUsage.KIND_SCHEDULE))
            if (d % 2 == 0) db.usageDao().insert(DndUsage(startTimeMillis = base + 4 * 3_600_000L, endTimeMillis = base + 5 * 3_600_000L, durationMillis = 3_600_000L, label = "Quick Focus", kind = DndUsage.KIND_QUICK))
            for (p in 0 until 4) {
                val s = base - (8 - p * 3) * 3_600_000L
                db.usageDao().insert(DndUsage(startTimeMillis = s, endTimeMillis = s + 20 * 60_000L, durationMillis = 20 * 60_000L, label = "Prayer", kind = DndUsage.KIND_PRAYER))
            }
        }
        Prefs.get(ctx).apply {
            setPrayer(PrayerConfig(enabled = true))
            setQuick(null)
            overrideUntil = 0
        }
        Unit
    }

    private fun shoot(name: String, onboarding: Boolean = false, steps: () -> Unit = {}) {
        val vm = MainViewModel(ctx as Application)
        compose.setContent { DNDSchedulerTheme { AppRoot(vm, startOnboarding = onboarding) } }
        Thread.sleep(1500); compose.waitForIdle()
        steps()
        Thread.sleep(900); compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/marketing/$name.png")
    }

    private fun scrollDown(fraction: Float = 0.62f) =
        compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.88f, endY = bottom * (0.88f - fraction), durationMillis = 500) }

    // ---- English ----
    @Test fun en1Today() = shoot("en_1_today")
    @Test fun en2Schedules() = shoot("en_2_schedules") { scrollDown(0.70f) }
    @Test fun en3Editor() = shoot("en_3_editor") {
        compose.onNodeWithContentDescription("New schedule").performClick(); compose.waitForIdle(); Thread.sleep(500)
        compose.onNodeWithText("Sleep").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Starts").performClick(); compose.waitForIdle()
    }
    @Test fun en4Prayer() = shoot("en_4_prayer") {
        compose.onNodeWithText("Settings").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Salah Silence").performClick()
    }
    @Test fun en5Insights() = shoot("en_5_insights") { compose.onNodeWithText("Insights").performClick() }
    @Test @Config(qualifiers = "+night") fun en6Dark() = shoot("en_6_dark")
    @Test fun en7Settings() = shoot("en_7_settings") { compose.onNodeWithText("Settings").performClick() }
    @Test fun en8Onboarding() = shoot("en_8_onboarding", onboarding = true)

    // ---- Dark-mode sweep ----
    private fun d(n: String, onboarding: Boolean = false, steps: () -> Unit = {}) = shoot("dark/$n", onboarding, steps)
    private fun tab(label: String) { compose.onNodeWithText(label).performClick(); compose.waitForIdle() }
    @Test @Config(qualifiers = "+night") fun dk01() = d("01_today")
    @Test @Config(qualifiers = "+night") fun dk02() = d("02_schedules") { scrollDown(0.70f) }
    @Test @Config(qualifiers = "+night") fun dk03() = d("03_schedules_end") { scrollDown(0.8f); compose.waitForIdle(); scrollDown(0.8f) }
    @Test @Config(qualifiers = "+night") fun dk04() = d("04_longpress") {
        scrollDown(0.70f); compose.waitForIdle()
        compose.onAllNodesWithText("Study").onFirst().performTouchInput { longClick() }
    }
    @Test @Config(qualifiers = "+night") fun dk05() = d("05_editor") { compose.onNodeWithContentDescription("New schedule").performClick() }
    @Test @Config(qualifiers = "+night") fun dk06() = d("06_editor_wheel") {
        compose.onNodeWithContentDescription("New schedule").performClick(); compose.waitForIdle(); Thread.sleep(500)
        compose.onNodeWithText("Sleep").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Starts").performClick(); compose.waitForIdle()
    }
    @Test @Config(qualifiers = "+night") fun dk07() = d("07_editor_lower") {
        compose.onNodeWithContentDescription("New schedule").performClick(); compose.waitForIdle(); Thread.sleep(500)
        compose.onNodeWithText("Name").performTouchInput { swipeUp(startY = 1500f, endY = 100f, durationMillis = 400) }
    }
    @Test @Config(qualifiers = "+night") fun dk08() = d("08_custom_quick") { compose.onNodeWithTag("quick-custom").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) }
    @Test @Config(qualifiers = "+night") fun dk09() = d("09_insights") { tab("Insights") }
    @Test @Config(qualifiers = "+night") fun dk10() = d("10_insights_lower") { tab("Insights"); scrollDown(0.8f) }
    @Test @Config(qualifiers = "+night") fun dk11() = d("11_reset_dialog") { tab("Insights"); scrollDown(0.8f); compose.waitForIdle(); scrollDown(0.8f); compose.waitForIdle(); tab("Reset history") }
    @Test @Config(qualifiers = "+night") fun dk12() = d("12_settings") { tab("Settings") }
    @Test @Config(qualifiers = "+night") fun dk13() = d("13_settings_lower") { tab("Settings"); scrollDown(0.8f) }
    @Test @Config(qualifiers = "+night") fun dk14() = d("14_settings_end") { tab("Settings"); scrollDown(0.8f); compose.waitForIdle(); scrollDown(0.8f) }
    @Test @Config(qualifiers = "+night") fun dk15() = d("15_language") { tab("Settings"); scrollDown(0.8f); compose.waitForIdle(); tab("Language") }
    @Test @Config(qualifiers = "+night") fun dk16() = d("16_tile_dialog") { tab("Settings"); tab("Quick Settings tile") }
    @Test @Config(qualifiers = "+night") fun dk17() = d("17_prayer") { tab("Settings"); tab("Salah Silence") }
    @Test @Config(qualifiers = "+night") fun dk18() = d("18_prayer_lower") { tab("Settings"); tab("Salah Silence"); scrollDown(0.8f) }
    @Test @Config(qualifiers = "+night") fun dk19() = d("19_city_dialog") { tab("Settings"); tab("Salah Silence"); compose.mainClock.autoAdvance = false; compose.onNodeWithTag("salah-location").performClick(); compose.mainClock.advanceTimeBy(1500) }
    @Test @Config(qualifiers = "+night") fun dk20() = d("20_about") { tab("Settings"); scrollDown(0.8f); compose.waitForIdle(); scrollDown(0.8f); compose.waitForIdle(); tab("About the developer") }
    @Test @Config(qualifiers = "+night") fun dk21() = d("21_privacy") { tab("Settings"); scrollDown(0.8f); compose.waitForIdle(); scrollDown(0.8f); compose.waitForIdle(); tab("Privacy policy") }
    @Test @Config(qualifiers = "+night") fun dk22() = d("22_onboarding1", onboarding = true)
    @Test @Config(qualifiers = "+night") fun dk23() = d("23_onboarding2", onboarding = true) { tab("Continue") }
    @Test @Config(qualifiers = "+night") fun dk24() = d("24_onboarding3", onboarding = true) { tab("Skip") }
    @Test @Config(qualifiers = "bn-w393dp-h852dp-night-xxhdpi") fun dk25() = d("25_bn_today")
    @Test @Config(qualifiers = "bn-w393dp-h852dp-night-xxhdpi") fun dk26() = d("26_bn_settings") { tab("সেটিংস") }
    @Test @Config(qualifiers = "bn-w393dp-h852dp-night-xxhdpi") fun dk27() = d("27_bn_prayer") { tab("সেটিংস"); tab("নামাজে সাইলেন্ট") }
    @Test @Config(qualifiers = "bn-w393dp-h852dp-night-xxhdpi") fun dk28() = d("28_bn_insights") { tab("হিসাব") }

    // ---- Bangla ----
    @Test @Config(qualifiers = "+bn") fun bn1Today() = shoot("bn_1_today")
    @Test @Config(qualifiers = "+bn") fun bn2Schedules() = shoot("bn_2_schedules") { scrollDown(0.70f) }
    @Test @Config(qualifiers = "+bn") fun bn3Editor() = shoot("bn_3_editor") {
        compose.onNodeWithContentDescription("নতুন শিডিউল").performClick(); compose.waitForIdle(); Thread.sleep(500)
        compose.onNodeWithText("ঘুম").performClick(); compose.waitForIdle()
        compose.onNodeWithText("শুরু").performClick(); compose.waitForIdle()
    }
    @Test @Config(qualifiers = "+bn") fun bn4Prayer() = shoot("bn_4_prayer") {
        compose.onNodeWithText("সেটিংস").performClick(); compose.waitForIdle()
        compose.onNodeWithText("নামাজে সাইলেন্ট").performClick()
    }
    @Test @Config(qualifiers = "+bn") fun bn5Insights() = shoot("bn_5_insights") { compose.onNodeWithText("হিসাব").performClick() }
    @Test @Config(qualifiers = "bn-w393dp-h852dp-night-xxhdpi") fun bn6Dark() = shoot("bn_6_dark")
    @Test @Config(qualifiers = "+bn") fun bn7Settings() = shoot("bn_7_settings") { compose.onNodeWithText("সেটিংস").performClick() }
}
