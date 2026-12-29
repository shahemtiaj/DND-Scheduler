package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusPlanner
import com.emtiaj.dndscheduler.engine.IslamicCalendar
import com.emtiaj.dndscheduler.engine.MosquePlaces
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerTracker
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.engine.Reminder
import com.emtiaj.dndscheduler.engine.SmartAuto
import com.emtiaj.dndscheduler.engine.WatchSleep
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.notify.Notifier
import com.emtiaj.dndscheduler.receiver.ActionReceiver
import com.emtiaj.dndscheduler.widget.WidgetActions
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 5.0 end to end: each new feature driven through the real engine, with a simulated
 * Do Not Disturb switch and real notifications.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class V50EngineTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val nm: NotificationManager get() = ctx.getSystemService(NotificationManager::class.java)
    private val quiet get() = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    private val prefs get() = Prefs.get(ctx)

    @After fun drain() { FocusEngine.awaitIdleForTests() }

    @Before fun reset() = runBlocking {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        shadowOf(ctx as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        Notifier.createChannels(ctx)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        for (f in listOf(Prefs.FILE, "v50_places", "v50_auto", "v50_islamic", "v42_tracker", "v50_milestones")) {
            ctx.getSharedPreferences(f, Context.MODE_PRIVATE).edit().clear().commit()
        }
        prefs.setMaster(true)
        prefs.setPrayer(PrayerConfig(enabled = false))
        nm.cancelAll()
    }

    private fun reconcile(reason: String = "test") = runBlocking { FocusEngine.reconcile(ctx, reason) }
    private suspend fun state() = FocusPlanner.stateAt(FocusEngine.timeline(ctx), Instant.now())
    private fun posted() = shadowOf(nm).allNotifications

    // ---- Mosque auto-silence ----

    private fun saveMosque(onlyPrayer: Boolean = false) {
        MosquePlaces.add(ctx, MosquePlaces.Mosque("m1", "Baitul Mukarram", 23.7296, 90.4126))
        MosquePlaces.setSettings(ctx, MosquePlaces.Settings(enabled = true, onlyPrayerTimes = onlyPrayer))
    }

    @Test fun arrivingAtAMosqueSilencesAndLeavingRestores() = runBlocking {
        saveMosque()
        assertFalse(quiet)
        MosquePlaces.arrived(ctx, listOf("m1"), Instant.now()); reconcile("mosque-place")
        assertTrue("DND should be on at the mosque", quiet)
        val st = state()!!
        assertEquals(QuietSource.PLACE, st.primary.source)
        assertNull("a mosque stay has no clock end", st.until)
        assertEquals(ctx.getString(R.string.until_leave), FocusEngine.noEndText(ctx, st.primary.source))
        MosquePlaces.left(ctx, listOf("m1")); reconcile("mosque-place")
        assertFalse("DND should be off after leaving", quiet)
    }

    @Test fun locationChecksSilenceAtTheMosqueEvenWithoutGeofences() = runBlocking {
        saveMosque()
        // 2 km away: nothing happens.
        assertNull(MosquePlaces.evaluate(ctx, 23.7476, 90.4126, 20f, Instant.now()))
        // Standing in the courtyard, a rough reading.
        assertEquals("arrived", MosquePlaces.evaluate(ctx, 23.7299, 90.4127, 45f, Instant.now())); reconcile("mosque-place")
        assertTrue("DND should be on at the mosque", quiet)
        // Readings jump around indoors: 170 m off with a 90 m accuracy is not leaving.
        assertNull(MosquePlaces.evaluate(ctx, 23.7311, 90.4127, 90f, Instant.now())); reconcile("mosque-place")
        assertTrue("still at the mosque", quiet)
        // Walked home, 600 m away.
        assertEquals("left", MosquePlaces.evaluate(ctx, 23.7350, 90.4126, 15f, Instant.now())); reconcile("mosque-place")
        assertFalse("sound back after leaving", quiet)
        assertNotNull(MosquePlaces.lastCheck(ctx))
    }

    @Test fun aVeryRoughReadingNeverArrives() = runBlocking {
        saveMosque()
        // A cell-tower reading 800 m rough that happens to land on the mosque.
        assertNull(MosquePlaces.evaluate(ctx, 23.7296, 90.4126, 800f, Instant.now()))
        assertNull(MosquePlaces.presence(ctx))
        // Feature off: readings are ignored.
        MosquePlaces.setSettings(ctx, MosquePlaces.Settings(enabled = false))
        assertNull(MosquePlaces.evaluate(ctx, 23.7296, 90.4126, 10f, Instant.now()))
    }

    @Test fun mosqueStayIgnoresUnknownAndOtherMosques() = runBlocking {
        saveMosque()
        MosquePlaces.arrived(ctx, listOf("removed-long-ago"), Instant.now())
        assertNull(MosquePlaces.presence(ctx))
        MosquePlaces.arrived(ctx, listOf("m1"), Instant.now().minusSeconds(600))
        val since = MosquePlaces.presence(ctx)!!.since
        MosquePlaces.arrived(ctx, listOf("m1"), Instant.now())           // repeated "enter" keeps the start
        assertEquals(since, MosquePlaces.presence(ctx)!!.since)
        MosquePlaces.left(ctx, listOf("another"))                          // leaving a different mosque
        assertNotNull(MosquePlaces.presence(ctx))
    }

    @Test fun turningItOffAtTheMosqueEndsTheStay() = runBlocking {
        saveMosque()
        MosquePlaces.arrived(ctx, listOf("m1"), Instant.now()); reconcile()
        assertTrue(quiet)
        FocusActions.endNow(ctx)
        assertFalse(quiet)
        assertNull(MosquePlaces.presence(ctx))
        reconcile()
        assertFalse("must not come back on while still at the mosque", quiet)
    }

    @Test fun mosqueFeatureOffMeansNothingHappens() = runBlocking {
        saveMosque()
        MosquePlaces.setSettings(ctx, MosquePlaces.Settings(enabled = false))
        MosquePlaces.arrived(ctx, listOf("m1"), Instant.now()); reconcile()
        assertFalse(quiet)
    }

    @Test fun mosqueStayPastTheCapEnds() = runBlocking {
        saveMosque()
        MosquePlaces.arrived(ctx, listOf("m1"), Instant.now().minusSeconds(MosquePlaces.MAX_HOURS * 3600 + 60)); reconcile()
        assertFalse(quiet)
        assertNull(MosquePlaces.presence(ctx))
    }

    @Test fun mainSwitchOffWinsOverAMosque() = runBlocking {
        saveMosque()
        prefs.setMaster(false)
        MosquePlaces.arrived(ctx, listOf("m1"), Instant.now()); reconcile()
        assertFalse(quiet)
    }

    // ---- Driving ----

    @Test fun drivingSilencesOnlyWhenTurnedOn() = runBlocking {
        SmartAuto.onDriving(ctx, true, Instant.now()); reconcile("driving")
        assertFalse("off by default", quiet)
        assertNull(SmartAuto.drivingSince(ctx))
        SmartAuto.setSettings(ctx, SmartAuto.Settings(driving = true))
        SmartAuto.onDriving(ctx, true, Instant.now()); reconcile("driving")
        assertTrue(quiet)
        assertEquals(QuietSource.DRIVING, state()!!.primary.source)
        assertNull(state()!!.until)
        SmartAuto.onDriving(ctx, false, Instant.now()); reconcile("driving")
        assertFalse(quiet)
    }

    // ---- Sleep detection (phone only) ----

    /** A time zone in which "now" is 11 pm, so the night rule passes whatever time the test runs. */
    private fun nightZone(): java.time.ZoneId {
        val h = Instant.now().atZone(java.time.ZoneOffset.UTC).hour
        var off = 23 - h; if (off > 14) off -= 24; if (off < -12) off += 24
        return java.time.ZoneOffset.ofHours(off)
    }

    @Test fun phoneSleepDetectionNeedsTwoSureReadingsAtNight() = runBlocking {
        val z = nightZone()
        assertFalse("off by default", WatchSleep.onReading(ctx, 95, Instant.now(), z))
        WatchSleep.setLiveEnabled(ctx, true)
        assertFalse("one sure reading is not enough", WatchSleep.onReading(ctx, 95, Instant.now(), z))
        assertFalse("an unsure reading resets", WatchSleep.onReading(ctx, 60, Instant.now(), z))
        assertFalse(WatchSleep.onReading(ctx, 90, Instant.now(), z))
        assertTrue(WatchSleep.onReading(ctx, 92, Instant.now(), z)); reconcile("sleep-detect")
        assertTrue(quiet)
        assertEquals(QuietSource.SLEEP_TRACK, state()!!.primary.source)
        assertNull("open-ended until you wake", state()!!.until)
        assertFalse("still asleep", WatchSleep.onReading(ctx, 70, Instant.now(), z))
        assertTrue(WatchSleep.onReading(ctx, 10, Instant.now(), z)); reconcile("sleep-detect")
        assertFalse(quiet)
    }

    @Test fun watchHoursMakeThePhoneTrustReadingsSooner() {
        WatchSleep.setLiveEnabled(ctx, true)
        WatchSleep.saveUsual(ctx, WatchSleep.Pattern(21 * 60, 5 * 60, 10))      // usually asleep 9 pm to 5 am
        val utc = java.time.ZoneOffset.UTC
        val evening = java.time.ZonedDateTime.of(2026, 12, 26, 19, 45, 0, 0, utc).toInstant()   // before 8 pm, near bedtime
        assertFalse(WatchSleep.onReading(ctx, 80, evening, utc))
        assertTrue("80% twice near the usual bedtime is enough", WatchSleep.onReading(ctx, 80, evening.plusSeconds(600), utc))
        WatchSleep.setAsleep(ctx, null)
        val lateNight = java.time.ZonedDateTime.of(2026, 12, 26, 5, 30, 0, 0, utc).toInstant()  // after usual wake-up, still night
        assertFalse(WatchSleep.onReading(ctx, 80, lateNight, utc)); assertFalse(WatchSleep.onReading(ctx, 80, lateNight, utc))
        assertNull("outside the usual hours 80% isn't enough", WatchSleep.asleepSince(ctx))
    }

    @Test fun wearOsWatchSpeaksForItselfAndThePhoneStaysOut() {
        WatchSleep.setLiveEnabled(ctx, true)
        assertTrue(WatchSleep.onMessage(ctx, "asleep", Instant.now()))
        assertEquals("a message means a Wear OS watch", WatchSleep.Watch.WEAR_OS, WatchSleep.watch(ctx))
        assertTrue(WatchSleep.onMessage(ctx, "awake", Instant.now()))
        val night = java.time.ZonedDateTime.of(2026, 12, 26, 23, 0, 0, 0, java.time.ZoneOffset.UTC).toInstant()
        repeat(3) { assertFalse("phone readings are ignored with a Wear OS watch", WatchSleep.onReading(ctx, 99, night, java.time.ZoneOffset.UTC)) }
    }

    @Test fun nightSavedInPiecesBecomesOneNight() {
        val t0 = Instant.parse("2026-12-26T17:30:00Z")   // 11:30 pm in Dhaka
        fun n(startMin: Long, endMin: Long, app: String = "com.xiaomi.wearable") = WatchSleep.Night(t0.plusSeconds(startMin * 60), t0.plusSeconds(endMin * 60), app)
        val merged = WatchSleep.merge(listOf(n(200, 420), n(0, 110), n(130, 190), n(30, 60, "com.other")))
        val mi = merged.filter { it.fromApp == "com.xiaomi.wearable" }
        assertEquals("gaps under 45 minutes join", 1, mi.size)
        assertEquals(t0, mi[0].start); assertEquals(t0.plusSeconds(420 * 60), mi[0].end)
        assertEquals("another app stays separate", 1, merged.count { it.fromApp == "com.other" })
        assertEquals("a 2-hour gap is a new night", 2, WatchSleep.merge(listOf(n(0, 100), n(220, 400))).size)
    }

    @Test fun trackerPicksTheWatchAppAndDropsCopies() {
        val t0 = Instant.parse("2026-12-25T18:00:00Z")
        fun n(day: Long, startMin: Long, endMin: Long, app: String) =
            WatchSleep.Night(t0.plusSeconds(day * 86400 + startMin * 60), t0.plusSeconds(day * 86400 + endMin * 60), app)
        val mi = "com.xiaomi.wearable"; val fit = "com.google.android.apps.fitness"
        val all = listOf(n(0, 0, 480, mi), n(0, 10, 470, fit), n(1, 0, 60, mi), n(1, 30, 500, fit))
        assertEquals("only the chosen watch's app, no naps", listOf(n(0, 0, 480, mi)), com.emtiaj.dndscheduler.engine.SleepTracker.pick(all, listOf(mi)))
        val noPref = com.emtiaj.dndscheduler.engine.SleepTracker.pick(all, emptyList())
        assertEquals("overlapping copies keep the longer one", 2, noPref.size)
        assertEquals(n(0, 0, 480, mi), noPref[0])
        assertEquals("Mi Fitness", WatchSleep.appName(ctx, mi))
    }

    @Test fun phoneStepsTickThemselvesAfterOnTimeChanges() {
        val H = com.emtiaj.dndscheduler.engine.Health
        val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
        fun ev(hoursAgo: Long, lateSec: Long = 5) = com.emtiaj.dndscheduler.model.ReliabilityEvent(plannedAt = now - hoursAgo * 3_600_000L, ranAt = now - hoursAgo * 3_600_000L + lateSec * 1000,
            type = com.emtiaj.dndscheduler.model.ReliabilityEvent.STARTED, label = "x", trigger = "alarm")
        assertFalse("three are not enough", H.learnFrom(ctx, listOf(ev(1), ev(30), ev(50)), now))
        assertFalse("one late one blocks it", H.learnFrom(ctx, listOf(ev(1), ev(30), ev(50), ev(70, 300)), now))
        assertTrue(H.learnFrom(ctx, listOf(ev(1), ev(30), ev(50), ev(70)), now))
        assertTrue("stays ticked with one late", H.learnFrom(ctx, listOf(ev(1, 300), ev(30)), now))
        assertFalse("two late ones take it away", H.learnFrom(ctx, listOf(ev(1, 300), ev(30, 200)), now))
        assertEquals(com.emtiaj.dndscheduler.ui.util.OemSettings.Brand.XIAOMI, com.emtiaj.dndscheduler.ui.util.OemSettings.brand("Xiaomi", "Redmi"))
        assertEquals(com.emtiaj.dndscheduler.ui.util.OemSettings.Brand.ASUS, com.emtiaj.dndscheduler.ui.util.OemSettings.brand("asus", "asus"))
        assertTrue(com.emtiaj.dndscheduler.ui.util.OemSettings.Brand.SAMSUNG.neverSleep && !com.emtiaj.dndscheduler.ui.util.OemSettings.Brand.SAMSUNG.autostart)
        assertFalse(com.emtiaj.dndscheduler.ui.util.OemSettings.brand("Google", "google").hasExtraSteps)
        assertFalse(com.emtiaj.dndscheduler.ui.util.OemSettings.brand("motorola", "motorola").hasExtraSteps)
    }

    @Test fun usualHoursWindowWrapsMidnight() {
        val p = WatchSleep.Pattern(23 * 60, 6 * 60, 7)
        val z = java.time.ZoneOffset.UTC
        fun at(h: Int, m: Int) = java.time.ZonedDateTime.of(2026, 12, 26, h, m, 0, 0, z).toInstant()
        assertTrue(WatchSleep.nearUsual(p, at(21, 45), z)); assertTrue(WatchSleep.nearUsual(p, at(2, 0), z))
        assertFalse(WatchSleep.nearUsual(p, at(21, 0), z)); assertFalse(WatchSleep.nearUsual(p, at(7, 0), z))
        assertFalse(WatchSleep.nearUsual(null, at(23, 30), z))
    }

    @Test fun phoneSleepDetectionIgnoresDaytime() {
        WatchSleep.setLiveEnabled(ctx, true)
        val noon = java.time.ZonedDateTime.of(2026, 12, 26, 13, 0, 0, 0, java.time.ZoneOffset.UTC).toInstant()
        repeat(4) { assertFalse(WatchSleep.onReading(ctx, 99, noon, java.time.ZoneOffset.UTC)) }
        assertNull(WatchSleep.asleepSince(ctx))
    }

    // ---- Summary after quiet time ----

    @Test fun summaryAppearsOnceWhenQuietEnds() = runBlocking {
        SmartAuto.setSettings(ctx, SmartAuto.Settings(summary = true))
        FocusActions.startQuick(ctx, 30, FocusMode.PRIORITY)
        assertTrue(quiet)
        SmartAuto.record(ctx, "a", null, "com.whatsapp")
        SmartAuto.record(ctx, "b", android.app.Notification.CATEGORY_MISSED_CALL, "com.android.dialer")
        FocusActions.endNow(ctx)
        val n = posted().firstOrNull { it.extras.getString(android.app.Notification.EXTRA_TITLE) == ctx.getString(R.string.missed_title) }
        assertNotNull("summary posted", n)
        assertTrue(n!!.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString().contains("1"))
        assertEquals(0, SmartAuto.tally(ctx).total)
    }

    @Test fun noSummaryWhenNothingCameInOrWhenOff() = runBlocking {
        SmartAuto.setSettings(ctx, SmartAuto.Settings(summary = true))
        FocusActions.startQuick(ctx, 30, FocusMode.PRIORITY); FocusActions.endNow(ctx)
        assertTrue(posted().none { it.extras.getString(android.app.Notification.EXTRA_TITLE) == ctx.getString(R.string.missed_title) })
        SmartAuto.setSettings(ctx, SmartAuto.Settings(summary = false))
        FocusActions.startQuick(ctx, 30, FocusMode.PRIORITY)
        SmartAuto.record(ctx, "c", null, "com.whatsapp")
        FocusActions.endNow(ctx)
        assertTrue(posted().none { it.extras.getString(android.app.Notification.EXTRA_TITLE) == ctx.getString(R.string.missed_title) })
    }

    // ---- Prayer check-in, end to end ----

    @Test fun checkInNotificationMarksThePrayer() = runBlocking {
        val start = Instant.now().minusSeconds(40 * 60)
        val w = QuietWindow(start, start.plusSeconds(30 * 60), FocusMode.PRIORITY, QuietSource.PRAYER, "Asr", prayer = Prayer.ASR)
        Notifier.checkIn(ctx, Reminder(w.end, "check:1", Reminder.Kind.PRAYER_CHECKIN, w), ZoneId.systemDefault())
        val n = posted().single { it.extras.getString(android.app.Notification.EXTRA_TITLE) == ctx.getString(R.string.checkin_title, "Asr") }
        assertEquals(2, n.actions.size)
        // Tap "Prayed ✓".
        val day = start.atZone(ZoneId.systemDefault()).toLocalDate()
        // Sent the way the notification button sends it, so the receiver gets its async handle.
        ctx.sendBroadcast(Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_PRAYED)
            .putExtra(ActionReceiver.EXTRA_DAY, day.toEpochDay()).putExtra(ActionReceiver.EXTRA_PRAYER, "ASR"))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        repeat(50) { if (PrayerTracker.day(ctx, day)[Prayer.ASR.ordinal] == PrayerTracker.Mark.NONE) { Thread.sleep(50); shadowOf(android.os.Looper.getMainLooper()).idle() } }
        assertEquals(PrayerTracker.Mark.PRAYED, PrayerTracker.day(ctx, day)[Prayer.ASR.ordinal])
        // Already marked: no second question.
        nm.cancelAll()
        Notifier.checkIn(ctx, Reminder(w.end, "check:1", Reminder.Kind.PRAYER_CHECKIN, w), ZoneId.systemDefault())
        assertTrue(posted().isEmpty())
    }

    @Test fun trackerWidgetCyclesAndWorksWithoutDndAccess() = runBlocking {
        shadowOf(nm).setNotificationPolicyAccessGranted(false)
        val day = LocalDate.now(prefs.current.prayer.zone)
        assertEquals(ctx.getString(R.string.widget_track_prayed, FocusEngine.prayerLabel(ctx, Prayer.ASR, false)), WidgetActions.run(ctx, WidgetActions.TRACK, Prayer.ASR.ordinal))
        assertEquals(PrayerTracker.Mark.PRAYED, PrayerTracker.day(ctx, day)[Prayer.ASR.ordinal])
        WidgetActions.run(ctx, WidgetActions.TRACK, Prayer.ASR.ordinal)
        assertEquals(PrayerTracker.Mark.MISSED, PrayerTracker.day(ctx, day)[Prayer.ASR.ordinal])
        assertNull(WidgetActions.run(ctx, WidgetActions.TRACK, 99))   // a bad index does nothing
    }

    // ---- Calendar reminders only for Salah users ----

    @Test fun calendarRemindersStayOffForPeopleNotUsingSalah() {
        val cfg = PrayerConfig(enabled = true)
        val s = IslamicCalendar.Settings()
        // Find a special night and look at the afternoon before it.
        val ev = IslamicCalendar.between(cfg, LocalDate.of(2027, 1, 1), 120).first { it.night }
        val at = ev.date.minusDays(1).atTime(16, 0).atZone(cfg.zone).toInstant()
        assertTrue("no night note unless quiet nights are on", IslamicCalendar.notices(cfg, s, at) { null }.none { it.kind == IslamicCalendar.NoticeKind.NIGHT_EVE })
        assertTrue(IslamicCalendar.notices(cfg, s.copy(nightQuiet = true), at) { null }.any { it.kind == IslamicCalendar.NoticeKind.NIGHT_EVE })
        // The engine itself: Salah off → nothing posted even on a Friday morning.
        prefs.setPrayer(PrayerConfig(enabled = false))
        reconcile()
        assertTrue(posted().none { it.extras.getString(android.app.Notification.EXTRA_TITLE) == ctx.getString(R.string.notice_kahf_title) })
    }

    // ---- Travel ----

    @Test fun travelNotificationSwitchesTheCity() = runBlocking {
        val old = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Riyadh"))
            prefs.setPrayer(PrayerConfig(enabled = true, cityId = "dhaka"))
            val city = com.emtiaj.dndscheduler.engine.Travel.suggestion(ctx)!!
            assertEquals("Asia/Riyadh", city.zone)
            Notifier.travel(ctx, city)
            assertTrue(posted().any { it.extras.getString(android.app.Notification.EXTRA_TITLE) == ctx.getString(R.string.travel_title) })
            com.emtiaj.dndscheduler.engine.Travel.switchTo(ctx, city)
            assertEquals("Asia/Riyadh", prefs.current.prayer.zone.id)
            assertNull(com.emtiaj.dndscheduler.engine.Travel.suggestion(ctx))
        } finally { java.util.TimeZone.setDefault(old) }
    }

    @Test fun keepMyCityStopsAskingForThatZone() = runBlocking {
        val old = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Riyadh"))
            prefs.setPrayer(PrayerConfig(enabled = true, cityId = "dhaka"))
            assertNotNull(com.emtiaj.dndscheduler.engine.Travel.suggestion(ctx))
            com.emtiaj.dndscheduler.engine.Travel.dismiss(ctx)
            assertNull(com.emtiaj.dndscheduler.engine.Travel.suggestion(ctx))
        } finally { java.util.TimeZone.setDefault(old) }
    }

    // ---- Notification IDs never clash ----

    @Test fun notificationIdsAreUnique() {
        fun ids(cls: Class<*>) = cls.declaredFields.filter { it.name.startsWith("ID") && it.type == Int::class.javaPrimitiveType }
            .associate { it.isAccessible = true; "${cls.simpleName}.${it.name}" to it.getInt(null) }
        val all = ids(Notifier::class.java) + ids(com.emtiaj.dndscheduler.notify.WeeklySummary::class.java)
        // The calendar reminders use ID_NOTICE_BASE + 0..3.
        val base = all.getValue("Notifier.ID_NOTICE_BASE")
        val used = all.filterKeys { it != "Notifier.ID_NOTICE_BASE" }.values.toList() + (base until base + IslamicCalendar.NoticeKind.entries.size)
        assertEquals("clash in $all", used.size, used.toSet().size)
    }

    // ---- Open-ended windows and ordinary schedules together ----

    @Test fun aScheduleAfterAMosqueStayKeepsItsRealEnd() {
        val now = Instant.now()
        val place = QuietWindow(now.minusSeconds(600), now.plusSeconds(3 * 3600), FocusMode.PRIORITY, QuietSource.PLACE, "At the mosque")
        val sched = QuietWindow(now.minusSeconds(60), now.plusSeconds(4 * 3600), FocusMode.PRIORITY, QuietSource.SCHEDULE, "Office")
        val st = FocusPlanner.stateAt(listOf(place, sched), now)!!
        assertEquals(sched.end, st.until)                     // the schedule's real end shows
        assertNull(FocusPlanner.stateAt(listOf(place), now)!!.until)
        assertNotEquals(QuietSource.PLACE, FocusPlanner.stateAt(listOf(sched), now)!!.primary.source)
    }
}
