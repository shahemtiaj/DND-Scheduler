package com.emtiaj.dndscheduler.engine

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.time.LocalDate

/**
 * 4.2 prayer tracker: one mark per prayer per day, kept on the phone only.
 * A day is stored as five letters, Fajr to Isha: '.' not marked, 'P' prayed,
 * 'M' missed (owed as qaza), 'Q' missed and made up since.
 */
object PrayerTracker {
    enum class Mark(val c: Char) { NONE('.'), PRAYED('P'), MISSED('M'), MADE_UP('Q');
        val done get() = this == PRAYED || this == MADE_UP
        companion object { fun of(c: Char) = entries.firstOrNull { it.c == c } ?: NONE }
    }

    private const val FILE = "v42_tracker"
    private const val K_ASK = "ask_after"
    private const val K_BEST = "best"

    private fun sp(c: Context): SharedPreferences = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun key(d: LocalDate) = "d" + d.toEpochDay()

    fun day(c: Context, d: LocalDate): List<Mark> = decode(sp(c).getString(key(d), null))

    fun set(c: Context, d: LocalDate, p: Prayer, m: Mark) {
        val cur = day(c, d).toMutableList()
        cur[p.ordinal] = m
        sp(c).edit { if (cur.all { it == Mark.NONE }) remove(key(d)) else putString(key(d), encode(cur)) }
        val s = stats(c, LocalDate.now())
        if (s.streak > sp(c).getInt(K_BEST, 0)) sp(c).edit { putInt(K_BEST, s.streak) }
    }

    /** Tap on today's circle: not marked → prayed → missed → not marked. Made-up qaza goes back to missed. */
    fun cycle(c: Context, d: LocalDate, p: Prayer): Mark {
        val next = when (day(c, d)[p.ordinal]) {
            Mark.NONE -> Mark.PRAYED
            Mark.PRAYED -> Mark.MISSED
            Mark.MISSED -> Mark.NONE
            Mark.MADE_UP -> Mark.MISSED
        }
        set(c, d, p, next); return next
    }

    /** Mark the oldest missed prayer as made up. Returns false when nothing is owed. */
    fun makeUpOne(c: Context): Boolean {
        val all = history(c).toSortedMap()
        for ((d, marks) in all) {
            val i = marks.indexOf(Mark.MISSED)
            if (i >= 0) {
                set(c, d, Prayer.entries[i], Mark.MADE_UP)
                Milestones.countMadeUp(c, LocalDate.now())
                return true
            }
        }
        return false
    }

    fun askAfter(c: Context) = sp(c).getBoolean(K_ASK, true)
    fun setAskAfter(c: Context, v: Boolean) = sp(c).edit { putBoolean(K_ASK, v) }

    fun history(c: Context): Map<LocalDate, List<Mark>> = sp(c).all.mapNotNull { (k, v) ->
        if (!k.startsWith("d") || v !is String) null else k.drop(1).toLongOrNull()?.let { LocalDate.ofEpochDay(it) to decode(v) }
    }.toMap()

    data class Stats(val streak: Int, val best: Int, val todayDone: Int, val owed: Int, val last30Pct: Int)

    fun stats(c: Context, today: LocalDate): Stats {
        val h = history(c)
        val s = compute(h, today)
        return s.copy(best = maxOf(s.streak, sp(c).getInt(K_BEST, 0)))
    }

    /** Pure, unit tested. A streak counts whole days with all five prayed (or made up). */
    fun compute(h: Map<LocalDate, List<Mark>>, today: LocalDate): Stats {
        fun complete(d: LocalDate) = h[d]?.all { it.done } == true
        var streak = 0
        var d = today.minusDays(1)
        while (complete(d)) { streak++; d = d.minusDays(1) }
        if (complete(today)) streak++
        val todayDone = h[today]?.count { it.done } ?: 0
        val owed = h.values.sumOf { m -> m.count { it == Mark.MISSED } }
        var marked = 0; var done = 0
        for (i in 0 until 30) h[today.minusDays(i.toLong())]?.forEach { if (it != Mark.NONE) { marked++; if (it.done) done++ } }
        return Stats(streak, streak, todayDone, owed, if (marked == 0) 0 else done * 100 / marked)
    }

    fun decode(s: String?): List<Mark> = List(5) { i -> Mark.of(s?.getOrNull(i) ?: '.') }
    fun encode(m: List<Mark>): String = m.joinToString("") { it.c.toString() }
}
