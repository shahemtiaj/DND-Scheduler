package com.emtiaj.dndscheduler.engine

import java.time.LocalDate
import java.util.Locale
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
    val monthsZh = listOf(
        "穆哈兰姆月", "萨法尔月", "赖比尔一月", "赖比尔二月", "主马达一月", "主马达二月",
        "赖哲卜月", "舍尔邦月", "莱麦丹月", "闪瓦鲁月", "都尔喀尔德月", "都尔黑哲月",
    )

    /** True only for Simplified Chinese locales (zh-CN / zh-Hans-* / zh-SG), not Traditional (zh-TW / zh-HK / zh-Hant). */
    fun isSimplifiedChinese(locale: Locale): Boolean {
        if (locale.language != "zh") return false
        if (locale.script.equals("Hans", ignoreCase = true)) return true
        if (locale.script.equals("Hant", ignoreCase = true)) return false
        return locale.country.uppercase(Locale.ROOT) !in setOf("TW", "HK", "MO")
    }

    fun months(locale: Locale): List<String> = when {
        locale.language == "bn" -> monthsBn
        isSimplifiedChinese(locale) -> monthsZh
        else -> monthsEn
    }

    fun months(lang: String): List<String> = months(Locale.forLanguageTag(lang))
}
