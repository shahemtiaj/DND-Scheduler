package com.emtiaj.dndscheduler

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.CrashLog
import com.emtiaj.dndscheduler.engine.EidKind
import com.emtiaj.dndscheduler.engine.ExtraLabels
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.MosqueQuiet
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.model.FocusMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class V42FeaturesTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Asia/Dhaka")
    private val labels = ExtraLabels("Tahajjud", "Eid ul-Fitr", "Eid ul-Adha")
    private fun at(y: Int, mo: Int, d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(y, mo, d, h, m, 0, 0, zone).toInstant()

    // ---- Tahajjud ----

    @Test fun tahajjudEndsBeforeFajrAndIsOffByDefault() {
        val date = LocalDate.of(2026, 12, 20)
        assertNull(PrayerSilence.tahajjudWindow(PrayerConfig(enabled = true), date))
        val cfg = PrayerConfig(enabled = true, tahajjud = true, tahajjudMinutes = 40, tahajjudBeforeFajr = 20)
        val (start, end) = PrayerSilence.tahajjudWindow(cfg, date)!!
        val fajr = ZonedDateTime.of(date, PrayerSilence.times(cfg, date).times.getValue(Prayer.FAJR), cfg.zone)
        assertEquals(fajr.minusMinutes(20), end)
        assertEquals(40, java.time.Duration.between(start, end).toMinutes())
    }

    @Test fun tahajjudShowsUpInTheDaysWindows() {
        val cfg = PrayerConfig(enabled = true, tahajjud = true)
        val ws = PrayerSilence.windows(cfg, at(2026, 12, 20, 0), at(2026, 12, 20, 23, 59), labels) { p, _ -> p.name }
        assertTrue(ws.any { it.label == "Tahajjud" && it.source == QuietSource.PRAYER })
    }

    // ---- Eid ----

    @Test fun eidFallsOnceEachIn2027() {
        val cfg = PrayerConfig(enabled = true)
        var d = LocalDate.of(2027, 1, 1)
        val found = mutableListOf<Pair<LocalDate, EidKind>>()
        while (d.year == 2027) { cfg.eidOn(d)?.let { found += d to it }; d = d.plusDays(1) }
        assertEquals(listOf(EidKind.FITR, EidKind.ADHA), found.map { it.second })
        // Eid ul-Fitr 2027 is expected around 9–10 March, Eid ul-Adha around 16–17 May.
        assertTrue(found[0].first.toString(), found[0].first.month == java.time.Month.MARCH)
        assertTrue(found[1].first.toString(), found[1].first.month == java.time.Month.MAY)
    }

    @Test fun eidWindowOnlyOnEidMorning() {
        val cfg = PrayerConfig(enabled = true)
        var d = LocalDate.of(2027, 1, 1)
        while (cfg.eidOn(d) == null) d = d.plusDays(1)
        val (s, e) = PrayerSilence.eidWindow(cfg, d)!!
        assertEquals(8, s.hour); assertEquals(60, java.time.Duration.between(s, e).toMinutes())
        assertNull(PrayerSilence.eidWindow(cfg, d.plusDays(1)))
        assertNull(PrayerSilence.eidWindow(cfg.copy(eid = false), d))
        val ws = PrayerSilence.windows(cfg, s.toInstant().minusSeconds(60), e.toInstant(), labels) { p, _ -> p.name }
        assertTrue(ws.any { it.label == "Eid ul-Fitr" })
    }

    @Test fun newPrayerSettingsSurviveARestart() {
        val prefs = Prefs.get(ctx)
        val cur = prefs.current.prayer
        prefs.setPrayer(cur.copy(tahajjud = true, tahajjudMinutes = 45, tahajjudBeforeFajr = 15, eid = false, eidTime = 7 * 60 + 30, eidMinutes = 90))
        val p = prefs.current.prayer
        assertTrue(p.tahajjud); assertEquals(45, p.tahajjudMinutes); assertEquals(15, p.tahajjudBeforeFajr)
        assertEquals(false, p.eid); assertEquals(450, p.eidTime); assertEquals(90, p.eidMinutes)
    }

    // ---- I'm at the mosque ----

    private fun w(start: Instant, min: Long) = QuietWindow(start, start.plusSeconds(min * 60), FocusMode.PRIORITY, QuietSource.PRAYER, "x")

    @Test fun mosqueInsideAWindowRunsTenMinutesPastItsEnd() {
        val now = at(2026, 12, 20, 13, 10)
        val win = w(at(2026, 12, 20, 13, 0), 25)
        assertEquals(win.end.plusSeconds(600), MosqueQuiet.until(listOf(win), now))
    }

    @Test fun mosqueBeforeAJamaatWaitsForIt() {
        val now = at(2026, 12, 20, 12, 30)
        val soon = w(at(2026, 12, 20, 13, 0), 25)
        val later = w(at(2026, 12, 20, 16, 0), 25)
        assertEquals(soon.end.plusSeconds(600), MosqueQuiet.until(listOf(later, soon), now))
    }

    @Test fun mosqueWithNoPrayerNearbyIs45Minutes() {
        val now = at(2026, 12, 20, 10, 0)
        assertEquals(now.plusSeconds(45 * 60), MosqueQuiet.until(listOf(w(at(2026, 12, 20, 13, 0), 25)), now))
        assertEquals(now.plusSeconds(45 * 60), MosqueQuiet.until(emptyList(), now))
    }

    @Test fun mosqueButtonStartsAMarkedQuickFocus(): Unit = runBlocking {
        val prefs = Prefs.get(ctx)
        val until = FocusActions.startAtMosque(ctx)
        val q = prefs.current.quick
        assertNotNull(q)
        assertTrue(q!!.atMosque)
        assertEquals(until, q.until)
        assertTrue(until.isAfter(Instant.now()))
        assertTrue(until.isBefore(Instant.now().plusSeconds(4 * 3600)))
        FocusActions.endNow(ctx)
        Unit
    }

    // ---- Crash report ----

    @Test fun crashIsKeptUntilSentOrDismissed() {
        CrashLog.clear(ctx)
        assertNull(CrashLog.pending(ctx))
        CrashLog.record(ctx, IllegalStateException("boom"), "main", Instant.parse("2026-12-25T10:00:00Z"))
        val text = CrashLog.pending(ctx)!!
        assertTrue(text.contains("IllegalStateException"))
        assertTrue(text.contains("boom"))
        assertTrue(text.contains(BuildConfig.VERSION_NAME))
        CrashLog.clear(ctx)
        assertNull(CrashLog.pending(ctx))
    }

    // ---- Qibla ----

    @Test fun qiblaBearingsMatchKnownValues() {
        assertEquals(277.6, com.emtiaj.dndscheduler.engine.Qibla.bearing(23.8103, 90.4125), 1.0)   // Dhaka
        assertEquals(119.0, com.emtiaj.dndscheduler.engine.Qibla.bearing(51.5074, -0.1278), 1.0)   // London
        assertEquals(58.5, com.emtiaj.dndscheduler.engine.Qibla.bearing(40.7128, -74.0060), 1.0)   // New York
        assertEquals(-10.0, com.emtiaj.dndscheduler.engine.Qibla.delta(5.0, 355.0), 0.001)
        assertEquals(20.0, com.emtiaj.dndscheduler.engine.Qibla.delta(350.0, 10.0), 0.001)
    }

    // ---- Prayer tracker ----

    private val T = com.emtiaj.dndscheduler.engine.PrayerTracker
    private fun full() = List(5) { com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED }

    @Test fun streakCountsWholeDaysAndForgivesAnUnfinishedToday() {
        val today = LocalDate.of(2026, 12, 26)
        val h = mapOf(today.minusDays(1) to full(), today.minusDays(2) to full(), today.minusDays(4) to full(),
            today to T.decode("PP..."))
        val s = T.compute(h, today)
        assertEquals(2, s.streak); assertEquals(2, s.todayDone)
        assertEquals(3, T.compute(h + (today to full()), today).streak)
        assertEquals(0, T.compute(mapOf(today.minusDays(1) to T.decode("PPMPP")), today).streak)
    }

    @Test fun missedPrayersBecomeQazaAndCanBeMadeUp() {
        ctx.getSharedPreferences("v42_tracker", Context.MODE_PRIVATE).edit().clear().commit()
        val d = LocalDate.now()
        T.set(ctx, d.minusDays(3), Prayer.FAJR, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED)
        T.set(ctx, d, Prayer.ASR, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED)
        assertEquals(2, T.stats(ctx, d).owed)
        assertTrue(T.makeUpOne(ctx))
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MADE_UP, T.day(ctx, d.minusDays(3))[0])  // oldest first
        assertEquals(1, T.stats(ctx, d).owed)
        // Tapping cycles: none → prayed → missed → none.
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED, T.cycle(ctx, d, Prayer.ISHA))
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED, T.cycle(ctx, d, Prayer.ISHA))
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.NONE, T.cycle(ctx, d, Prayer.ISHA))
    }

    @Test fun checkInIsPlannedWhenAPrayerWindowEnds() {
        val start = at(2026, 12, 26, 13, 0)
        val win = QuietWindow(start, start.plusSeconds(25 * 60), FocusMode.PRIORITY, QuietSource.PRAYER, "Dhuhr", prayer = Prayer.DHUHR)
        val tahajjud = QuietWindow(start.plusSeconds(3600), start.plusSeconds(5400), FocusMode.PRIORITY, QuietSource.PRAYER, "Tahajjud")
        val s = Prefs.get(ctx).current
        val plan = com.emtiaj.dndscheduler.engine.Reminders.plan(s, listOf(win, tahajjud), start.minusSeconds(60), null, checkIn = true)
        val checks = plan.filter { it.kind == com.emtiaj.dndscheduler.engine.Reminder.Kind.PRAYER_CHECKIN }
        assertEquals(listOf(win.end), checks.map { it.at })
        assertNotNull(com.emtiaj.dndscheduler.engine.Reminders.dueCheckIn(plan, win.end.plusSeconds(120)))
        assertNull(com.emtiaj.dndscheduler.engine.Reminders.dueCheckIn(plan, win.end.plusSeconds(3600)))
        assertTrue(com.emtiaj.dndscheduler.engine.Reminders.plan(s, listOf(win), start.minusSeconds(60), null, checkIn = false)
            .none { it.kind == com.emtiaj.dndscheduler.engine.Reminder.Kind.PRAYER_CHECKIN })
    }

    // ---- Smart suggestions ----

    private val S = com.emtiaj.dndscheduler.engine.Suggestions
    private fun ses(day: Int, h: Int, m: Int, len: Long) = com.emtiaj.dndscheduler.engine.Suggestions.Session(at(2026, 12, day, h, m), len)

    @Test fun repeatedQuietTimeBecomesASuggestion() {
        val list = listOf(ses(10, 22, 20, 480), ses(11, 22, 40, 470), ses(13, 22, 30, 500), ses(14, 22, 25, 480), ses(15, 14, 0, 60))
        val sg = S.analyze(list, emptyList(), zone)!!
        assertEquals(22 * 60 + 30, sg.startMinute)
        assertEquals(4, sg.days)
        assertEquals(480, sg.endMinute - sg.startMinute)
    }

    @Test fun suggestionsWorkAcrossMidnightAndSkipCoveredTimes() {
        val list = listOf(ses(10, 23, 50, 60), ses(11, 0, 5, 60), ses(12, 23, 55, 60), ses(14, 0, 0, 60))
        val sg = S.analyze(list, emptyList(), zone)!!
        assertTrue(sg.startMinute == 0 || sg.startMinute == 23 * 60 + 45 || sg.startMinute == 1425)
        assertNull(S.analyze(list, listOf(com.emtiaj.dndscheduler.engine.Suggestions.Span(23 * 60, 7 * 60)), zone))
        assertNull(S.analyze(list.take(3), emptyList(), zone))  // three days is not a habit yet
    }

    // ---- Travel ----

    @Test fun travelOffersACityInTheNewZone() {
        val cfg = PrayerConfig(enabled = true, cityId = "dhaka")
        val now = at(2026, 12, 26, 12)
        assertTrue(com.emtiaj.dndscheduler.engine.Travel.zoneMismatch(cfg, ZoneId.of("Asia/Riyadh"), now))
        assertTrue(!com.emtiaj.dndscheduler.engine.Travel.zoneMismatch(cfg, ZoneId.of("Asia/Dhaka"), now))
        assertTrue(!com.emtiaj.dndscheduler.engine.Travel.zoneMismatch(cfg.copy(enabled = false), ZoneId.of("Asia/Riyadh"), now))
        val world = com.emtiaj.dndscheduler.engine.WorldCities.all(ctx)
        val pick = com.emtiaj.dndscheduler.engine.Travel.pick(ZoneId.of("Asia/Riyadh"), null, com.emtiaj.dndscheduler.engine.Cities.all, world)!!
        assertEquals("Asia/Riyadh", pick.zone)
        val near = com.emtiaj.dndscheduler.engine.WorldCities.nearest(ctx, 21.42, 39.83)!!
        assertEquals(near, com.emtiaj.dndscheduler.engine.Travel.pick(ZoneId.of("Asia/Riyadh"), near, com.emtiaj.dndscheduler.engine.Cities.all, world))
    }

    // ---- Poster ----

    @Test fun posterIsAnA4Image() {
        val bmp = com.emtiaj.dndscheduler.ui.salah.MosquePoster.render(ctx, PrayerConfig(enabled = true))
        assertEquals(1240, bmp.width); assertEquals(1754, bmp.height)
    }
}
