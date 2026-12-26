package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.AppSettings
import com.emtiaj.dndscheduler.data.Backup
import com.emtiaj.dndscheduler.data.ChargingSleep
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.data.WindDown
import com.emtiaj.dndscheduler.engine.AsrMethod
import com.emtiaj.dndscheduler.engine.CalcMethod
import com.emtiaj.dndscheduler.engine.ChargingSource
import com.emtiaj.dndscheduler.engine.Cities
import com.emtiaj.dndscheduler.engine.City
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusTimer
import com.emtiaj.dndscheduler.engine.Hijri
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.PrayerTimes
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.engine.RamadanMode
import com.emtiaj.dndscheduler.engine.Reminder
import com.emtiaj.dndscheduler.engine.Reminders
import com.emtiaj.dndscheduler.engine.WorldCities
import com.emtiaj.dndscheduler.engine.withoutVacation
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class V3FeaturesTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val nm: NotificationManager get() = ctx.getSystemService(NotificationManager::class.java)
    private val prefs get() = Prefs.get(ctx)
    private val dhaka = ZoneId.of("Asia/Dhaka")

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun reset() {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        DndDatabase.resetForTests()
        Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun near(expected: String, actual: LocalTime, tol: Long = 2) {
        val e = LocalTime.parse(expected)
        val diff = abs(Duration.between(e, actual).toMinutes())
        assertTrue("expected about $e, got $actual", diff <= tol)
    }

    // ---------- Prayer times ----------

    @Test fun ifb_matches_the_islamic_foundation_timetable_for_dhaka() {
        val d = Cities.byId("dhaka")
        // Islamic Foundation timetable for Dhaka as published in the daily papers.
        // 11 Dec 2026: 5:13 / 11:55 / 3:37 / 5:15 / 6:34
        val t = PrayerTimes.calculate(LocalDate.of(2026, 12, 11), d.lat, d.lng, dhaka, CalcMethod.IFB, AsrMethod.HANAFI).times
        near("05:13", t.getValue(Prayer.FAJR))
        near("11:55", t.getValue(Prayer.DHUHR))
        near("15:37", t.getValue(Prayer.ASR))
        near("17:15", t.getValue(Prayer.MAGHRIB))
        near("18:34", t.getValue(Prayer.ISHA))
        // 6 Aug 2026: 4:10 / 12:08 / 4:41 / 6:42 / 8:01
        val a = PrayerTimes.calculate(LocalDate.of(2026, 8, 6), d.lat, d.lng, dhaka, CalcMethod.IFB, AsrMethod.HANAFI).times
        near("04:10", a.getValue(Prayer.FAJR))
        near("12:08", a.getValue(Prayer.DHUHR))
        near("16:41", a.getValue(Prayer.ASR))
        near("18:42", a.getValue(Prayer.MAGHRIB))
        near("20:01", a.getValue(Prayer.ISHA))
    }

    @Test fun ifb_adds_three_minutes_to_fajr_dhuhr_and_maghrib_only() {
        val d = Cities.byId("dhaka")
        val date = LocalDate.of(2026, 6, 1)
        val k = PrayerTimes.calculate(date, d.lat, d.lng, dhaka, CalcMethod.KARACHI, AsrMethod.HANAFI).times
        val i = PrayerTimes.calculate(date, d.lat, d.lng, dhaka, CalcMethod.IFB, AsrMethod.HANAFI).times
        assertEquals(3, Duration.between(k.getValue(Prayer.FAJR), i.getValue(Prayer.FAJR)).toMinutes())
        assertEquals(3, Duration.between(k.getValue(Prayer.DHUHR), i.getValue(Prayer.DHUHR)).toMinutes())
        assertEquals(3, Duration.between(k.getValue(Prayer.MAGHRIB), i.getValue(Prayer.MAGHRIB)).toMinutes())
        assertEquals(0, Duration.between(k.getValue(Prayer.ASR), i.getValue(Prayer.ASR)).toMinutes())
        assertEquals(0, Duration.between(k.getValue(Prayer.ISHA), i.getValue(Prayer.ISHA)).toMinutes())
    }

    @Test fun method_and_asr_follow_the_country() {
        assertEquals(CalcMethod.IFB, CalcMethod.forCountry("BD"))
        assertEquals(CalcMethod.MAKKAH, CalcMethod.forCountry("SA"))
        assertEquals(CalcMethod.TURKEY, CalcMethod.forCountry("tr"))
        assertEquals(CalcMethod.ISNA, CalcMethod.forCountry("US"))
        assertEquals(CalcMethod.MALAYSIA, CalcMethod.forCountry("MY"))
        assertEquals(CalcMethod.MWL, CalcMethod.forCountry("GB"))
        assertEquals(CalcMethod.MWL, CalcMethod.forCountry(null))
        assertEquals(AsrMethod.HANAFI, AsrMethod.forCountry("BD"))
        assertEquals(AsrMethod.STANDARD, AsrMethod.forCountry("SA"))
        val london = City("custom:london", "London", "", "GB", 51.5072, -0.1276, "Europe/London")
        val cfg = PrayerConfig(cityId = london.id, customPlace = london)
        assertEquals(CalcMethod.MWL, cfg.effectiveMethod)
        assertEquals(AsrMethod.STANDARD, cfg.effectiveAsr)
        assertEquals(CalcMethod.EGYPT, cfg.copy(methodAuto = false, method = CalcMethod.EGYPT).effectiveMethod)
    }

    @Test fun makkah_isha_is_90_minutes_after_maghrib_and_120_in_ramadan() {
        val date = LocalDate.of(2026, 6, 1)
        val z = ZoneId.of("Asia/Riyadh")
        val n = PrayerTimes.calculate(date, 21.4225, 39.8262, z, CalcMethod.MAKKAH, AsrMethod.STANDARD)
        val r = PrayerTimes.calculate(date, 21.4225, 39.8262, z, CalcMethod.MAKKAH, AsrMethod.STANDARD, ramadan = true)
        assertEquals(90, Duration.between(n.sunset, n.times.getValue(Prayer.ISHA)).toMinutes())
        assertEquals(120, Duration.between(r.sunset, r.times.getValue(Prayer.ISHA)).toMinutes())
    }

    @Test fun sehri_ends_before_fajr_and_iftar_is_maghrib() {
        val d = Cities.byId("dhaka")
        val t = PrayerTimes.calculate(LocalDate.of(2026, 3, 1), d.lat, d.lng, dhaka, CalcMethod.IFB, AsrMethod.HANAFI)
        // IFB Fajr = true dawn + 3, Sehri = true dawn - 3
        assertEquals(6, Duration.between(t.sehriEnd, t.times.getValue(Prayer.FAJR)).toMinutes())
        assertEquals(t.times.getValue(Prayer.MAGHRIB), t.iftar)
    }

    @Test fun times_work_far_north_without_crashing() {
        val z = ZoneId.of("Europe/Oslo")
        for (m in 1..12) {
            val t = PrayerTimes.calculate(LocalDate.of(2026, m, 21), 59.91, 10.75, z, CalcMethod.MWL, AsrMethod.STANDARD).times
            // In June Isha can fall after midnight up here, so check the daytime ones are in order.
            val day = listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB).map { t.getValue(it) }
            assertEquals("month $m in order", day.sorted(), day)
        }
    }

    // ---------- Quiet windows ----------

    @Test fun default_is_quiet_from_adhan_for_30_minutes() {
        val cfg = PrayerConfig(enabled = true, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.ADHAN)
        assertEquals(0, cfg.delayMinutes)
        assertEquals(30, cfg.durationMinutes)
        val date = LocalDate.of(2026, 12, 15) // a Tuesday
        val from = date.atStartOfDay(dhaka).toInstant()
        val w = PrayerSilence.windows(cfg, from, from.plusSeconds(86_400)) { p, _ -> p.name }
            .first { it.label == "ASR" }
        val asr = PrayerSilence.times(cfg, date).times.getValue(Prayer.ASR)
        assertEquals(ZonedDateTime.of(date, asr, dhaka).toInstant(), w.start)
        assertEquals(30, Duration.between(w.start, w.end).toMinutes())
    }

    @Test fun taraweeh_extends_isha_only_in_ramadan() {
        val cfg = PrayerConfig(enabled = true, ramadan = RamadanMode.ON, taraweehMinutes = 60, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.ADHAN)
        val date = LocalDate.of(2026, 12, 15)
        val from = date.atStartOfDay(dhaka).toInstant()
        val ws = PrayerSilence.windows(cfg, from, from.plusSeconds(86_400)) { p, _ -> p.name }
        assertEquals(90, Duration.between(ws.first { it.label == "ISHA" }.start, ws.first { it.label == "ISHA" }.end).toMinutes())
        assertEquals(30, Duration.between(ws.first { it.label == "FAJR" }.start, ws.first { it.label == "FAJR" }.end).toMinutes())
        val off = cfg.copy(ramadan = RamadanMode.OFF)
        val w2 = PrayerSilence.windows(off, from, from.plusSeconds(86_400)) { p, _ -> p.name }.first { it.label == "ISHA" }
        assertEquals(30, Duration.between(w2.start, w2.end).toMinutes())
    }

    // ---------- Jamaat (mosque) timing ----------

    private fun hm(z: ZonedDateTime) = z.toLocalTime().withSecond(0).withNano(0).toString()

    @Test fun jamaat_windows_are_15_before_and_after() {
        val cfg = PrayerConfig(enabled = true, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT)
        val wed = LocalDate.of(2026, 12, 16)
        val (ds, de) = PrayerSilence.window(cfg, wed, Prayer.DHUHR)
        assertEquals("13:15", hm(ds)); assertEquals("13:45", hm(de))
        val (fs, fe) = PrayerSilence.window(cfg, wed, Prayer.FAJR)
        assertEquals("05:45", hm(fs)); assertEquals("06:15", hm(fe))
        val (is_, ie) = PrayerSilence.window(cfg, wed, Prayer.ISHA)
        assertEquals("18:45", hm(is_)); assertEquals("19:15", hm(ie))
        // Maghrib follows the adhan (+5) because it moves with sunset.
        val adhan = PrayerSilence.times(cfg, wed).times.getValue(Prayer.MAGHRIB)
        val (ms, _) = PrayerSilence.window(cfg, wed, Prayer.MAGHRIB)
        assertEquals(adhan.plusMinutes(5 - 15).withSecond(0).withNano(0).toString(), hm(ms))
    }

    @Test fun jumuah_starts_earlier_for_the_khutbah() {
        val cfg = PrayerConfig(enabled = true, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT)
        val fri = LocalDate.of(2026, 12, 18)
        val (s, e) = PrayerSilence.window(cfg, fri, Prayer.DHUHR)
        assertEquals("13:00", hm(s)); assertEquals("13:45", hm(e))
    }

    @Test fun fixed_winter_times_stay_inside_the_prayer_in_summer() {
        val cfg = PrayerConfig(enabled = true, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT)
        val june = LocalDate.of(2026, 6, 15)
        val day = PrayerSilence.times(cfg, june)
        val fajr = PrayerSilence.jamaatTime(cfg, june, Prayer.FAJR, day)
        assertTrue("6:00 is after sunrise in June, so it moves", fajr.adjusted)
        assertEquals(day.sunrise.minusMinutes(10).withSecond(0).withNano(0).toString(), hm(fajr.at))
        val isha = PrayerSilence.jamaatTime(cfg, june, Prayer.ISHA, day)
        assertTrue("7:00 PM is before the June Isha adhan", isha.adjusted)
        assertEquals(day.times.getValue(Prayer.ISHA).withSecond(0).withNano(0).toString(), hm(isha.at))
        val dhuhr = PrayerSilence.jamaatTime(cfg, june, Prayer.DHUHR, day)
        assertFalse(dhuhr.adjusted)
    }

    @Test fun jamaat_rules_save_and_come_back() {
        val custom = mapOf(Prayer.ASR to com.emtiaj.dndscheduler.engine.JamaatRule(true, 16 * 60 + 15), Prayer.MAGHRIB to com.emtiaj.dndscheduler.engine.JamaatRule(false, 10))
        prefs.setPrayer(PrayerConfig(enabled = true, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT, jamaat = custom, jumuahTime = 13 * 60, beforeMinutes = 10, afterMinutes = 20))
        Prefs.resetForTests()
        val p = prefs.current.prayer
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT, p.timing)
        assertEquals(custom, p.jamaat)
        assertEquals(13 * 60, p.jumuahTime); assertEquals(10, p.beforeMinutes); assertEquals(20, p.afterMinutes)
        assertEquals(com.emtiaj.dndscheduler.engine.JamaatRule(true, 6 * 60), p.rule(Prayer.FAJR)) // default fills the rest
    }

    @Test fun bangladesh_defaults_to_jamaat_and_elsewhere_to_adhan() {
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT, prefs.current.prayer.timing)
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().putString("v2_prayer_city", "london").commit()
        Prefs.resetForTests()
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTiming.ADHAN, prefs.current.prayer.timing)
    }

    // ---------- Hijri ----------

    @Test fun hijri_dates_line_up_with_known_days() {
        assertEquals(Triple(1448, 5, 8), Hijri.of(LocalDate.of(2026, 10, 20)).let { Triple(it.year, it.month, it.day) })
        assertTrue(Hijri.of(LocalDate.of(2026, 3, 1)).isRamadan)
        assertFalse(Hijri.of(LocalDate.of(2026, 12, 16)).isRamadan)
        assertEquals(Hijri.of(LocalDate.of(2026, 12, 15)), Hijri.of(LocalDate.of(2026, 12, 16), offsetDays = -1))
        // Every day moves forward by exactly one Hijri day (or rolls over the month).
        var prev = Hijri.of(LocalDate.of(2025, 1, 1))
        var d = LocalDate.of(2025, 1, 2)
        while (d.isBefore(LocalDate.of(2028, 1, 1))) {
            val h = Hijri.of(d)
            assertTrue("$d $h after $prev", (h.day == prev.day + 1 && h.month == prev.month) || (h.day == 1 && prev.day >= 29))
            prev = h; d = d.plusDays(1)
        }
    }

    // ---------- Focus timer ----------

    @Test fun focus_timer_blocks_and_phases() {
        val t0 = Instant.parse("2026-12-16T10:00:00Z")
        val t = FocusTimer(t0, 25, 5, 4)
        val blocks = t.workBlocks("Focus")
        assertEquals(4, blocks.size)
        assertEquals(t0.plusSeconds(30 * 60), blocks[1].start)
        assertEquals(t0.plusSeconds((30 * 3 + 25) * 60L), t.endsAt)
        val p1 = t.phaseAt(t0.plusSeconds(10 * 60))!!
        assertTrue(p1.working); assertEquals(1, p1.round)
        val b1 = t.phaseAt(t0.plusSeconds(27 * 60))!!
        assertFalse(b1.working); assertEquals(1, b1.round); assertEquals(t0.plusSeconds(30 * 60), b1.endsAt)
        assertNull(t.phaseAt(t.endsAt))
    }

    @Test fun focus_timer_turns_dnd_on_and_stop_turns_it_off() = runBlocking {
        assertTrue(FocusActions.startTimer(ctx))
        assertTrue(nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
        assertEquals(QuietSource.TIMER, com.emtiaj.dndscheduler.engine.FocusStatus.load(ctx).state!!.primary.source)
        FocusActions.stopTimer(ctx)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
        assertNull(prefs.current.timer)
    }

    @Test fun end_now_also_ends_the_timer() = runBlocking {
        FocusActions.startTimer(ctx)
        FocusActions.endNow(ctx)
        assertNull(prefs.current.timer)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
    }

    // ---------- Vacation ----------

    @Test fun vacation_filter_keeps_quick_timer_and_optionally_prayer() {
        val now = Instant.parse("2026-12-16T10:00:00Z")
        fun w(src: QuietSource, h: Long) = QuietWindow(now.plusSeconds(h * 3600), now.plusSeconds(h * 3600 + 1800), FocusMode.PRIORITY, src, src.name)
        val all = listOf(w(QuietSource.SCHEDULE, 1), w(QuietSource.PRAYER, 2), w(QuietSource.QUICK, 0), w(QuietSource.TIMER, 0), w(QuietSource.SCHEDULE, 100))
        val until = now.plusSeconds(48 * 3600).toEpochMilli()
        val kept = all.withoutVacation(until, keepPrayer = true).map { it.source to it.start }
        assertTrue(QuietSource.PRAYER to all[1].start in kept)
        assertFalse(QuietSource.SCHEDULE to all[0].start in kept)
        assertTrue(QuietSource.SCHEDULE to all[4].start in kept)   // after the vacation
        assertTrue(QuietSource.QUICK to all[2].start in kept)
        assertFalse(all.withoutVacation(until, keepPrayer = false).any { it.source == QuietSource.PRAYER && it.start == all[1].start })
    }

    @Test fun vacation_turns_a_running_schedule_off_and_resume_brings_it_back() = runBlocking {
        val h = LocalTime.now().hour
        DndDatabase.get(ctx).dndDao().insert(DndSchedule(name = "Work", startHour = (h + 23) % 24, startMinute = 0, endHour = (h + 2) % 24, endMinute = 0))
        FocusEngine.reconcile(ctx, "test")
        assertTrue(nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
        FocusActions.setVacation(ctx, System.currentTimeMillis() + 86_400_000, keepPrayer = true)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
        FocusActions.setVacation(ctx, 0, keepPrayer = true)
        assertTrue(nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    // ---------- Charging sleep ----------

    @Test fun charging_window_crosses_midnight() {
        val cfg = ChargingSleep(enabled = true, startMinute = 22 * 60, endMinute = 7 * 60)
        fun at(h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, 16, h, m, 0, 0, dhaka)
        assertTrue(ChargingSource.inWindow(cfg, at(23)))
        assertTrue(ChargingSource.inWindow(cfg, at(2)))
        assertFalse(ChargingSource.inWindow(cfg, at(7)))
        assertFalse(ChargingSource.inWindow(cfg, at(15)))
        assertEquals(at(7).plusDays(1), ChargingSource.endAfter(cfg, at(23)))
        assertEquals(at(7), ChargingSource.endAfter(cfg, at(2)))
        assertEquals(at(22), ChargingSource.startAfter(cfg, at(15)))
    }

    @Test fun charging_sleep_starts_once_and_ending_it_keeps_it_off_tonight() = runBlocking {
        // A window that covers "now", whatever time the test runs.
        val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
        prefs.setCharging(ChargingSleep(enabled = true, startMinute = (nowMin + 1440 - 60) % 1440, endMinute = (nowMin + 120) % 1440))
        assertTrue(FocusActions.startChargingSleep(ctx))
        assertTrue(nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
        assertEquals(QuietSource.CHARGING, com.emtiaj.dndscheduler.engine.FocusStatus.load(ctx).state!!.primary.source)
        assertFalse("does not start twice", FocusActions.startChargingSleep(ctx))
        FocusActions.endNow(ctx)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
        assertFalse("plugging in again tonight does nothing", FocusActions.startChargingSleep(ctx))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
    }

    // ---------- Reminders ----------

    @Test fun reminders_for_prayer_heads_up_and_wind_down() {
        val now = Instant.parse("2026-12-16T10:00:00Z")
        val prayer = QuietWindow(now.plusSeconds(3600), now.plusSeconds(5400), FocusMode.PRIORITY, QuietSource.PRAYER, "Asr")
        val sleep = QuietWindow(now.plusSeconds(10 * 3600), now.plusSeconds(18 * 3600), FocusMode.PRIORITY, QuietSource.SCHEDULE, "Sleep", scheduleId = 7)
        val other = QuietWindow(now.plusSeconds(5 * 3600), now.plusSeconds(6 * 3600), FocusMode.PRIORITY, QuietSource.SCHEDULE, "Work", scheduleId = 8)
        val s = AppSettings(prayer = PrayerConfig(enabled = true), windDown = WindDown(true, 7, 30))
        val r = Reminders.plan(s, listOf(prayer, sleep, other), now, bedtimeId = 7)
        assertEquals(2, r.size)
        assertEquals(Reminder.Kind.PRAYER_HEADS_UP, r[0].kind)
        assertEquals(prayer.start.minusSeconds(300), r[0].at)
        assertEquals(Reminder.Kind.WIND_DOWN, r[1].kind)
        assertEquals(sleep.start.minusSeconds(1800), r[1].at)
        assertNull(Reminders.due(r, now))
        assertEquals(r[0], Reminders.due(r, r[0].at.plusSeconds(30)))
        assertNull("too late", Reminders.due(r, r[0].at.plusSeconds(600)))
        assertTrue(Reminders.plan(s.copy(prayer = s.prayer.copy(headsUp = false)), listOf(prayer), now, null).isEmpty())
    }

    // ---------- Settings migration from v2 ----------

    @Test fun v2_users_on_old_defaults_get_adhan_plus_30_and_country_method() {
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit()
            .putInt("v2_prayer_delay", 10).putInt("v2_prayer_duration", 20).putInt("v2_prayer_method", 0).commit()
        Prefs.resetForTests()
        val p = prefs.current.prayer
        assertEquals(0, p.delayMinutes); assertEquals(30, p.durationMinutes)
        assertTrue(p.methodAuto)
        assertEquals(CalcMethod.IFB, p.effectiveMethod)
    }

    @Test fun v2_users_who_picked_their_own_timing_and_method_keep_it() {
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit()
            .putInt("v2_prayer_delay", 5).putInt("v2_prayer_duration", 25).putInt("v2_prayer_method", CalcMethod.MWL.ordinal).putString("v2_prayer_city", "karachi").commit()
        Prefs.resetForTests()
        val p = prefs.current.prayer
        assertEquals(5, p.delayMinutes); assertEquals(25, p.durationMinutes)
        assertFalse(p.methodAuto)
        assertEquals(CalcMethod.MWL, p.effectiveMethod)
    }

    // ---------- Places ----------

    @Test fun world_city_search_and_nearest() {
        val mecca = WorldCities.search(ctx, "mecca")
        assertTrue("mecca: " + mecca.take(5), mecca.any { it.country == "SA" })
        val london = WorldCities.search(ctx, "london")
        assertEquals("london: " + london.take(5), "GB", london.first().country)
        val hb = WorldCities.search(ctx, "habiganj")
        assertTrue("built-in Bangla names come first: " + hb.take(3), hb.first().nameBn.isNotBlank())
        assertTrue(WorldCities.search(ctx, "হবিগঞ্জ").isNotEmpty())
        val ist = WorldCities.search(ctx, "istanbul")
        assertTrue("istanbul: " + ist.take(3), ist.any { it.zone == "Europe/Istanbul" })
        val ids = WorldCities.all(ctx).map { it.id }
        assertEquals("ids are unique", ids.size, ids.toSet().size)
        val near = WorldCities.nearest(ctx, 24.37, 91.41)!!
        assertEquals("Habiganj", near.name)
    }

    @Test fun custom_place_survives_a_restart() {
        val oslo = City("custom:oslo-no", "Oslo", "", "NO", 59.91, 10.75, "Europe/Oslo")
        prefs.setPrayer(PrayerConfig(enabled = true, cityId = oslo.id, customPlace = oslo))
        Prefs.resetForTests()
        val p = prefs.current.prayer
        assertEquals("Oslo", p.place.name)
        assertEquals("Europe/Oslo", p.zone.id)
        assertEquals(CalcMethod.MWL, p.effectiveMethod)
    }

    // ---------- Backup ----------

    @Test fun backup_round_trip() = runBlocking {
        val dao = DndDatabase.get(ctx).dndDao()
        dao.insert(DndSchedule(name = "Sleep", startHour = 23, startMinute = 0, endHour = 7, endMinute = 0, icon = "moon"))
        dao.insert(DndSchedule(name = "Class", startHour = 9, startMinute = 30, endHour = 12, endMinute = 0, days = "1,3,5"))
        prefs.setPrayer(PrayerConfig(enabled = true, durationMinutes = 45))
        prefs.setTimerDefaults(com.emtiaj.dndscheduler.data.TimerDefaults(50, 10, 2))
        val json = Backup.export(ctx)

        dao.getAll().forEach { dao.delete(it) }
        prefs.setPrayer(PrayerConfig())
        prefs.setTimerDefaults(com.emtiaj.dndscheduler.data.TimerDefaults())

        assertEquals(2, Backup.import(ctx, json))
        assertEquals(setOf("Sleep", "Class"), dao.getAll().map { it.name }.toSet())
        assertEquals("1,3,5", dao.getAll().first { it.name == "Class" }.days)
        assertTrue(prefs.current.prayer.enabled)
        assertEquals(45, prefs.current.prayer.durationMinutes)
        assertEquals(50, prefs.current.timerDefaults.workMinutes)
        assertEquals(-1, Backup.import(ctx, "{\"hello\":1}"))
        assertEquals(-1, Backup.import(ctx, "not json"))
    }

    @Test fun time_ranges_say_am_pm_once_and_never_use_a_dash() {
        val f = com.emtiaj.dndscheduler.ui.util.TimeFormat
        assertEquals("5:16 - 5:46 AM", f.range(ctx, LocalTime.of(5, 16), LocalTime.of(5, 46)).replace('\u00A0', ' '))
        assertEquals("11:57 AM - 12:27 PM", f.range(ctx, LocalTime.of(11, 57), LocalTime.of(12, 27)).replace('\u00A0', ' '))
        assertFalse(f.range(ctx, LocalTime.of(23, 0), LocalTime.of(6, 30)).contains("–"))
    }

    @Test @Config(qualifiers = "bn") fun bangla_ranges_say_the_part_of_day_once() {
        val f = com.emtiaj.dndscheduler.ui.util.TimeFormat
        assertEquals("ভোর ৫:১৬ - ৫:৪৬", f.range(ctx, LocalTime.of(5, 16), LocalTime.of(5, 46)).replace('\u00A0', ' '))
        assertEquals("সকাল ১১:৫৭ - দুপুর ১২:২৭", f.range(ctx, LocalTime.of(11, 57), LocalTime.of(12, 27)).replace('\u00A0', ' '))
    }

    @Test fun skip_upcoming_prayer_keeps_phone_ringing() = runBlocking {
        val end = System.currentTimeMillis() + 3_600_000
        FocusActions.skipUpcoming(ctx, end)
        assertEquals(end, prefs.overrideUntil)
    }

    @Test fun start_early_runs_until_the_schedule_ends() = runBlocking {
        val end = System.currentTimeMillis() + 3 * 3_600_000L
        FocusActions.startEarly(ctx, end)
        assertNotNull(prefs.current.quick)
        assertEquals(end, prefs.current.quick!!.until!!.toEpochMilli())
        assertTrue(nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    @Test fun jamaat_windows_carry_the_jamaat_moment() {
        val cfg = com.emtiaj.dndscheduler.engine.PrayerConfig(enabled = true, timing = com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT, cityId = "dhaka")
        val from = java.time.ZonedDateTime.of(2026, 12, 16, 0, 0, 0, 0, java.time.ZoneId.of("Asia/Dhaka")).toInstant()
        val ws = com.emtiaj.dndscheduler.engine.PrayerSilence.windows(cfg, from, from.plusSeconds(86_400)) { p, _ -> p.name }
        val dhuhr = ws.first { it.label == "DHUHR" && it.start.isAfter(from) }
        assertEquals(java.time.LocalTime.of(13, 30), dhuhr.marker!!.atZone(java.time.ZoneId.of("Asia/Dhaka")).toLocalTime())
        assertEquals(15L, java.time.Duration.between(dhuhr.start, dhuhr.marker).toMinutes())
        val adhan = com.emtiaj.dndscheduler.engine.PrayerSilence.windows(cfg.copy(timing = com.emtiaj.dndscheduler.engine.PrayerTiming.ADHAN), from, from.plusSeconds(86_400)) { p, _ -> p.name }
        assertTrue(adhan.all { it.marker == null })
    }

    @Test fun bangladesh_gets_islamic_foundation_and_hanafi_once() {
        val sp = ctx.getSharedPreferences(Prefs.FILE, android.content.Context.MODE_PRIVATE)
        sp.edit().clear().putBoolean("v3_migrated", true).putString("v2_prayer_city", "dhaka")
            .putBoolean("v3_prayer_method_auto", false).putInt("v2_prayer_method", 1)
            .putBoolean("v3_prayer_asr_auto", false).putInt("v2_prayer_asr", 0).commit()
        Prefs.resetForTests()
        val p = Prefs.get(ctx).current.prayer
        assertEquals(com.emtiaj.dndscheduler.engine.CalcMethod.IFB, p.effectiveMethod)
        assertEquals(com.emtiaj.dndscheduler.engine.AsrMethod.HANAFI, p.effectiveAsr)
        // A later choice is kept.
        Prefs.get(ctx).setPrayer(p.copy(asrAuto = false, asr = com.emtiaj.dndscheduler.engine.AsrMethod.STANDARD))
        Prefs.resetForTests()
        assertEquals(com.emtiaj.dndscheduler.engine.AsrMethod.STANDARD, Prefs.get(ctx).current.prayer.effectiveAsr)
    }
}
