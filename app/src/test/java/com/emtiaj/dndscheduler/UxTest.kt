package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerTiming
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.settings.SettingsSearch
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 5.0 usability pass: search, shorter lists, the tools grid and the permission check. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class UxTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun seed() {
        shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        listOf("v50_places", "v50_auto", "v50_sleep", "v50_watch_sleep").forEach { ctx.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        val prefs = Prefs.get(ctx)
        prefs.setOnboardingDone(); prefs.setSeenVersion(MainViewModel.WHATS_NEW_VERSION); prefs.setTutorialDone(true); TestPerms.grant(ctx)
        prefs.setupNudgeDismissed = System.currentTimeMillis()
        prefs.setPrayer(PrayerConfig(enabled = true, timing = PrayerTiming.JAMAAT))
    }

    private fun launch() {
        val vm = MainViewModel(ctx as Application)
        compose.setContent { DNDSchedulerTheme { AppRoot(vm, startOnboarding = false) } }
        compose.waitForIdle()
    }
    private fun tab(i: Int) { compose.onNodeWithTag("tab-$i").performClick(); compose.waitForIdle(); Thread.sleep(300) }
    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(what: String, cond: () -> Boolean) {
        try { compose.waitUntil(8_000) { cond() } } catch (e: Throwable) { throw AssertionError("Timed out waiting for: $what", e) }
    }

    @Test fun search_matches_english_and_bangla_words() {
        val label = { id: Int -> ctx.getString(id) }
        assertEquals(R.string.qibla, SettingsSearch.find("qibla", label).first().title)
        assertEquals(R.string.qibla, SettingsSearch.find("কিবলা", label).first().title)
        assertTrue(SettingsSearch.find("battery", label).any { it.target == SettingsSearch.Target.RELIABILITY })
        assertTrue(SettingsSearch.find("গাড়ি", label).any { it.title == R.string.driving_title })
        assertTrue(SettingsSearch.find("zzzz", label).isEmpty())
        assertTrue(SettingsSearch.find("  ", label).isEmpty())
    }

    @Test fun search_in_settings_opens_the_mosque_screen() {
        launch(); tab(3)
        compose.onNodeWithTag("search-field").performTextInput("masjid")
        waitFor("result") { exists("search-result-0") }
        compose.onNodeWithTag("search-result-0", useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("mosques screen") { exists("places-search") }
    }

    @Test fun search_for_jamaat_opens_salah_setup() {
        launch(); tab(3)
        compose.onNodeWithTag("search-field").performTextInput("jamaat")
        waitFor("result") { exists("search-result-0") }
        compose.onNodeWithTag("search-result-0", useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("salah setup") { exists("salah-wizard") }
    }

    @Test fun search_with_no_match_says_so() {
        launch(); tab(3)
        compose.onNodeWithTag("search-field").performTextInput("zzzz")
        waitFor("none") { compose.onAllNodes(hasText(ctx.getString(R.string.ux_search_none))).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun settings_lists_mosques_and_calendar() {
        launch(); tab(3)
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("open-calendar"))
        compose.onNodeWithTag("open-calendar").performSemanticsAction(SemanticsActions.OnClick)
        waitFor("calendar") { compose.onAllNodes(hasText(ctx.getString(R.string.cal_title))).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun salah_today_shows_times_before_the_tools_and_history_on_demand() {
        launch(); tab(1)
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("prayer-fajr"))
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("tracker-more"))
        assertTrue(!exists("tracker-grid"))
        compose.onNodeWithTag("tracker-more").performSemanticsAction(SemanticsActions.OnClick)
        waitFor("history") { exists("tracker-grid") }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("cal-card"))
        assertTrue(exists("tool-qibla") && exists("places-card") && exists("tool-poster"))
    }

    @Test fun ask_after_prayer_lives_in_setup() {
        launch(); tab(1)
        compose.onNodeWithTag("salah-part").let { }
        compose.onAllNodes(hasText(ctx.getString(R.string.salah_part_setup))).fetchSemanticsNodes()
        compose.onNodeWithTag("screen-list").let { }
        compose.onAllNodes(hasText(ctx.getString(R.string.salah_part_setup)))[0].performClick(); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("tracker-ask"))
        val before = com.emtiaj.dndscheduler.engine.PrayerTracker.askAfter(ctx)
        compose.onNodeWithTag("tracker-ask").performSemanticsAction(SemanticsActions.OnClick)
        waitFor("toggled") { com.emtiaj.dndscheduler.engine.PrayerTracker.askAfter(ctx) != before }
    }

    @Test fun coming_up_is_short_with_show_all() {
        launch()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("coming-more"))
        compose.onNodeWithTag("coming-more").performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        assertTrue(compose.onAllNodes(hasText(ctx.getString(R.string.ux_less))).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun reliability_lists_features_missing_a_permission() {
        com.emtiaj.dndscheduler.engine.SmartAuto.setSettings(ctx, com.emtiaj.dndscheduler.engine.SmartAuto.Settings(summary = true))
        launch(); tab(3)
        compose.onNodeWithTag("open-reliability").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("feature-gaps"))
        assertTrue(compose.onAllNodes(hasText(ctx.getString(R.string.missed_title)), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun sehri_alarm_is_early_enough_for_every_remaining_day() {
        val cfg = PrayerConfig(enabled = true)
        val start = java.time.LocalDate.of(2027, 2, 10)
        assertEquals(9, cfg.hijri(start).month)
        val at = com.emtiaj.dndscheduler.engine.SehriAlarm.time(cfg, start, 45)
        var d = start.plusDays(1)
        while (cfg.hijri(d).month == 9) {
            val end = com.emtiaj.dndscheduler.engine.PrayerSilence.times(cfg, d).sehriEnd
            assertTrue("alarm $at must be 45+ min before $end on $d", !at.isAfter(end.minusMinutes(45)))
            d = d.plusDays(1)
        }
        val tomorrow = com.emtiaj.dndscheduler.engine.PrayerSilence.times(cfg, start.plusDays(1)).sehriEnd
        assertTrue("not absurdly early", java.time.Duration.between(at, tomorrow).toMinutes() < 45 + 40)
    }

    @Test fun insights_greets_a_new_user() {
        launch(); tab(2)
        waitFor("empty card") { exists("insights-empty") }
    }

    @Test fun picking_a_xiaomi_watch_shows_its_setup_steps() {
        launch(); tab(3)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-sleep-settings")); compose.onNodeWithTag("open-sleep-settings").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("watch-pick"))
        compose.onNodeWithTag("watch-pick").performSemanticsAction(SemanticsActions.OnClick)
        waitFor("picker") { exists("watch-picker") }
        compose.onNodeWithTag("watch-xiaomi").performClick(); compose.waitForIdle()
        assertEquals(com.emtiaj.dndscheduler.engine.WatchSleep.Watch.XIAOMI, com.emtiaj.dndscheduler.engine.WatchSleep.watch(ctx))
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("watch-steps"))
        assertTrue(exists("step-open-app") && exists("step-allow") && exists("step-check"))
        assertTrue(compose.onAllNodes(hasText(ctx.getString(R.string.watch_step_share_xiaomi))).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun picking_wear_os_offers_the_watch_app() {
        launch(); tab(3)
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("open-sleep-settings")); compose.onNodeWithTag("open-sleep-settings").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("watch-pick"))
        compose.onNodeWithTag("watch-pick").performSemanticsAction(SemanticsActions.OnClick)
        waitFor("picker") { exists("watch-picker") }
        compose.onNodeWithTag("watch-wearos").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("watch-steps"))
        assertTrue(exists("step-install"))
    }

    @Test fun open_mi_fitness_launches_the_app_not_a_store() {
        val app = ctx as Application
        val spm = shadowOf(app.packageManager)
        val launcher = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER).setPackage("com.xiaomi.wearable")
        val info = android.content.pm.ResolveInfo().apply {
            activityInfo = android.content.pm.ActivityInfo().apply { packageName = "com.xiaomi.wearable"; name = "com.xiaomi.wearable.Main" }
        }
        spm.addResolveInfoForIntent(launcher, info)
        com.emtiaj.dndscheduler.ui.settings.openWatchApp(app, com.emtiaj.dndscheduler.engine.WatchSleep.Watch.XIAOMI)
        assertEquals("com.xiaomi.wearable", shadowOf(app).nextStartedActivity?.component?.packageName ?: shadowOf(app).nextStartedActivity?.`package`)
    }

    @Test fun missing_app_opens_google_play_not_the_makers_store() {
        val app = ctx as Application
        com.emtiaj.dndscheduler.ui.settings.openWatchApp(app, com.emtiaj.dndscheduler.engine.WatchSleep.Watch.AMAZFIT)
        val started = shadowOf(app).nextStartedActivity
        assertEquals("com.android.vending", started.`package`)
        assertTrue(started.dataString!!.contains("com.huami.watch.hmwatchmanager"))
    }

    @Test fun sleep_page_shows_the_last_night_and_learning_state() {
        val zone = java.time.ZoneId.systemDefault()
        val end = java.time.Instant.now().minusSeconds(3 * 3600)
        val start = end.minusSeconds(8 * 3600 + 25 * 60)
        ctx.getSharedPreferences("v50_sleep", Context.MODE_PRIVATE).edit()
            .putString("nights", "[{\"s\":${start.toEpochMilli()},\"e\":${end.toEpochMilli()},\"a\":\"com.xiaomi.wearable\"}]").commit()
        com.emtiaj.dndscheduler.engine.WatchSleep.setWatch(ctx, com.emtiaj.dndscheduler.engine.WatchSleep.Watch.XIAOMI)
        launch(); tab(3)
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("open-sleep-settings"))
        compose.onNodeWithTag("open-sleep-settings").performClick(); compose.waitForIdle()
        waitFor("last night") { exists("sleep-duration") }
        assertTrue(compose.onAllNodes(hasText(ctx.getString(R.string.sleep_from_to,
            com.emtiaj.dndscheduler.ui.util.TimeFormat.time(ctx, start.atZone(zone).toLocalTime()),
            com.emtiaj.dndscheduler.ui.util.TimeFormat.time(ctx, end.atZone(zone).toLocalTime()), "Mi Fitness"))).fetchSemanticsNodes().isNotEmpty())
        assertTrue(exists("sleep-week") && exists("sleep-usual"))
        assertTrue(compose.onAllNodes(hasText(ctx.getString(R.string.sleep_learning, "1", "3"))).fetchSemanticsNodes().isNotEmpty())
    }
}
