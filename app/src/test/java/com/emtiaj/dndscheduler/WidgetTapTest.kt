package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import com.emtiaj.dndscheduler.widget.BedtimeWidget
import com.emtiaj.dndscheduler.widget.QuickFocusWidget
import com.emtiaj.dndscheduler.widget.ToggleWidget
import com.emtiaj.dndscheduler.widget.WidgetActionActivity
import com.emtiaj.dndscheduler.widget.WidgetActions
import com.emtiaj.dndscheduler.widget.WidgetContent
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Taps the real buttons of the real widgets and follows what happens, the way a launcher would:
 * the tap must open WidgetActionActivity (not a broadcast, which some phones block), and that
 * screen must really start or end the silence.
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class WidgetTapTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
    }

    @After fun drain() { FocusEngine.awaitIdleForTests() }

    private fun render(widget: GlanceAppWidget, size: DpSize): View = runBlocking {
        val content = (widget as WidgetContent).content(ctx)
        val rv = GlanceRemoteViews().compose(ctx, size) { content() }.remoteViews
        val parent = FrameLayout(ctx)
        rv.apply(ctx, parent)
    }

    private fun find(root: View, text: String): View? {
        if (root is TextView && root.text?.toString() == text) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) find(root.getChildAt(i), text)?.let { return it }
        return null
    }

    /** Clicks the nearest clickable view around [text] and returns the screen it opened. */
    private fun tap(root: View, text: String): android.content.Intent {
        var v: View? = find(root, text)
        assertNotNull("no \"$text\" on the widget", v)
        while (v != null && !v.hasOnClickListeners()) v = v.parent as? View
        assertNotNull("\"$text\" is not a button", v)
        v!!.performClick()
        val started = shadowOf(ctx as Application).nextStartedActivity
        assertNotNull("tapping \"$text\" opened nothing", started)
        return started
    }

    private fun runScreen(intent: android.content.Intent) {
        Robolectric.buildActivity(WidgetActionActivity::class.java, intent).create()
        // The work runs in the background and shows a toast on the main thread: let both run.
        val job = WidgetActions.lastJob
        val until = System.currentTimeMillis() + 20_000
        while (job != null && !job.isCompleted && System.currentTimeMillis() < until) {
            shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(10)
        }
        assertTrue("the tap's work never finished", job == null || job.isCompleted)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        FocusEngine.awaitIdleForTests()
    }

    @Test fun quick_focus_30m_button_starts_silence() {
        val view = render(QuickFocusWidget(), DpSize(320.dp, 150.dp))
        val intent = tap(view, TimeFormat.duration(ctx, 30))
        assertEquals(WidgetActionActivity::class.java.name, intent.component?.className)
        assertEquals(30, intent.getIntExtra(WidgetActions.EXTRA_MINUTES, -1))
        runScreen(intent)
        val q = Prefs.get(ctx).current.quick
        assertNotNull("30m did not start Quick Focus", q)
        val mins = (q!!.until!!.epochSecond - q.startedAt.epochSecond) / 60
        assertEquals(30L, mins)
    }

    @Test fun end_button_ends_silence() {
        runBlocking { FocusActions.startQuick(ctx, 45) }
        FocusEngine.awaitIdleForTests()
        val view = render(QuickFocusWidget(), DpSize(320.dp, 150.dp))
        runScreen(tap(view, ctx.getString(R.string.action_end)))
        assertNull(Prefs.get(ctx).current.quick)
    }

    @Test fun every_button_opens_its_own_action() {
        val view = render(QuickFocusWidget(), DpSize(320.dp, 250.dp))
        val seen = listOf(TimeFormat.duration(ctx, 30), TimeFormat.duration(ctx, 60), TimeFormat.duration(ctx, 120), "∞",
            ctx.getString(R.string.until_next_alarm)).map { tap(view, it).data.toString() }
        assertEquals("each button needs its own address, or Android merges them", seen.size, seen.toSet().size)
    }

    @Test fun bedtime_sleep_now_starts_silence() {
        val view = render(BedtimeWidget(), DpSize(320.dp, 150.dp))
        runScreen(tap(view, ctx.getString(R.string.bedtime_sleep_now)))
        assertNotNull(Prefs.get(ctx).current.quick)
    }

    @Test fun one_tap_widget_toggles() {
        val view = render(ToggleWidget(), DpSize(110.dp, 110.dp))
        var v: View? = view
        // The whole tile is the button.
        fun firstClickable(x: View): View? {
            if (x.hasOnClickListeners()) return x
            if (x is ViewGroup) for (i in 0 until x.childCount) firstClickable(x.getChildAt(i))?.let { return it }
            return null
        }
        v = firstClickable(view)
        assertNotNull(v)
        v!!.performClick()
        val intent = shadowOf(ctx as Application).nextStartedActivity
        assertTrue(intent.action!!.endsWith(WidgetActions.TOGGLE))
        runScreen(intent)
        assertNotNull(Prefs.get(ctx).current.quick)
    }
}
