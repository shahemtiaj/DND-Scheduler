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
        listOf("v50_places", "v50_auto").forEach { ctx.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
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
}
