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
}
