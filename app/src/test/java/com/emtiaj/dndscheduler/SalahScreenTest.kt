package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.CalcMethod
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Salah tab: switches, place search and method picker really change the settings. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class SalahScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = Prefs.get(ctx)

    @Before fun seed() {
        shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        prefs.setOnboardingDone(); prefs.setSeenVersion(MainViewModel.WHATS_NEW_VERSION); prefs.setTutorialDone(true); TestPerms.grant(ctx)
    }

    private fun open() {
        val vm = MainViewModel(ctx as Application)
        compose.setContent { DNDSchedulerTheme { AppRoot(vm, startOnboarding = false) } }
        compose.waitForIdle()
        compose.onNodeWithTag("tab-1").performClick(); compose.waitForIdle()
    }

    private fun waitFor(what: String, cond: () -> Boolean) {
        try { compose.waitUntil(8_000) { cond() } } catch (e: Throwable) { throw AssertionError("Timed out waiting for: $what", e) }
    }

    @Test fun master_switch_and_prayer_switches() {
        open()
        compose.onNodeWithTag("salah-master").performClick()
        waitFor("on") { prefs.current.prayer.enabled }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("prayer-asr"))
        compose.onNodeWithTag("prayer-asr").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitFor("asr off") { Prayer.ASR !in prefs.current.prayer.enabledPrayers }
    }

    @Test fun switch_to_jamaat_and_set_a_fixed_time() {
        prefs.setPrayer(PrayerConfig(enabled = true, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.ADHAN))
        open()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("salah-timing"))
        compose.onNodeWithText("At jamaat").performClick()
        waitFor("jamaat") { prefs.current.prayer.timing == com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("jamaat-maghrib"))
        compose.onNodeWithTag("jamaat-maghrib").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); compose.waitForIdle()
        compose.onNodeWithText("Fixed time").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("jamaat-save").performClick()
        waitFor("maghrib fixed") { prefs.current.prayer.jamaat[Prayer.MAGHRIB]?.fixed == true }
    }

    @Test fun search_a_city_and_pick_it() {
        open()
        compose.onNodeWithTag("salah-location").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("search-field").performTextInput("istanb")
        waitFor("result") { compose.onAllNodes(hasText("Istanbul"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasText("Istanbul"), useUnmergedTree = true).onFirst().performClick()
        waitFor("saved") { prefs.current.prayer.place.name == "Istanbul" }
        assertEquals("TR", prefs.current.prayer.place.country)
        assertEquals(CalcMethod.TURKEY, prefs.current.prayer.effectiveMethod)
        Prefs.resetForTests()
        assertEquals("Istanbul", prefs.current.prayer.place.name)
    }

    @Test fun pick_a_manual_method_then_back_to_auto() {
        open()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("salah-method"))
        compose.onNodeWithTag("salah-method").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); compose.waitForIdle()
        compose.onNodeWithTag("choice-${CalcMethod.MWL.ordinal + 1}").performScrollTo().performClick()
        waitFor("manual") { !prefs.current.prayer.methodAuto && prefs.current.prayer.method == CalcMethod.MWL }
        compose.onNodeWithTag("salah-method").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); compose.waitForIdle()
        compose.onNodeWithTag("choice-0").performScrollTo().performClick()
        waitFor("auto") { prefs.current.prayer.methodAuto }
        assertEquals(CalcMethod.IFB, prefs.current.prayer.effectiveMethod)
        assertTrue(prefs.current.prayer.place.country == "BD")
        assertFalse(prefs.current.prayer.place.isCustom)
    }

    @Test fun asr_shows_hanafi_for_bangladesh_and_can_be_changed() {
        prefs.setPrayer(PrayerConfig(enabled = true))
        open()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("salah-asr"))
        compose.onNodeWithText("Shafi’i / Standard").performClick()
        waitFor("shafii") { prefs.current.prayer.effectiveAsr == com.emtiaj.dndscheduler.engine.AsrMethod.STANDARD }
        compose.onNodeWithText("Hanafi").performClick()
        waitFor("back to hanafi, automatic again") { prefs.current.prayer.effectiveAsr == com.emtiaj.dndscheduler.engine.AsrMethod.HANAFI && prefs.current.prayer.asrAuto }
    }

    @Test fun turning_on_salah_silence_asks_for_the_mosque_times() {
        prefs.salahTipShown = false
        prefs.setPrayer(PrayerConfig(enabled = false, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.ADHAN))
        open()
        compose.onNodeWithTag("salah-master").performClick()
        waitFor("tip shown") { compose.onAllNodes(hasTestTag("salah-tip")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("salah-tip-set").performClick()
        waitFor("jamaat mode") { prefs.current.prayer.timing == com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT && prefs.current.prayer.enabled }
        assertTrue(prefs.salahTipShown)
    }

    @Test fun later_keeps_it_on_and_asks_again_next_time() {
        prefs.salahTipShown = false
        prefs.setPrayer(PrayerConfig(enabled = false))
        open()
        compose.onNodeWithTag("salah-master").performClick()
        waitFor("tip shown") { compose.onAllNodes(hasTestTag("salah-tip")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("salah-tip-later").performClick()
        waitFor("tip closed") { compose.onAllNodes(hasTestTag("salah-tip")).fetchSemanticsNodes().isEmpty() }
        assertTrue(prefs.current.prayer.enabled)
        assertTrue(!prefs.salahTipShown)
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.onFirst() = this[0]
