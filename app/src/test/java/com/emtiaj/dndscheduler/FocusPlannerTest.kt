package com.emtiaj.dndscheduler

import com.emtiaj.dndscheduler.engine.FocusPlanner
import com.emtiaj.dndscheduler.engine.QuickFocus
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class FocusPlannerTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0) = ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant()

    // 2026-11-30 is a Monday
    private val sleep = DndSchedule(id = 1, name = "Sleep", startHour = 23, startMinute = 0, endHour = 7, endMinute = 0)
    private val work = DndSchedule(id = 2, name = "Work", startHour = 9, startMinute = 0, endHour = 17, endMinute = 0, days = "1,2,3,4,5", mode = FocusMode.ALARMS.id)

    private fun windows(vararg s: DndSchedule, quick: QuickFocus? = null, now: java.time.Instant) =
        FocusPlanner.allWindows(s.toList(), emptyList(), quick, zone, now.minusSeconds(86400), now.plusSeconds(8 * 86400))

    @Test fun overnightIsActiveAfterMidnight() {
        val now = at(2026, 12, 1, 2)
        val st = FocusPlanner.stateAt(windows(sleep, now = now), now)
        assertNotNull(st)
        assertEquals(at(2026, 12, 1, 7), st!!.until)
    }

    @Test fun notActiveDuringDay() {
        val now = at(2026, 12, 1, 12)
        assertNull(FocusPlanner.stateAt(windows(sleep, now = now), now))
        assertEquals(at(2026, 12, 1, 23), FocusPlanner.nextTransition(windows(sleep, now = now), now))
    }

    @Test fun overnightBelongsToStartDay() {
        val fridayOnly = sleep.copy(days = "5") // Friday night → Saturday morning
        val satMorning = at(2026, 12, 5, 3)
        assertNotNull(FocusPlanner.stateAt(windows(fridayOnly, now = satMorning), satMorning))
        val sunMorning = at(2026, 12, 6, 3)
        assertNull(FocusPlanner.stateAt(windows(fridayOnly, now = sunMorning), sunMorning))
    }

    @Test fun weekdaysOnly() {
        val saturday = at(2026, 12, 5, 10)
        assertNull(FocusPlanner.stateAt(windows(work, now = saturday), saturday))
        val monday = at(2026, 11, 30, 10)
        assertEquals(FocusMode.ALARMS, FocusPlanner.stateAt(windows(work, now = monday), monday)!!.mode)
    }

    @Test fun strictestWinsAndChainExtends() {
        val evening = DndSchedule(id = 3, name = "Evening", startHour = 16, startMinute = 0, endHour = 23, endMinute = 30, mode = FocusMode.PRIORITY.id)
        val now = at(2026, 11, 30, 16, 30)
        val ws = windows(work, evening, sleep, now = now)
        val st = FocusPlanner.stateAt(ws, now)!!
        assertEquals(FocusMode.ALARMS, st.mode)
        // work 9–17 → evening 16–23:30 → sleep 23–07 : one continuous stretch
        assertEquals(at(2026, 12, 1, 7), st.until)
    }

    @Test fun quickFocusWins() {
        val now = at(2026, 11, 30, 12)
        val q = QuickFocus(now, now.plusSeconds(1800), FocusMode.SILENCE)
        val st = FocusPlanner.stateAt(windows(work, quick = q, now = now), now)!!
        assertEquals(FocusMode.SILENCE, st.mode)
        assertEquals(now.plusSeconds(1800), st.until)
    }

    @Test fun indefiniteQuickFocusHasNoEnd() {
        val now = at(2026, 11, 30, 12)
        val q = QuickFocus(now, null, FocusMode.PRIORITY)
        assertNull(FocusPlanner.stateAt(windows(quick = q, now = now), now)!!.until)
    }

    @Test fun skipNextOccurrence() {
        val now = at(2026, 11, 30, 22)
        val skipped = sleep.copy(skipUntil = at(2026, 12, 1, 7).toEpochMilli())
        val tonight = at(2026, 11, 30, 23, 30)
        assertNull(FocusPlanner.stateAt(windows(skipped, now = now), tonight))
        val tomorrow = at(2026, 12, 1, 23, 30)
        assertNotNull(FocusPlanner.stateAt(windows(skipped, now = now), tomorrow))
    }

    @Test fun fullDayWhenStartEqualsEnd() {
        val allDay = DndSchedule(id = 9, name = "Day off", startHour = 0, startMinute = 0, endHour = 0, endMinute = 0, days = "6")
        assertEquals(24 * 60, allDay.durationMinutes)
        val sat = at(2026, 12, 5, 13)
        assertNotNull(FocusPlanner.stateAt(windows(allDay, now = sat), sat))
    }

    @Test fun conflictDetection() {
        val lunch = DndSchedule(id = 4, name = "Lunch", startHour = 13, startMinute = 0, endHour = 14, endMinute = 0)
        val now = at(2026, 11, 30, 8)
        assertTrue(FocusPlanner.conflictsWith(lunch, listOf(work, sleep), zone, now).map { it.id } == listOf(2L))
    }

    @Test fun disabledIgnored() {
        val now = at(2026, 12, 1, 2)
        assertNull(FocusPlanner.stateAt(windows(sleep.copy(isEnabled = false), now = now), now))
    }
}
