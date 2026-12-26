package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusTimer
import com.emtiaj.dndscheduler.engine.QuickFocus
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.notify.Live
import com.emtiaj.dndscheduler.notify.Notifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LiveNotificationTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun setUp() {
        // Start from clean settings: an earlier test class may have left the cached Prefs behind.
        Prefs.resetForTests()
        ctx.getSharedPreferences(Prefs.FILE, android.content.Context.MODE_PRIVATE).edit().clear().commit()
        TestPerms.grant(ctx)
        Notifier.createChannels(ctx)
    }

    @Test fun progress_runs_from_zero_to_full() {
        val s = Instant.parse("2026-12-16T10:00:00Z"); val e = s.plusSeconds(3600)
        assertEquals(0, Live.progress(s, e, s.minusSeconds(5)))
        assertEquals(500, Live.progress(s, e, s.plusSeconds(1800)))
        assertEquals(1000, Live.progress(s, e, e.plusSeconds(5)))
    }

    @Test fun line_moves_often_for_short_windows_and_once_a_minute_for_long_ones() {
        assertEquals(15_000L, Live.tickFor(java.time.Duration.ofMinutes(30)))
        assertEquals(60_000L, Live.tickFor(java.time.Duration.ofHours(8)))
    }

    @Test fun prayer_card_marks_the_jamaat() {
        val now = Instant.now()
        val jamaat = now.plusSeconds(300)
        Prefs.get(ctx).liveCard = "Dhuhr|${now.minusSeconds(600).toEpochMilli()}|${now.plusSeconds(1200).toEpochMilli()}|mosque|${jamaat.toEpochMilli()}"
        Notifier.postWindowCard(ctx, now)
        val n = shadowOf(nm).allNotifications.single()
        assertEquals("Jamaat " + com.emtiaj.dndscheduler.ui.util.TimeFormat.time(ctx, jamaat), n.extras.getString("android.subText"))
        assertTrue(n.extras.getInt("android.progress") in 320..345)
    }

    @Test fun chip_reads_short() {
        val now = Instant.parse("2026-12-16T10:00:00Z")
        assertEquals("25m", Live.chip(ctx, now.plusSeconds(25 * 60), now))
        assertEquals("1h 5m", Live.chip(ctx, now.plusSeconds(65 * 60), now))
    }

    @Test fun timer_card_has_a_live_progress_bar() {
        val now = Instant.now()
        val t = FocusTimer(now.minusSeconds(10 * 60), 25, 5, 4, FocusMode.PRIORITY)
        Notifier.updateTimer(ctx, t, now)
        val n = shadowOf(nm).allNotifications.single()
        val max = n.extras.getInt("android.progressMax"); val p = n.extras.getInt("android.progress")
        assertEquals(1000, max)
        assertTrue("about 10 of 115 minutes done, was $p", p in 80..95)
        assertTrue(n.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
    }

    @Test fun quick_focus_and_schedule_cards_are_live_and_clear_when_done() {
        val now = Instant.now()
        Notifier.updateQuickFocus(ctx, QuickFocus(now.minusSeconds(15 * 60), now.plusSeconds(15 * 60), FocusMode.PRIORITY))
        assertEquals(1, shadowOf(nm).allNotifications.size)
        assertTrue(shadowOf(nm).allNotifications.single().extras.getInt("android.progress") in 490..510)
        Prefs.get(ctx).liveCard = "Fajr|${now.minusSeconds(600).toEpochMilli()}|${now.plusSeconds(1200).toEpochMilli()}"
        Notifier.postWindowCard(ctx, now)
        assertEquals("notifs=" + shadowOf(nm).allNotifications.map { it.extras.getString("android.title") } + " card=" + Prefs.get(ctx).liveCard + " notify=" + Prefs.get(ctx).current.notifyTransitions + " enabled=" + nm.areNotificationsEnabled() + " now=" + now + " ch=" + nm.notificationChannels.map { it.id + ":" + it.importance },
            2, shadowOf(nm).allNotifications.size)
        assertTrue(Live.anyLive(ctx))
        Notifier.updateQuickFocus(ctx, null)
        Prefs.get(ctx).liveCard = ""
        Notifier.postWindowCard(ctx, now)
        assertEquals(0, shadowOf(nm).allNotifications.size)
        assertTrue(!Live.anyLive(ctx))
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PlayLinkTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun rate_opens_the_google_play_app_not_another_store() {
        com.emtiaj.dndscheduler.ui.util.SystemIntents.playStore(app)
        val i = shadowOf(app).nextStartedActivity
        assertEquals("com.android.vending", i.`package`)
        assertEquals("market://details?id=com.emtiaj.dndscheduler", i.dataString)
    }

    @Test fun more_apps_opens_the_developer_page_on_google_play() {
        com.emtiaj.dndscheduler.ui.util.SystemIntents.playDeveloper(app)
        val i = shadowOf(app).nextStartedActivity
        assertEquals("com.android.vending", i.`package`)
        assertTrue(i.dataString!!.contains("pub:Shah%20Emtiaj"))
    }
}
