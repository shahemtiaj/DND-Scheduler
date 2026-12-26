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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Automations and Important calls screens change real settings. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class SettingsFeaturesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = Prefs.get(ctx)
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun seed() {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.notificationPolicy = NotificationManager.Policy(0, 0, 0)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        prefs.setOnboardingDone(); prefs.setSeenVersion(MainViewModel.WHATS_NEW_VERSION); prefs.setTutorialDone(true); TestPerms.grant(ctx)
        val vm = MainViewModel(ctx as Application)
        compose.setContent { DNDSchedulerTheme { AppRoot(vm, startOnboarding = false) } }
        compose.waitForIdle()
        compose.onNodeWithTag("tab-3").performClick(); compose.waitForIdle()
    }

    private fun openRow(tag: String) {
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
    }

    private fun waitFor(what: String, cond: () -> Boolean) {
        try { compose.waitUntil(8_000) { cond() } } catch (e: Throwable) { throw AssertionError("Timed out waiting for: $what", e) }
    }

    @Test fun charging_sleep_switch() {
        openRow("open-automations")
        compose.onNodeWithTag("screen-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("auto-charging"))
        compose.onNodeWithTag("auto-charging").performClick()
        waitFor("charging on") { prefs.current.charging.enabled }
        compose.onNodeWithTag("auto-charging").performClick()
        waitFor("charging off") { !prefs.current.charging.enabled }
    }

    @Test fun repeat_callers_and_calls_from_starred() {
        openRow("open-calls")
        compose.onNodeWithTag("repeat-callers").performClick()
        waitFor("repeat callers allowed") { nm.notificationPolicy.priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS != 0 }
        compose.onAllNodes(androidx.compose.ui.test.hasText("Starred"))[0].performClick()
        waitFor("starred callers") {
            nm.notificationPolicy.priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_CALLS != 0 &&
                nm.notificationPolicy.priorityCallSenders == NotificationManager.Policy.PRIORITY_SENDERS_STARRED
        }
        assertTrue(true)
    }
}
