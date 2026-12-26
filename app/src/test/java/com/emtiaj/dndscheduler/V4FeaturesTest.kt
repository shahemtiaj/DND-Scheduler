package com.emtiaj.dndscheduler

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.engine.Cities
import com.emtiaj.dndscheduler.engine.City
import com.emtiaj.dndscheduler.engine.HealthItem
import com.emtiaj.dndscheduler.engine.JamaatRule
import com.emtiaj.dndscheduler.engine.MosqueCode
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.PrayerTiming
import com.emtiaj.dndscheduler.engine.RamadanMode
import com.emtiaj.dndscheduler.engine.Season
import com.emtiaj.dndscheduler.engine.SeasonSet
import com.emtiaj.dndscheduler.engine.Seasons
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.notify.WeeklySummary
import com.emtiaj.dndscheduler.ui.Permissions
import com.emtiaj.dndscheduler.ui.today.Attention
import com.emtiaj.dndscheduler.ui.today.attentionFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class V4FeaturesTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private val winter = SeasonSet(
        mapOf(
            Prayer.FAJR to JamaatRule(true, 6 * 60), Prayer.DHUHR to JamaatRule(true, 13 * 60 + 30),
            Prayer.ASR to JamaatRule(true, 16 * 60), Prayer.MAGHRIB to JamaatRule(false, 5), Prayer.ISHA to JamaatRule(true, 19 * 60 + 15),
        ),
        13 * 60 + 15,
    )
    private val base = PrayerConfig(enabled = true, cityId = "dhaka", timing = PrayerTiming.JAMAAT, jamaat = winter.jamaat, jumuahTime = winter.jumuahTime, ramadan = RamadanMode.OFF)

    // ---- seasonal timetables ----

    @Test fun summerRangeAndWrapAround() {
        val s = Seasons(summer = SeasonSet.BANGLADESH_SUMMER, summerStart = 401, winterStart = 1001)
        assertFalse(s.isSummer(LocalDate.of(2027, 3, 31)))
        assertTrue(s.isSummer(LocalDate.of(2027, 4, 1)))
        assertTrue(s.isSummer(LocalDate.of(2027, 9, 30)))
        assertFalse(s.isSummer(LocalDate.of(2027, 10, 1)))
        // Southern hemisphere: summer from November to March.
        val south = Seasons(summer = SeasonSet.BANGLADESH_SUMMER, summerStart = 1101, winterStart = 301)
        assertTrue(south.isSummer(LocalDate.of(2027, 1, 15)))
        assertFalse(south.isSummer(LocalDate.of(2027, 6, 15)))
        assertFalse("no summer set, never summer", Seasons().isSummer(LocalDate.of(2027, 6, 1)))
    }

    @Test fun jamaatFollowsTheSeasonOfTheDay() {
        val cfg = base.copy(seasons = Seasons(summer = SeasonSet.BANGLADESH_SUMMER))
        val january = LocalDate.of(2027, 1, 12)
        val june = LocalDate.of(2027, 6, 15)
        assertEquals(Season.MAIN, cfg.season(january))
        assertEquals(Season.SUMMER, cfg.season(june))
        assertEquals(19 * 60 + 15, PrayerSilence.jamaatTime(cfg, january, Prayer.ISHA).at.toLocalTime().let { it.hour * 60 + it.minute })
        assertEquals(20 * 60 + 30, PrayerSilence.jamaatTime(cfg, june, Prayer.ISHA).at.toLocalTime().let { it.hour * 60 + it.minute })
    }

    @Test fun ramadanTimetableWinsDuringRamadan() {
        val ramadanSet = winter.copy(jamaat = winter.jamaat + (Prayer.ISHA to JamaatRule(true, 20 * 60)))
        val cfg = base.copy(ramadan = RamadanMode.ON, seasons = Seasons(summer = SeasonSet.BANGLADESH_SUMMER, ramadan = ramadanSet))
        val june = LocalDate.of(2027, 6, 15)
        assertEquals(Season.RAMADAN, cfg.season(june))
        assertEquals(JamaatRule(true, 20 * 60), cfg.rule(Prayer.ISHA, june))
    }

    @Test fun editingASeasonOnlyChangesThatSeason() {
        val cfg = base.copy(seasons = Seasons(summer = SeasonSet.BANGLADESH_SUMMER))
        val summer = cfg.set(Season.SUMMER)
        val edited = cfg.withSet(Season.SUMMER, summer.copy(jumuahTime = 14 * 60))
        assertEquals(14 * 60, edited.seasons.summer!!.jumuahTime)
        assertEquals("winter untouched", cfg.jumuahTime, edited.jumuahTime)
    }

    @Test fun seasonsSurviveSaving() {
        Prefs.resetForTests()
        ctx.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE).edit().clear().commit()
        val p = Prefs.get(ctx)
        val cfg = base.copy(seasons = Seasons(summer = SeasonSet.BANGLADESH_SUMMER, summerStart = 415, winterStart = 1015, ramadan = winter))
        p.setPrayer(cfg)
        val back = p.current.prayer.seasons
        assertEquals(SeasonSet.BANGLADESH_SUMMER, back.summer)
        assertEquals(415, back.summerStart)
        assertEquals(1015, back.winterStart)
        assertEquals(winter, back.ramadan)
        p.setPrayer(p.current.prayer.copy(seasons = Seasons()))
        assertNull(p.current.prayer.seasons.summer)
    }

    // ---- QR / message codes ----

    @Test fun codeRoundTripsAWholeTimetable() {
        val cfg = base.copy(seasons = Seasons(summer = SeasonSet.BANGLADESH_SUMMER, summerStart = 410, winterStart = 1005, ramadan = winter))
        val code = MosqueCode.encode(cfg)
        assertTrue(code.startsWith(MosqueCode.PREFIX))
        val shared = MosqueCode.decode(code)!!
        assertEquals("dhaka", shared.place!!.id)
        assertEquals(winter, shared.main)
        assertEquals(cfg.seasons, shared.seasons)
        val applied = MosqueCode.apply(PrayerConfig(cityId = "sylhet"), shared, usePlace = true)
        assertEquals("dhaka", applied.cityId)
        assertEquals(PrayerTiming.JAMAAT, applied.timing)
        assertEquals(winter.jamaat, applied.jamaat)
        assertEquals("place kept when asked", "sylhet", MosqueCode.apply(PrayerConfig(cityId = "sylhet"), shared, usePlace = false).cityId)
    }

    @Test fun codeIsFoundInsideAMessage() {
        val code = MosqueCode.encode(base)
        val message = "Jamaat times at Baitul Mukarram\nFajr 6:00 AM · Dhuhr 1:30 PM\n\nTo use these…\n$code"
        assertNotNull(MosqueCode.decode(message))
        assertNotNull("survives a trailing note", MosqueCode.decode("$code sent from my phone"))
    }

    @Test fun customPlaceTravelsWithTheCode() {
        val place = City(City.CUSTOM_PREFIX + "gps", "Habiganj Sadar", "", "BD", 24.3745, 91.4155, "Asia/Dhaka")
        val cfg = base.copy(cityId = place.id, customPlace = place)
        val shared = MosqueCode.decode(MosqueCode.encode(cfg))!!
        assertEquals("Habiganj Sadar", shared.place!!.name)
        assertEquals(24.3745, shared.place!!.lat, 0.001)
        assertEquals("Asia/Dhaka", shared.place!!.zone)
    }

    @Test fun badCodesAreRefused() {
        assertNull(MosqueCode.decode("hello"))
        assertNull(MosqueCode.decode("DNDS1;m=F360,F810"))
        assertNull(MosqueCode.decode("DNDS1;p=dhaka"))
        val noPlace = MosqueCode.decode("DNDS1;p=nowhere;m=" + MosqueCode.encodeSet(winter))!!
        assertNull("unknown city is ignored, times still come through", noPlace.place)
        val badSeason = MosqueCode.decode("DNDS1;m=" + MosqueCode.encodeSet(winter) + ";s=" + MosqueCode.encodeSet(winter) + ";ss=1399;ws=0230")!!
        assertEquals(401, badSeason.seasons.summerStart)
        assertTrue(MosqueCode.validMonthDay(229))
        assertFalse(MosqueCode.validMonthDay(1301))
        assertFalse(MosqueCode.validMonthDay(431))
    }

    @Test fun everyBuiltInCityCanBeShared() {
        Cities.all.forEach { c ->
            val shared = MosqueCode.decode(MosqueCode.encode(base.copy(cityId = c.id)))
            assertEquals(c.id, shared!!.place!!.id)
        }
    }

    // ---- home attention card ----

    @Test fun attentionShowsTheMostSeriousProblemOnly() {
        val ok = Permissions()
        fun h(vararg bad: String) = listOf(HealthItem.DND_ACCESS, HealthItem.EXACT_ALARMS, HealthItem.BACKGROUND, HealthItem.MODES)
            .map { HealthItem(it, it !in bad) }
        assertNull(attentionFor(ok, h(), 0))
        assertEquals(Attention.EXACT, attentionFor(ok, h(HealthItem.EXACT_ALARMS, HealthItem.MODES), 0))
        assertEquals(Attention.MODE_OFF, attentionFor(ok, h(HealthItem.MODES, HealthItem.BACKGROUND), 0))
        assertEquals(Attention.BACKGROUND, attentionFor(ok, h(HealthItem.BACKGROUND), 0))
        assertNull("no access: the status card handles it", attentionFor(ok.copy(dnd = false), h(HealthItem.EXACT_ALARMS), 0))
    }

    // ---- Friday summary ----

    @Test fun weeklyTextReadsNaturally() {
        val t = WeeklySummary.text(ctx, WeeklySummary.Week(prayers = 31, focusMinutes = 340, onTime = 62, planned = 62))
        assertTrue(t, t.startsWith("Silent for 31 prayers"))
        assertTrue(t, t.contains("every start and end on time"))
        val late = WeeklySummary.text(ctx, WeeklySummary.Week(prayers = 1, focusMinutes = 0, onTime = 9, planned = 10))
        assertEquals("Silent for 1 prayer · 1 change was late", late)
    }
}
