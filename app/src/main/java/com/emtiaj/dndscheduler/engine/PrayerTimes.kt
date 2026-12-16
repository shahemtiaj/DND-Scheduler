package com.emtiaj.dndscheduler.engine

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

enum class Prayer { FAJR, DHUHR, ASR, MAGHRIB, ISHA }

/**
 * Calculation conventions. The order of the first five matters: v2 stored the
 * ordinal in settings, so new methods are only ever added at the end.
 *
 * [adjust] holds fixed minute offsets (ihtiyat) that an authority adds to the
 * astronomical times: Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha.
 */
enum class CalcMethod(
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutes: Int?,
    val adjust: IntArray = IntArray(6),
    val maghribAngle: Double? = null,
    val ramadanIshaMinutes: Int? = null,
) {
    KARACHI(18.0, 18.0, null),                              // University of Islamic Sciences, Karachi
    MWL(18.0, 17.0, null),                                  // Muslim World League
    ISNA(15.0, 15.0, null),                                 // Islamic Society of North America
    EGYPT(19.5, 17.5, null),                                // Egyptian General Authority of Survey
    MAKKAH(18.5, null, 90, ramadanIshaMinutes = 120),       // Umm al-Qura, Makkah
    // Islamic Foundation Bangladesh: Karachi angles, plus 3 minutes of caution
    // added to Fajr, Dhuhr and Maghrib (as printed on the IFB timetable).
    IFB(18.0, 18.0, null, intArrayOf(3, 0, 3, 0, 3, 0)),
    DUBAI(18.2, 18.2, null, intArrayOf(0, -3, 3, 3, 3, 0)),
    KUWAIT(18.0, 17.5, null),
    QATAR(18.0, null, 90),
    GULF(19.5, null, 90),
    SINGAPORE(20.0, 18.0, null, intArrayOf(0, 0, 1, 0, 0, 0)),  // MUIS
    MALAYSIA(20.0, 18.0, null),                                 // JAKIM
    INDONESIA(20.0, 18.0, null, intArrayOf(2, 0, 2, 2, 2, 2)),  // Kemenag
    TURKEY(18.0, 17.0, null, intArrayOf(0, -7, 5, 4, 7, 0)),    // Diyanet
    TEHRAN(17.7, 14.0, null, maghribAngle = 4.5),
    FRANCE(12.0, 12.0, null),                                   // UOIF
    RUSSIA(16.0, 15.0, null),
    ;

    companion object {
        /** The convention most mosques use in a country (ISO 3166 alpha-2). */
        fun forCountry(iso2: String?): CalcMethod = when (iso2?.uppercase()) {
            "BD" -> IFB
            "PK", "IN", "AF", "NP", "LK" -> KARACHI
            "SA", "YE" -> MAKKAH
            "AE" -> DUBAI
            "KW" -> KUWAIT
            "QA" -> QATAR
            "BH", "OM" -> GULF
            "SG" -> SINGAPORE
            "MY", "BN" -> MALAYSIA
            "ID" -> INDONESIA
            "TR" -> TURKEY
            "IR" -> TEHRAN
            "EG", "SD", "LY", "SY", "LB", "IQ", "JO", "PS", "DZ", "MA", "TN", "SS" -> EGYPT
            "US", "CA" -> ISNA
            "FR" -> FRANCE
            "RU" -> RUSSIA
            else -> MWL
        }
    }
}

enum class AsrMethod(val factor: Double) {
    STANDARD(1.0), HANAFI(2.0);

    companion object {
        /** Countries where the Hanafi Asr time is the norm. */
        fun forCountry(iso2: String?): AsrMethod = when (iso2?.uppercase()) {
            "BD", "PK", "IN", "AF", "TR", "UZ", "TJ", "KZ", "KG", "TM", "AZ", "NP", "LK" -> HANAFI
            else -> STANDARD
        }
    }
}

data class DayPrayerTimes(
    val date: LocalDate,
    val sunrise: LocalTime,
    val times: Map<Prayer, LocalTime>,
    val sehriEnd: LocalTime = LocalTime.MIDNIGHT,
    val sunset: LocalTime = LocalTime.MIDNIGHT,
) {
    /** Iftar is at Maghrib. */
    val iftar: LocalTime get() = times.getValue(Prayer.MAGHRIB)
}

/**
 * Offline prayer time calculation using the standard astronomical method
 * (sun declination + equation of time). Accurate to about a minute for
 * latitudes below about 48°, with an angle-based rule further north.
 */
object PrayerTimes {

