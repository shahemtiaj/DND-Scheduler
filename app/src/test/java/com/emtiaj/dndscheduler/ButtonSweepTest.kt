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
import org.junit.Before
import org.junit.Rule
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
}
