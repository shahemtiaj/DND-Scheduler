package com.emtiaj.dndscheduler.engine

import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.floor

data class HijriDate(val year: Int, val month: Int, val day: Int) {
    val isRamadan: Boolean get() = month == 9
}

/**
 * Tabular (arithmetic) Islamic calendar. It runs offline and is within a day of
 * the moon-sighting calendar most of the time; [offsetDays] lets people line it
 * up with their local announcement (Bangladesh is often one day behind Makkah).
 */
object Hijri {

    private const val EPOCH = 1948439.5

    fun of(date: LocalDate, offsetDays: Int = 0): HijriDate {
        val jd = floor(julianDay(date.plusDays(offsetDays.toLong()))) + 0.5
        val year = floor((30 * (jd - EPOCH) + 10646) / 10631).toInt()
        val month = minOf(12, (ceil((jd - (29 + toJd(year, 1, 1))) / 29.5) + 1).toInt()).coerceAtLeast(1)
        val day = (jd - toJd(year, month, 1) + 1).toInt()
        return HijriDate(year, month, day)
    }

    private fun toJd(y: Int, m: Int, d: Int): Double =
        d + ceil(29.5 * (m - 1)) + (y - 1) * 354 + floor((3 + 11.0 * y) / 30) + EPOCH - 1

    private fun julianDay(d: LocalDate): Double {
        var y = d.year; var m = d.monthValue
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d.dayOfMonth + b - 1524.5
    }

    val monthsEn = listOf(
        "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Akhir", "Jumada al-Ula", "Jumada al-Akhirah",
        "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhul Qadah", "Dhul Hijjah",
    )
    val monthsBn = listOf(
        "মুহাররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি", "জমাদিউল আউয়াল", "জমাদিউস সানি",
        "রজব", "শাবান", "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ",
    )
}