    fun calculate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zone: ZoneId,
        method: CalcMethod = CalcMethod.KARACHI,
        asr: AsrMethod = AsrMethod.HANAFI,
        ramadan: Boolean = false,
    ): DayPrayerTimes {
        val tz = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val jDate = julian(date.year, date.monthValue, date.dayOfMonth) - longitude / (15.0 * 24.0)

        fun sunPosition(jd: Double): Pair<Double, Double> { // declination, equation of time
            val d = jd - 2451545.0
            val g = fixAngle(357.529 + 0.98560028 * d)
            val q = fixAngle(280.459 + 0.98564736 * d)
            val l = fixAngle(q + 1.915 * dSin(g) + 0.020 * dSin(2 * g))
            val e = 23.439 - 0.00000036 * d
            val ra = dAtan2(dCos(e) * dSin(l), dCos(l)) / 15.0
            val eqt = q / 15.0 - fixHour(ra)
            val decl = dAsin(dSin(e) * dSin(l))
            return decl to eqt
        }

        fun midDay(time: Double): Double = fixHour(12 - sunPosition(jDate + time).second)

        fun sunAngleTime(angle: Double, time: Double, ccw: Boolean): Double {
            val decl = sunPosition(jDate + time).first
            val noon = midDay(time)
            val t = dAcos((-dSin(angle) - dSin(decl) * dSin(latitude)) / (dCos(decl) * dCos(latitude))) / 15.0
            return noon + if (ccw) -t else t
        }

        fun asrTime(factor: Double, time: Double): Double {
            val decl = sunPosition(jDate + time).first
            val angle = -dAcot(factor + dTan(abs(latitude - decl)))
            return sunAngleTime(angle, time, false)
        }

        // first guesses, as fractions of a day
        val fajr0 = 5.0 / 24; val rise0 = 6.0 / 24; val dhuhr0 = 12.0 / 24
        val asr0 = 13.0 / 24; val set0 = 18.0 / 24; val isha0 = 18.0 / 24

        var fajr = sunAngleTime(method.fajrAngle, fajr0, true)
        var sunrise = sunAngleTime(0.833, rise0, true)
        var dhuhr = midDay(dhuhr0)
        var asrT = asrTime(asr.factor, asr0)
        var sunset = sunAngleTime(0.833, set0, false)
        var isha = method.ishaAngle?.let { sunAngleTime(it, isha0, false) } ?: Double.NaN

        // second pass with refined guesses
        fajr = sunAngleTime(method.fajrAngle, (if (fajr.isNaN()) 5.0 else fajr) / 24, true)
        sunrise = sunAngleTime(0.833, sunrise / 24, true)
        dhuhr = midDay(dhuhr / 24)
        asrT = asrTime(asr.factor, asrT / 24)
        sunset = sunAngleTime(0.833, sunset / 24, false)
        if (method.ishaAngle != null) isha = sunAngleTime(method.ishaAngle, (if (isha.isNaN()) 18.0 else isha) / 24, false)

        val shift = tz - longitude / 15.0
        fajr += shift; sunrise += shift; dhuhr += shift; asrT += shift; sunset += shift
        var maghrib = if (method.maghribAngle != null) sunAngleTime(method.maghribAngle, sunset / 24, false) + shift else sunset
        if (maghrib.isNaN()) maghrib = sunset
        val ishaMin = (if (ramadan) method.ramadanIshaMinutes else null) ?: method.ishaMinutes
        isha = if (ishaMin != null) sunset + ishaMin / 60.0 else isha + shift

        // High-latitude rule ("angle based"): Fajr/Isha never further from sunrise/sunset
        // than angle/60 of the night. Only kicks in where the plain formula fails.
        val night = fixHour(sunrise - sunset)
        val fajrPortion = method.fajrAngle / 60.0 * night
        if (fajr.isNaN() || fixHour(sunrise - fajr) > fajrPortion) fajr = sunrise - fajrPortion
        if (method.ishaAngle != null) {
            val ishaPortion = method.ishaAngle / 60.0 * night
            if (isha.isNaN() || fixHour(isha - sunset) > ishaPortion) isha = sunset + ishaPortion
        }

        val a = method.adjust
        val trueDawn = fajr
        fajr += a[0] / 60.0; sunrise += a[1] / 60.0; dhuhr += a[2] / 60.0
        asrT += a[3] / 60.0; maghrib += a[4] / 60.0; isha += a[5] / 60.0

        return DayPrayerTimes(
            date = date,
            sunrise = toTime(sunrise),
            // Sehri ends 3 minutes before true dawn (the IFB and most timetables do this).
            sehriEnd = toTime(trueDawn - 3 / 60.0),
            sunset = toTime(sunset),
            times = linkedMapOf(
                Prayer.FAJR to toTime(fajr),
                Prayer.DHUHR to toTime(dhuhr),
                Prayer.ASR to toTime(asrT),
                Prayer.MAGHRIB to toTime(maghrib),
                Prayer.ISHA to toTime(isha),
            ),
        )
    }

    private fun toTime(hours: Double): LocalTime {
        if (hours.isNaN()) return LocalTime.MIDNIGHT
        val totalMin = floor(fixHour(hours + 0.5 / 60.0) * 60).toInt() % (24 * 60)
        return LocalTime.of(totalMin / 60, totalMin % 60)
    }

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year; var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun dSin(d: Double) = sin(Math.toRadians(d))
    private fun dCos(d: Double) = cos(Math.toRadians(d))
    private fun dTan(d: Double) = tan(Math.toRadians(d))
    private fun dAsin(x: Double) = Math.toDegrees(asin(x))
    // NaN when the sun never reaches the angle (high latitudes in summer); fixed in adjustHighLats.
    private fun dAcos(x: Double) = if (x < -1.0 || x > 1.0) Double.NaN else Math.toDegrees(acos(x))
    private fun dAtan2(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
    private fun dAcot(x: Double) = Math.toDegrees(atan(1 / x))
    private fun fixAngle(a: Double) = fix(a, 360.0)
    private fun fixHour(a: Double) = fix(a, 24.0)
    private fun fix(a: Double, b: Double): Double {
        val r = a - b * floor(a / b)
        return if (r < 0) r + b else r
    }
}
