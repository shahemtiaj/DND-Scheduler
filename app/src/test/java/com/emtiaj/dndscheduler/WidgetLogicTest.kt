package com.emtiaj.dndscheduler

import com.emtiaj.dndscheduler.engine.Cities
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.widget.FocusStats
import com.emtiaj.dndscheduler.widget.NextPrayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WidgetLogicTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, zone).toInstant()

    @Test fun nextPrayerIsAlwaysInTheFuture() {
        val cfg = PrayerConfig(enabled = true, cityId = "habiganj")
        for (h in 0..23) {
            val now = at(16, h, 30)
            val n = NextPrayer.compute(cfg, now)
            assertTrue("at $h:30", n.at.isAfter(now))
            assertTrue("within a day", n.at.isBefore(now.plusSeconds(86_400)))
        }
    }

    @Test fun afterIshaComesTomorrowsFajr() {
        val n = NextPrayer.compute(PrayerConfig(enabled = true), at(16, 23, 30))
        assertEquals(Prayer.FAJR, n.prayer)
    }

    @Test fun fridayDhuhrIsJumuahAndQuietStartsAtAdhan() {
        // 2026-12-18 is a Friday
        val n = NextPrayer.compute(PrayerConfig(enabled = true, delayMinutes = 10), at(18, 11, 0))
        assertEquals(Prayer.DHUHR, n.prayer)
        assertTrue(n.isJumuah)
        assertEquals(n.at, n.quietFrom)
    }

    @Test fun disabledPrayerIsNotQuieted() {
        val cfg = PrayerConfig(enabled = true, enabledPrayers = setOf(Prayer.FAJR))
        val n = NextPrayer.compute(cfg, at(16, 12, 0))
        assertNull(n.quietFrom)
        val withDelay = NextPrayer.compute(PrayerConfig(enabled = true, delayMinutes = 10), at(16, 12, 0))
        assertNotNull(withDelay.quietFrom)
    }

    @Test fun everyDistrictIsListed() {
        assertEquals(64, Cities.all.count { it.country == "BD" })
        assertEquals(Cities.all.size, Cities.all.map { it.id }.toSet().size)
        assertEquals("Habiganj", Cities.byId("habiganj").name)
        Cities.all.filter { it.country == "BD" }.forEach {
            assertTrue(it.name, it.lat in 20.5..26.7 && it.lng in 88.0..92.7)
        }
    }

    @Test fun statsCountTodayWeekAndStreak() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val usage = (0..3).map { d ->
            val s = now - d * day - 3_600_000L
            DndUsage(startTimeMillis = s, endTimeMillis = s + 3_000_000L, durationMillis = 3_000_000L, label = "x", kind = DndUsage.KIND_QUICK)
        }
        val st = FocusStats.from(usage)
        assertTrue(st.todayMin >= 49)
        assertTrue(st.weekMin >= 4 * 49)
        assertTrue(st.streak >= 3)
    }
}
