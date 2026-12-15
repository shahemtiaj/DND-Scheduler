package com.emtiaj.dndscheduler

import com.emtiaj.dndscheduler.engine.AsrMethod
import com.emtiaj.dndscheduler.engine.CalcMethod
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.PrayerTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

class PrayerTimesTest {
    private fun near(expected: String, actual: LocalTime, tolMin: Int = 3) {
        val e = LocalTime.parse(expected)
        val diff = abs(e.toSecondOfDay() - actual.toSecondOfDay()) / 60
        assertTrue("expected ~$expected got $actual", diff <= tolMin)
    }

    @Test fun dhakaLateNovember() {
        // Reference: published Dhaka times for late November (Karachi, Hanafi)
        val t = PrayerTimes.calculate(LocalDate.of(2026, 11, 28), 23.8103, 90.4125, ZoneId.of("Asia/Dhaka"), CalcMethod.KARACHI, AsrMethod.HANAFI)
        println(t)
        near("06:19", t.sunrise)
        near("11:45", t.times.getValue(Prayer.DHUHR))
        near("15:35", t.times.getValue(Prayer.ASR), 5)
        near("17:12", t.times.getValue(Prayer.MAGHRIB))
        near("04:59", t.times.getValue(Prayer.FAJR), 4)
        near("18:31", t.times.getValue(Prayer.ISHA), 5)
    }

    @Test fun ordering() {
        val t = PrayerTimes.calculate(LocalDate.of(2026, 6, 21), 51.5072, -0.1276, ZoneId.of("Europe/London"), CalcMethod.ISNA, AsrMethod.STANDARD)
        println(t)
        val v = t.times.values.toList()
        for (i in 1 until v.size) assertTrue("${v[i]} after ${v[i - 1]}", v[i] > v[i - 1])
    }

    @Test fun jumuahUsesLongerWindowFromDhuhr() {
        val cfg = PrayerConfig(enabled = true, enabledPrayers = setOf(Prayer.DHUHR), delayMinutes = 10, durationMinutes = 20, jumuahMinutes = 60)
        val zone = ZoneId.of("Asia/Dhaka")
        val from = ZonedDateTime.of(2026, 12, 4, 0, 0, 0, 0, zone).toInstant() // Friday
        val ws = PrayerSilence.windows(cfg, from, from.plusSeconds(86400)) { p, j -> if (j) "Jumuah" else p.name }
        val fri = ws.first { it.label == "Jumuah" }
        assertEquals(60L, java.time.Duration.between(fri.start, fri.end).toMinutes())
    }
}
