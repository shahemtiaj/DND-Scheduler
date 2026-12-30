package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerTiming
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performTextInput
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Taps every button on every main screen, one at a time from a fresh start, and checks that
 * nothing crashes and that buttons which leave the app point somewhere real.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class ButtonSweepTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)
    private val generation = mutableIntStateOf(0)

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun seed() {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.notificationPolicy = NotificationManager.Policy(0, 0, 0)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        val prefs = Prefs.get(ctx)
        prefs.setOnboardingDone(); prefs.setSeenVersion(MainViewModel.WHATS_NEW_VERSION); prefs.setTutorialDone(true); TestPerms.grant(ctx)
        prefs.setPrayer(PrayerConfig(enabled = true, timing = PrayerTiming.JAMAAT))
        runBlocking {
            val h = java.time.LocalTime.now().hour
            DndDatabase.get(ctx).dndDao().insert(com.emtiaj.dndscheduler.model.DndSchedule(name = "Office", startHour = (h + 3) % 24, startMinute = 0, endHour = (h + 5) % 24, endMinute = 0, mode = com.emtiaj.dndscheduler.model.FocusMode.ALARMS.id))
        }
        // 5.0 data, so the new screens have their full set of buttons.
        com.emtiaj.dndscheduler.engine.MosquePlaces.add(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Mosque("m1", "Baitul Mukarram", 23.7296, 90.4126))
        com.emtiaj.dndscheduler.engine.MosquePlaces.setSettings(ctx, com.emtiaj.dndscheduler.engine.MosquePlaces.Settings(enabled = true))
        com.emtiaj.dndscheduler.engine.PrayerTracker.set(ctx, java.time.LocalDate.now().minusDays(2), com.emtiaj.dndscheduler.engine.Prayer.FAJR, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED)
        val vm = MainViewModel(ctx as Application)
        compose.setContent { DNDSchedulerTheme { key(generation.intValue) { AppRoot(vm, startOnboarding = false) } } }
        compose.waitForIdle()
    }

    private fun label(n: SemanticsNode, i: Int): String {
        val c = n.config
        val tag = c.getOrNull(SemanticsProperties.TestTag)
        val text = c.getOrNull(SemanticsProperties.Text)?.joinToString(" ")
            ?: n.children.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString(" ")
        val desc = c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
        return listOfNotNull(tag, text.takeIf { it.isNotBlank() }, desc).joinToString(" | ").ifEmpty { "node#$i" }
    }

    /** Fresh start, then [open] the screen being swept. */
    private fun restart(open: () -> Unit) {
        generation.intValue++
        compose.waitForIdle()
        open()
        compose.waitForIdle()
    }

    private fun sweep(name: String, open: () -> Unit) {
        val inList = hasAnyAncestor(hasTestTag("screen-list"))
        val clickable = SemanticsMatcher("enabled click") { it.config.contains(SemanticsActions.OnClick) && !it.config.contains(SemanticsProperties.Disabled) }
        val done = mutableSetOf<String>()
        val external = mutableListOf<String>()
        var guard = 0
        while (guard++ < 120) {
            restart(open)
            val rows = compose.onNodeWithTag("screen-list").fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.CollectionInfo)?.rowCount ?: 1
            var clicked: String? = null
            loop@ for (idx in 0 until rows) {
                compose.onNodeWithTag("screen-list").performScrollToIndex(idx); compose.waitForIdle()
                val nodes = compose.onAllNodes(clickable and inList, useUnmergedTree = false)
                val found = nodes.fetchSemanticsNodes()
                for ((j, n) in found.withIndex()) {
                    val key = label(n, j)
                    if (key in done) continue
                    done += key
                    nodes[j].performSemanticsAction(SemanticsActions.OnClick)
                    compose.waitForIdle()
                    shadowOf(ctx as Application).nextStartedActivity?.let { i ->
                        assertTrue("$name / $key opened an empty intent", i.action != null || i.component != null)
                        external += "$key -> ${i.action} ${i.dataString ?: ""} ${i.`package` ?: ""}"
                    }
                    clicked = key
                    break@loop
                }
            }
            if (clicked == null) break
        }
        println("SWEEP $name: ${done.size} buttons")
        done.forEach { println("  - $it") }
        external.forEach { println("  -> $it") }
        assertTrue("$name: no buttons found", done.isNotEmpty())
    }

    private fun tab(i: Int) { compose.onNodeWithTag("tab-$i").performClick() }

    private fun settingsRow(tag: String) {
        tab(3); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test fun today() = sweep("Today") { tab(0) }
    @Test fun salah() = sweep("Salah") { tab(1) }
    @Test fun insights() = sweep("Insights") { tab(2) }
    @Test fun settings() = sweep("Settings") { tab(3) }
    @Test fun about() = sweep("About") { settingsRow("open-about") }
    @Test fun automations() = sweep("Automations") { settingsRow("open-automations") }
    @Test fun calls() = sweep("Calls") { settingsRow("open-calls") }
    @Test fun mosques() = sweep("Mosques") { salahRow("places-card") }
    @Test fun islamicCalendar() = sweep("Islamic calendar") { salahRow("cal-card") }

    private fun salahRow(tag: String) {
        tab(1); compose.waitForIdle()
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    // ---- 5.0 flows, step by step ----

    private fun waitFor(tag: String, ms: Long = 8000) {
        compose.waitUntil(ms) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun mosqueSearchAddAndPermissionPrompt() {
        restart { salahRow("places-card") }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("places-search"))
        compose.onNodeWithTag("places-search").performTextInput("mukarram")
        waitFor("places-results")
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("places-results"))
        val before = com.emtiaj.dndscheduler.engine.MosquePlaces.mosques(ctx).size
        compose.onAllNodes(SemanticsMatcher("add button") { (it.config.getOrNull(SemanticsProperties.TestTag) ?: "").startsWith("places-add-") }).onFirst().performClick()
        compose.waitForIdle()
        assertEquals(before + 1, com.emtiaj.dndscheduler.engine.MosquePlaces.mosques(ctx).size)
        // No background location yet: the explanation comes first, then Android's own prompt.
        waitFor("places-allow")
        compose.onNodeWithTag("places-allow").performClick(); compose.waitForIdle()
        val i = shadowOf(ctx as Application).nextStartedActivity
        assertNotNull("a permission prompt opens", i)
    }

    @Test fun locationDisclosureSaysWhatIsCollectedBeforeAndroidAsks() {
        com.emtiaj.dndscheduler.engine.MosquePlaces.run { setSettings(ctx, settings(ctx).copy(enabled = false)) }
        restart { salahRow("places-card") }
        compose.onAllNodesWithTag("places-switch", useUnmergedTree = true).onFirst().performClick(); compose.waitForIdle()
        waitFor("places-disclosure")
        // Play's Prominent Disclosure: the data, the purpose, background use and where it goes, in the app.
        val text = compose.onAllNodes(hasAnyAncestor(hasTestTag("places-disclosure")), useUnmergedTree = true).fetchSemanticsNodes()
            .joinToString(" ") { n -> n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty() }
        listOf("collects and uses your location", "even when the app is closed or not in use", "approximate location",
            "Google Maps", "OpenStreetMap", "not sold", "Allow all the time").forEach { assertTrue("disclosure mentions: $it", text.contains(it)) }
        compose.onNodeWithTag("privacy-link").assertExists()
        assertNull("no permission prompt before the user agrees", shadowOf(ctx as Application).peekNextStartedActivity())
        compose.onNodeWithTag("places-allow").performClick(); compose.waitForIdle()
        assertNotNull("Android's prompt follows the agreement", shadowOf(ctx as Application).nextStartedActivity)
        assertTrue(com.emtiaj.dndscheduler.engine.MosquePlaces.onlineOk(ctx))
    }

    @Test fun onlineSearchAsksBeforeSendingAPosition() {
        shadowOf(ctx as Application).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        com.emtiaj.dndscheduler.engine.MosquePlaces.setOnlineOk(ctx, false)
        restart { salahRow("places-card") }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("places-online"))
        compose.onNodeWithTag("places-online").performClick(); compose.waitForIdle()
        waitFor("places-online-consent")
        compose.onNodeWithTag("places-online-decline").performClick(); compose.waitForIdle()
        assertFalse("declining keeps the search on the phone", com.emtiaj.dndscheduler.engine.MosquePlaces.onlineOk(ctx))
        compose.onNodeWithTag("places-online").performClick(); compose.waitForIdle()
        waitFor("places-online-consent")
        compose.onNodeWithTag("places-online-agree").performClick(); compose.waitForIdle()
        assertTrue(com.emtiaj.dndscheduler.engine.MosquePlaces.onlineOk(ctx))
    }

    @Test fun mosqueSharedFromGoogleMaps() {
        com.emtiaj.dndscheduler.ui.salah.MosqueInbox.pending =
            "Baitul Mukarram National Mosque\nhttps://www.google.com/maps/place/Baitul/@23.72,90.41,17z/data=!3d23.7296!4d90.4126"
        restart { salahRow("places-card") }
        waitFor("places-confirm")
        compose.onNodeWithTag("places-confirm").performClick(); compose.waitForIdle()
        val m = com.emtiaj.dndscheduler.engine.MosquePlaces.mosques(ctx).first { it.name == "Baitul Mukarram National Mosque" }
        assertEquals(23.7296, m.lat, 1e-6); assertEquals(90.4126, m.lng, 1e-6)
    }

    @Test fun qiblaAndPoster() {
        // FileProvider caches its folder paths in a static map; earlier tests' simulated phones left theirs behind.
        runCatching { androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.let { (it.get(null) as MutableMap<*, *>).clear() } }
        restart { tab(1) }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("tool-qibla"))
        compose.onNodeWithTag("tool-qibla").performClick(); compose.waitForIdle()
        waitFor("qibla-hint")
        compose.onNodeWithTag("qibla-hint").assertExists()
        restart { tab(1) }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("tool-poster"))
        compose.onNodeWithTag("tool-poster").performClick(); compose.waitForIdle()
        waitFor("poster-share")
        compose.onNodeWithTag("poster-share").performClick(); compose.waitForIdle()
        val i = shadowOf(ctx as Application).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_CHOOSER, i.action)
        val send = i.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        assertEquals("image/png", send.type)
        assertNotNull(send.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM))
    }

    @Test fun calendarMonthsMove() {
        restart { salahRow("cal-card") }
        fun title() = compose.onNodeWithTag("cal-month").fetchSemanticsNode().let { n ->
            n.children.flatMap { c -> c.config.getOrNull(SemanticsProperties.Text).orEmpty() + c.children.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() } }.joinToString()
        }
        val t0 = compose.onAllNodes(hasAnyAncestor(hasTestTag("cal-month")) and SemanticsMatcher("text") { it.config.contains(SemanticsProperties.Text) }).fetchSemanticsNodes().first().config[SemanticsProperties.Text].joinToString()
        compose.onNodeWithTag("cal-next").performClick(); compose.waitForIdle(); Thread.sleep(400); compose.waitForIdle()
        val t1 = compose.onAllNodes(hasAnyAncestor(hasTestTag("cal-month")) and SemanticsMatcher("text") { it.config.contains(SemanticsProperties.Text) }).fetchSemanticsNodes().first().config[SemanticsProperties.Text].joinToString()
        assertTrue("$t0 -> $t1", t0 != t1)
        compose.onNodeWithTag("cal-prev").performClick(); compose.onNodeWithTag("cal-prev").performClick(); compose.waitForIdle()
    }

    @Test fun trackerTapMarksAPrayer() {
        restart { tab(1) }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("tracker-asr"))
        compose.onNodeWithTag("tracker-asr").performClick(); compose.waitForIdle()
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED,
            com.emtiaj.dndscheduler.engine.PrayerTracker.day(ctx, java.time.LocalDate.now(Prefs.get(ctx).current.prayer.zone))[com.emtiaj.dndscheduler.engine.Prayer.ASR.ordinal])
    }

    @Test fun travelCardSwitchesCity() {
        val old = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Riyadh"))
            Prefs.get(ctx).setPrayer(PrayerConfig(enabled = true, cityId = "dhaka"))
            restart { }
            waitFor("travel-card-yes")
            compose.onNodeWithTag("travel-card-yes").performClick(); compose.waitForIdle()
            compose.waitUntil(5000) { Prefs.get(ctx).current.prayer.zone.id == "Asia/Riyadh" }
        } finally { java.util.TimeZone.setDefault(old) }
    }

    @Test fun suggestionCardMakesASchedule() {
        runBlocking {
            val zone = java.time.ZoneId.systemDefault()
            val today = java.time.LocalDate.now(zone)
            for (d in listOf(1, 2, 4, 5)) {
                val st = today.minusDays(d.toLong()).atTime(21, 0).atZone(zone).toInstant().toEpochMilli()
                DndDatabase.get(ctx).usageDao().insert(com.emtiaj.dndscheduler.model.DndUsage(startTimeMillis = st, endTimeMillis = st + 3_600_000L,
                    durationMillis = 3_600_000L, label = "Quick Focus", kind = com.emtiaj.dndscheduler.model.DndUsage.KIND_QUICK))
            }
        }
        restart { }
        waitFor("suggest-card-yes")
        val before = runBlocking { DndDatabase.get(ctx).dndDao().getAll().size }
        compose.onNodeWithTag("suggest-card-yes").performClick(); compose.waitForIdle()
        compose.waitUntil(5000) { runBlocking { DndDatabase.get(ctx).dndDao().getAll().size } == before + 1 }
        val s = runBlocking { DndDatabase.get(ctx).dndDao().getAll() }.first { it.startHour == 21 }
        assertEquals(22, s.endHour)
    }
}
