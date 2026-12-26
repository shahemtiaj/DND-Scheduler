package com.emtiaj.dndscheduler.engine

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate

/**
 * 5.0 gentle milestones for the prayer tracker: a streak of whole days (3, 7, 21, 40, 100,
 * 365) and clearing all qaza. Each is celebrated once, with a card that can be shared.
 */
object Milestones {
    val STREAKS = listOf(3, 7, 21, 40, 100, 365)
    const val QAZA_CLEAR = -1

    private const val FILE = "v50_milestones"
    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Pure, unit tested: the milestone just reached, if any. */
    fun reached(streak: Int, owedBefore: Int, owedNow: Int, celebrated: Set<Int>): Int? {
        if (owedBefore > 0 && owedNow == 0 && QAZA_CLEAR !in celebrated) return QAZA_CLEAR
        return STREAKS.lastOrNull { streak >= it && it !in celebrated && streak - it < 3 }
    }

    fun celebrated(c: Context): Set<Int> = sp(c).getStringSet("done", emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()

    /** The milestone waiting to be shown in the app, if any. */
    fun pending(c: Context): Int? = sp(c).getInt("pending", 0).takeIf { it != 0 }
    fun clearPending(c: Context) = sp(c).edit { remove("pending") }

    /** Call after any tracker change. Posts a notification and leaves a card for the app. */
    fun check(c: Context, today: LocalDate = LocalDate.now()) {
        val s = PrayerTracker.stats(c, today)
        val owedBefore = sp(c).getInt("owed", s.owed)
        val m = reached(s.streak, owedBefore, s.owed, celebrated(c))
        sp(c).edit {
            putInt("owed", s.owed)
            if (m != null) { putStringSet("done", (celebrated(c) + m).map { it.toString() }.toSet()); putInt("pending", m) }
        }
        if (m != null) com.emtiaj.dndscheduler.notify.Notifier.milestone(c, m)
    }

    // ---- qaza planner ----

    fun goal(c: Context) = sp(c).getInt("goal", 0)
    fun setGoal(c: Context, g: Int) = sp(c).edit { putInt("goal", g.coerceIn(0, 10)) }
    fun madeUpOn(c: Context, d: LocalDate) = sp(c).getInt("qz${d.toEpochDay()}", 0)
    fun countMadeUp(c: Context, d: LocalDate) = sp(c).edit { putInt("qz${d.toEpochDay()}", madeUpOn(c, d) + 1) }

    /** Days left at the daily goal, rounded up. Pure. */
    fun daysToClear(owed: Int, goal: Int): Int? = if (goal <= 0 || owed <= 0) null else (owed + goal - 1) / goal
}
