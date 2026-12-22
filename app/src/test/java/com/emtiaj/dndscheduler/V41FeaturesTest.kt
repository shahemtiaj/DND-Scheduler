package com.emtiaj.dndscheduler

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emtiaj.dndscheduler.engine.ReliabilityLog
import com.emtiaj.dndscheduler.model.ReliabilityEvent
import com.emtiaj.dndscheduler.ui.reliability.DayState
import com.emtiaj.dndscheduler.ui.reliability.dayStates
import com.emtiaj.dndscheduler.ui.today.lateCount
import com.emtiaj.dndscheduler.ui.update.ReviewPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class V41FeaturesTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Asia/Dhaka")
    private val day = 86_400_000L

    private fun ev(at: Long, type: Int = ReliabilityEvent.STARTED, lateSec: Long = 0) =
        ReliabilityEvent(plannedAt = at - lateSec * 1000, ranAt = at, type = type, label = "Asr", trigger = "alarm")

    @Test fun late_card_needs_two_late_changes_in_a_week() {
        val now = 100 * day
        assertEquals(1, lateCount(listOf(ev(now - day, lateSec = 300), ev(now - 2 * day)), 0, now))
        assertEquals(2, lateCount(listOf(ev(now - day, lateSec = 300), ev(now - 2 * day, lateSec = 90)), 0, now))
        // Older than a week, or before the card was put away, doesn't count.
        assertEquals(0, lateCount(listOf(ev(now - 8 * day, lateSec = 300)), 0, now))
        assertEquals(1, lateCount(listOf(ev(now - day, lateSec = 300), ev(now - 3 * day, lateSec = 300)), now - 2 * day, now))
    }

    @Test fun day_strip_marks_each_day() {
        val today = LocalDate.of(2026, 12, 22)
        fun at(d: LocalDate) = ZonedDateTime.of(d.atTime(13, 0), zone).toInstant().toEpochMilli()
        val log = listOf(
            ev(at(today)),
            ev(at(today.minusDays(1)), lateSec = 600),
            ev(at(today.minusDays(2)), type = ReliabilityEvent.FAILED),
        )
        val days = dayStates(log, zone, today)
        assertEquals(14, days.size)
        assertEquals(DayState.ON_TIME, days[13])
        assertEquals(DayState.LATE, days[12])
        assertEquals(DayState.FAILED, days[11])
        assertEquals(DayState.EMPTY, days[0])
    }

    @Test fun review_card_only_after_two_good_weeks() {
        val now = 100 * day
        val good = (1..25).map { ev(now - it * 3_600_000L) }
        assertTrue(ReviewPrompt.eligible(now - 15 * day, good, false, now))
        assertFalse("too soon after install", ReviewPrompt.eligible(now - 3 * day, good, false, now))
        assertFalse("asked before", ReviewPrompt.eligible(now - 15 * day, good, true, now))
        assertFalse("a problem this week", ReviewPrompt.eligible(now - 15 * day, good + ev(now - day, lateSec = 400), false, now))
        assertFalse("not enough on-time changes", ReviewPrompt.eligible(now - 15 * day, good.take(5), false, now))
    }

    @Test fun log_shows_prayer_names_in_todays_language() {
        val isha = ctx.getString(R.string.prayer_isha)
        assertEquals(isha, ReliabilityLog.displayLabel(ctx, "Isha"))
        assertEquals(isha, ReliabilityLog.displayLabel(ctx, "এশা"))
        assertEquals(ctx.getString(R.string.prayer_dhuhr), ReliabilityLog.displayLabel(ctx, "যোহর"))
        assertEquals("Office", ReliabilityLog.displayLabel(ctx, "Office"))
    }

    @Test @Config(qualifiers = "bn")
    fun bangla_uses_islamic_foundation_spellings() {
        assertEquals("জোহর", ctx.getString(R.string.prayer_dhuhr))
        assertEquals("ইশা", ctx.getString(R.string.prayer_isha))
        assertEquals("ইশা", ReliabilityLog.displayLabel(ctx, "Isha"))
    }
}
