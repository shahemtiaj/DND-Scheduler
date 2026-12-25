package com.emtiaj.dndscheduler.engine

import com.emtiaj.dndscheduler.model.FocusMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** A place prayer times are calculated for: a built-in city, a searched city or the phone's location. */
data class City(val id: String, val name: String, val nameBn: String, val country: String, val lat: Double, val lng: Double, val zone: String) {
    val isCustom: Boolean get() = id.startsWith(CUSTOM_PREFIX)

    companion object {
        const val CUSTOM_PREFIX = "custom:"
        const val GPS_ID = "custom:gps"
    }
}

object Cities {
    val all: List<City> = listOf(
        City("dhaka", "Dhaka", "ঢাকা", "BD", 23.8103, 90.4125, "Asia/Dhaka"),
        City("chattogram", "Chattogram", "চট্টগ্রাম", "BD", 22.3569, 91.7832, "Asia/Dhaka"),
        City("sylhet", "Sylhet", "সিলেট", "BD", 24.8949, 91.8687, "Asia/Dhaka"),
        City("rajshahi", "Rajshahi", "রাজশাহী", "BD", 24.3745, 88.6042, "Asia/Dhaka"),
        City("khulna", "Khulna", "খুলনা", "BD", 22.8456, 89.5403, "Asia/Dhaka"),
        City("barishal", "Barishal", "বরিশাল", "BD", 22.7010, 90.3535, "Asia/Dhaka"),
        City("rangpur", "Rangpur", "রংপুর", "BD", 25.7439, 89.2752, "Asia/Dhaka"),
        City("mymensingh", "Mymensingh", "ময়মনসিংহ", "BD", 24.7471, 90.4203, "Asia/Dhaka"),
        City("cumilla", "Cumilla", "কুমিল্লা", "BD", 23.4607, 91.1809, "Asia/Dhaka"),
        City("gazipur", "Gazipur", "গাজীপুর", "BD", 23.9999, 90.4203, "Asia/Dhaka"),
        City("narayanganj", "Narayanganj", "নারায়ণগঞ্জ", "BD", 23.6238, 90.5000, "Asia/Dhaka"),
        City("coxsbazar", "Cox's Bazar", "কক্সবাজার", "BD", 21.4272, 92.0058, "Asia/Dhaka"),
        City("bogura", "Bogura", "বগুড়া", "BD", 24.8465, 89.3773, "Asia/Dhaka"),
        City("jashore", "Jashore", "যশোর", "BD", 23.1664, 89.2081, "Asia/Dhaka"),
        City("dinajpur", "Dinajpur", "দিনাজপুর", "BD", 25.6217, 88.6355, "Asia/Dhaka"),
        City("noakhali", "Noakhali", "নোয়াখালী", "BD", 22.8696, 91.0995, "Asia/Dhaka"),
        City("feni", "Feni", "ফেনী", "BD", 23.0159, 91.3976, "Asia/Dhaka"),
        City("tangail", "Tangail", "টাঙ্গাইল", "BD", 24.2513, 89.9167, "Asia/Dhaka"),
        City("faridpur", "Faridpur", "ফরিদপুর", "BD", 23.6070, 89.8429, "Asia/Dhaka"),
        City("pabna", "Pabna", "পাবনা", "BD", 24.0064, 89.2372, "Asia/Dhaka"),
        City("kushtia", "Kushtia", "কুষ্টিয়া", "BD", 23.9013, 89.1205, "Asia/Dhaka"),
        City("brahmanbaria", "Brahmanbaria", "ব্রাহ্মণবাড়িয়া", "BD", 23.9571, 91.1119, "Asia/Dhaka"),
        City("bagerhat", "Bagerhat", "বাগেরহাট", "BD", 22.6516, 89.7859, "Asia/Dhaka"),
        City("bandarban", "Bandarban", "বান্দরবান", "BD", 22.1953, 92.2184, "Asia/Dhaka"),
        City("barguna", "Barguna", "বরগুনা", "BD", 22.1591, 90.1119, "Asia/Dhaka"),
        City("bhola", "Bhola", "ভোলা", "BD", 22.6859, 90.6482, "Asia/Dhaka"),
        City("chandpur", "Chandpur", "চাঁদপুর", "BD", 23.2333, 90.6713, "Asia/Dhaka"),
        City("chapainawabganj", "Chapai Nawabganj", "চাঁপাইনবাবগঞ্জ", "BD", 24.5965, 88.2776, "Asia/Dhaka"),
        City("chuadanga", "Chuadanga", "চুয়াডাঙ্গা", "BD", 23.6402, 88.8418, "Asia/Dhaka"),
        City("gaibandha", "Gaibandha", "গাইবান্ধা", "BD", 25.3288, 89.5280, "Asia/Dhaka"),
        City("gopalganj", "Gopalganj", "গোপালগঞ্জ", "BD", 23.0050, 89.8266, "Asia/Dhaka"),
        City("habiganj", "Habiganj", "হবিগঞ্জ", "BD", 24.3745, 91.4155, "Asia/Dhaka"),
        City("jamalpur", "Jamalpur", "জামালপুর", "BD", 24.9375, 89.9378, "Asia/Dhaka"),
        City("jhalokathi", "Jhalokathi", "ঝালকাঠি", "BD", 22.6406, 90.1987, "Asia/Dhaka"),
        City("jhenaidah", "Jhenaidah", "ঝিনাইদহ", "BD", 23.5450, 89.1726, "Asia/Dhaka"),
        City("joypurhat", "Joypurhat", "জয়পুরহাট", "BD", 25.0968, 89.0227, "Asia/Dhaka"),
        City("khagrachhari", "Khagrachhari", "খাগড়াছড়ি", "BD", 23.1193, 91.9847, "Asia/Dhaka"),
        City("kishoreganj", "Kishoreganj", "কিশোরগঞ্জ", "BD", 24.4449, 90.7766, "Asia/Dhaka"),
        City("kurigram", "Kurigram", "কুড়িগ্রাম", "BD", 25.8072, 89.6295, "Asia/Dhaka"),
        City("lakshmipur", "Lakshmipur", "লক্ষ্মীপুর", "BD", 22.9447, 90.8282, "Asia/Dhaka"),
        City("lalmonirhat", "Lalmonirhat", "লালমনিরহাট", "BD", 25.9923, 89.2847, "Asia/Dhaka"),
        City("madaripur", "Madaripur", "মাদারীপুর", "BD", 23.1641, 90.1896, "Asia/Dhaka"),
        City("magura", "Magura", "মাগুরা", "BD", 23.4873, 89.4199, "Asia/Dhaka"),
        City("manikganj", "Manikganj", "মানিকগঞ্জ", "BD", 23.8644, 90.0047, "Asia/Dhaka"),
        City("meherpur", "Meherpur", "মেহেরপুর", "BD", 23.7622, 88.6318, "Asia/Dhaka"),
        City("moulvibazar", "Moulvibazar", "মৌলভীবাজার", "BD", 24.4829, 91.7774, "Asia/Dhaka"),
        City("munshiganj", "Munshiganj", "মুন্সিগঞ্জ", "BD", 23.5422, 90.5305, "Asia/Dhaka"),
        City("naogaon", "Naogaon", "নওগাঁ", "BD", 24.7936, 88.9318, "Asia/Dhaka"),
        City("narail", "Narail", "নড়াইল", "BD", 23.1725, 89.5126, "Asia/Dhaka"),
        City("narsingdi", "Narsingdi", "নরসিংদী", "BD", 23.9230, 90.7177, "Asia/Dhaka"),
        City("natore", "Natore", "নাটোর", "BD", 24.4206, 89.0003, "Asia/Dhaka"),
        City("netrokona", "Netrokona", "নেত্রকোনা", "BD", 24.8709, 90.7279, "Asia/Dhaka"),
        City("nilphamari", "Nilphamari", "নীলফামারী", "BD", 25.9310, 88.8560, "Asia/Dhaka"),
        City("panchagarh", "Panchagarh", "পঞ্চগড়", "BD", 26.3411, 88.5542, "Asia/Dhaka"),
        City("patuakhali", "Patuakhali", "পটুয়াখালী", "BD", 22.3596, 90.3299, "Asia/Dhaka"),
        City("pirojpur", "Pirojpur", "পিরোজপুর", "BD", 22.5841, 89.9720, "Asia/Dhaka"),
        City("rajbari", "Rajbari", "রাজবাড়ী", "BD", 23.7574, 89.6444, "Asia/Dhaka"),
        City("rangamati", "Rangamati", "রাঙ্গামাটি", "BD", 22.6574, 92.1732, "Asia/Dhaka"),
        City("satkhira", "Satkhira", "সাতক্ষীরা", "BD", 22.7185, 89.0705, "Asia/Dhaka"),
        City("shariatpur", "Shariatpur", "শরীয়তপুর", "BD", 23.2423, 90.4348, "Asia/Dhaka"),
        City("sherpur", "Sherpur", "শেরপুর", "BD", 25.0205, 90.0153, "Asia/Dhaka"),
        City("sirajganj", "Sirajganj", "সিরাজগঞ্জ", "BD", 24.4534, 89.7007, "Asia/Dhaka"),
        City("sunamganj", "Sunamganj", "সুনামগঞ্জ", "BD", 25.0658, 91.3950, "Asia/Dhaka"),
        City("thakurgaon", "Thakurgaon", "ঠাকুরগাঁও", "BD", 26.0337, 88.4617, "Asia/Dhaka"),
        City("kolkata", "Kolkata", "কলকাতা", "IN", 22.5726, 88.3639, "Asia/Kolkata"),
        City("delhi", "New Delhi", "নয়াদিল্লি", "IN", 28.6139, 77.2090, "Asia/Kolkata"),
        City("karachi", "Karachi", "করাচি", "PK", 24.8607, 67.0011, "Asia/Karachi"),
        City("lahore", "Lahore", "লাহোর", "PK", 31.5204, 74.3587, "Asia/Karachi"),
        City("makkah", "Makkah", "মক্কা", "SA", 21.3891, 39.8579, "Asia/Riyadh"),
        City("madinah", "Madinah", "মদিনা", "SA", 24.5247, 39.5692, "Asia/Riyadh"),
        City("riyadh", "Riyadh", "রিয়াদ", "SA", 24.7136, 46.6753, "Asia/Riyadh"),
        City("dubai", "Dubai", "দুবাই", "AE", 25.2048, 55.2708, "Asia/Dubai"),
        City("doha", "Doha", "দোহা", "QA", 25.2854, 51.5310, "Asia/Qatar"),
        City("kuwait", "Kuwait City", "কুয়েত সিটি", "KW", 29.3759, 47.9774, "Asia/Kuwait"),
        City("muscat", "Muscat", "মাস্কাট", "OM", 23.5880, 58.3829, "Asia/Muscat"),
        City("kualalumpur", "Kuala Lumpur", "কুয়ালালামপুর", "MY", 3.1390, 101.6869, "Asia/Kuala_Lumpur"),
        City("singapore", "Singapore", "সিঙ্গাপুর", "SG", 1.3521, 103.8198, "Asia/Singapore"),
        City("london", "London", "লন্ডন", "GB", 51.5072, -0.1276, "Europe/London"),
        City("newyork", "New York", "নিউইয়র্ক", "US", 40.7128, -74.0060, "America/New_York"),
        City("toronto", "Toronto", "টরন্টো", "CA", 43.6532, -79.3832, "America/Toronto"),
    )

    fun byId(id: String?): City = all.firstOrNull { it.id == id } ?: all.first()

    /** Built-in city with this id, else null. */
    fun find(id: String?): City? = all.firstOrNull { it.id == id }
}

enum class RamadanMode { AUTO, ON, OFF }

/** Whether silence follows the adhan, or the time the mosque actually prays (jamaat / iqamah). */
enum class PrayerTiming { ADHAN, JAMAAT }

/**
 * When the jamaat is. Either a fixed clock time ([fixed] = true, [minutes] = minute of day,
 * good for Dhuhr that stays at 1:30 all year) or a number of minutes after adhan
 * ([fixed] = false, good for Maghrib that moves with sunset every day).
 */
data class JamaatRule(val fixed: Boolean, val minutes: Int) {
    fun encode() = (if (fixed) "F" else "A") + minutes

    companion object {
        fun decode(s: String?): JamaatRule? = s?.takeIf { it.length > 1 }?.let {
            val n = it.drop(1).toIntOrNull() ?: return null
            when (it[0]) { 'F' -> JamaatRule(true, n.coerceIn(0, 1439)); 'A' -> JamaatRule(false, n.coerceIn(0, 120)); else -> null }
        }

        /** Typical Bangladesh mosque times in winter (Dhuhr stays at 1:30 all year). */
        val BANGLADESH: Map<Prayer, JamaatRule> = mapOf(
            Prayer.FAJR to JamaatRule(true, 6 * 60),
            Prayer.DHUHR to JamaatRule(true, 13 * 60 + 30),
            Prayer.ASR to JamaatRule(true, 16 * 60),
            Prayer.MAGHRIB to JamaatRule(false, 5),
            Prayer.ISHA to JamaatRule(true, 19 * 60),
        )

        /** Elsewhere: a little after each adhan, which follows the seasons on its own. */
        val GENERIC: Map<Prayer, JamaatRule> = mapOf(
            Prayer.FAJR to JamaatRule(false, 20),
            Prayer.DHUHR to JamaatRule(false, 15),
            Prayer.ASR to JamaatRule(false, 15),
            Prayer.MAGHRIB to JamaatRule(false, 5),
            Prayer.ISHA to JamaatRule(false, 15),
        )

        fun defaultsFor(country: String?): Map<Prayer, JamaatRule> = if (country.equals("BD", true)) BANGLADESH else GENERIC
    }
}

/** Which mosque timetable is in use on a day. */
enum class Season { MAIN, SUMMER, RAMADAN }

/** One mosque timetable: a jamaat rule per prayer and the Jumu'ah time. */
data class SeasonSet(val jamaat: Map<Prayer, JamaatRule>, val jumuahTime: Int) {
    companion object {
        /** Typical Bangladesh mosque times in summer (Fajr earlier, Asr and Isha later). */
        val BANGLADESH_SUMMER = SeasonSet(
            mapOf(
                Prayer.FAJR to JamaatRule(true, 4 * 60 + 30),
                Prayer.DHUHR to JamaatRule(true, 13 * 60 + 30),
                Prayer.ASR to JamaatRule(true, 17 * 60),
                Prayer.MAGHRIB to JamaatRule(false, 5),
                Prayer.ISHA to JamaatRule(true, 20 * 60 + 30),
            ),
            13 * 60 + 30,
        )
    }
}

/**
 * Seasonal timetables. The main timetable is used all year unless [summer] is on, then the
 * summer one runs from [summerStart] until [winterStart] (both month * 100 + day). A
 * [ramadan] timetable, when set, is used for the whole month.
 */
data class Seasons(
    val summer: SeasonSet? = null,
    val summerStart: Int = 401,
    val winterStart: Int = 1001,
    val ramadan: SeasonSet? = null,
) {
    fun isSummer(date: LocalDate): Boolean {
        if (summer == null) return false
        val md = date.monthValue * 100 + date.dayOfMonth
        return if (summerStart <= winterStart) md in summerStart until winterStart
        else md >= summerStart || md < winterStart
    }
}

data class PrayerConfig(
    val enabled: Boolean = false,
    val cityId: String = "dhaka",
    /** Set when [cityId] is a searched city or the phone's location. */
    val customPlace: City? = null,
    val methodAuto: Boolean = true,
    val method: CalcMethod = CalcMethod.IFB,
    val asrAuto: Boolean = true,
    val asr: AsrMethod = AsrMethod.HANAFI,
    /** Minutes after adhan before silence starts. 0 = right at adhan. */
    val delayMinutes: Int = 0,
    val durationMinutes: Int = 30,
    val jumuahMinutes: Int = 60,
    val enabledPrayers: Set<Prayer> = Prayer.entries.toSet(),
    val mode: FocusMode = FocusMode.PRIORITY,
    val hijriOffset: Int = 0,
    val ramadan: RamadanMode = RamadanMode.AUTO,
    val taraweehMinutes: Int = 60,
    /** A notification a few minutes before each prayer silence. */
    val headsUp: Boolean = true,
    val timing: PrayerTiming = PrayerTiming.ADHAN,
    /** Per-prayer jamaat rule; missing entries use the country's defaults. */
    val jamaat: Map<Prayer, JamaatRule> = emptyMap(),
    /** Jumu'ah jamaat, minute of day. */
    val jumuahTime: Int = 13 * 60 + 30,
    /** In jamaat timing: quiet this long before and after the jamaat. */
    val beforeMinutes: Int = 15,
    val afterMinutes: Int = 15,
    /** Jumu'ah starts earlier for the khutbah. */
    val jumuahBeforeMinutes: Int = 30,
    /** Summer and Ramadan timetables (4.0). */
    val seasons: Seasons = Seasons(),
    /** 4.2: quiet for Tahajjud, ending [tahajjudBeforeFajr] minutes before Fajr's adhan. */
    val tahajjud: Boolean = false,
    val tahajjudMinutes: Int = 30,
    val tahajjudBeforeFajr: Int = 30,
    /** 4.2: quiet for the Eid prayer on 1 Shawwal and 10 Dhul Hijjah (Hijri, with the offset). */
    val eid: Boolean = true,
    /** Eid jamaat, minute of day. Bangladesh mosques mostly pray between 7 and 9 in the morning. */
    val eidTime: Int = 8 * 60,
    val eidMinutes: Int = 60,
) {
    /** Eid al-Fitr or Eid al-Adha falls on [date]. */
    fun eidOn(date: LocalDate): EidKind? = hijri(date).let { h ->
        when {
            h.month == 10 && h.day == 1 -> EidKind.FITR
            h.month == 12 && h.day == 10 -> EidKind.ADHA
            else -> null
        }
    }

    /** The main (or winter) timetable's rule. */
    fun rule(p: Prayer): JamaatRule = jamaat[p] ?: JamaatRule.defaultsFor(place.country).getValue(p)

    /** Which timetable runs on [date]. */
    fun season(date: LocalDate): Season = when {
        seasons.ramadan != null && isRamadan(date) -> Season.RAMADAN
        seasons.isSummer(date) -> Season.SUMMER
        else -> Season.MAIN
    }

    fun set(season: Season): SeasonSet = when (season) {
        Season.MAIN -> SeasonSet(Prayer.entries.associateWith { rule(it) }, jumuahTime)
        Season.SUMMER -> seasons.summer ?: set(Season.MAIN)
        Season.RAMADAN -> seasons.ramadan ?: set(Season.MAIN)
    }

    /** The rule in force on [date], following the seasonal timetables. */
    fun rule(p: Prayer, date: LocalDate): JamaatRule = when (season(date)) {
        Season.MAIN -> rule(p)
        else -> set(season(date)).jamaat[p] ?: rule(p)
    }

    fun jumuahTime(date: LocalDate): Int = set(season(date)).jumuahTime

    /** A copy with [s] changed to [set]. */
    fun withSet(s: Season, set: SeasonSet): PrayerConfig = when (s) {
        Season.MAIN -> copy(jamaat = set.jamaat, jumuahTime = set.jumuahTime)
        Season.SUMMER -> copy(seasons = seasons.copy(summer = set))
        Season.RAMADAN -> copy(seasons = seasons.copy(ramadan = set))
    }

    val place: City get() = if (customPlace != null && cityId == customPlace.id) customPlace else Cities.byId(cityId)
    val effectiveMethod: CalcMethod get() = if (methodAuto) CalcMethod.forCountry(place.country) else method
    val effectiveAsr: AsrMethod get() = if (asrAuto) AsrMethod.forCountry(place.country) else asr
    val zone: ZoneId get() = runCatching { ZoneId.of(place.zone) }.getOrDefault(ZoneId.systemDefault())

    fun hijri(date: LocalDate): HijriDate = Hijri.of(date, hijriOffset)

    fun isRamadan(date: LocalDate): Boolean = when (ramadan) {
        RamadanMode.ON -> true
        RamadanMode.OFF -> false
        RamadanMode.AUTO -> hijri(date).isRamadan
    }

    companion object {
        const val HEADS_UP_MINUTES = 5L
    }
}

enum class EidKind { FITR, ADHA }

/** Labels for the extra prayers, given by the caller (they need resources). */
data class ExtraLabels(val tahajjud: String = "Tahajjud", val eidFitr: String = "Eid al-Fitr", val eidAdha: String = "Eid al-Adha")

object PrayerSilence {

    fun times(cfg: PrayerConfig, date: LocalDate): DayPrayerTimes {
        val c = cfg.place
        return PrayerTimes.calculate(date, c.lat, c.lng, cfg.zone, cfg.effectiveMethod, cfg.effectiveAsr, cfg.isRamadan(date))
    }

    /**
     * The jamaat time for one prayer on one day. A fixed time is kept inside the prayer's
     * own period (after its adhan, and at least 10 minutes before the period ends), so a
     * winter time like "Fajr 6:00" can't land after sunrise in summer.
     */
    fun jamaatTime(cfg: PrayerConfig, date: LocalDate, prayer: Prayer, day: DayPrayerTimes = times(cfg, date)): Jamaat {
        val zone = cfg.zone
        val adhan = ZonedDateTime.of(date, day.times.getValue(prayer), zone)
        val friday = prayer == Prayer.DHUHR && date.dayOfWeek == DayOfWeek.FRIDAY
        val rule = if (friday) JamaatRule(true, cfg.jumuahTime(date)) else cfg.rule(prayer, date)
        val wanted = if (rule.fixed) ZonedDateTime.of(date, java.time.LocalTime.of(rule.minutes / 60, rule.minutes % 60), zone)
        else adhan.plusMinutes(rule.minutes.toLong())
        val periodEnd = when (prayer) {
            Prayer.FAJR -> ZonedDateTime.of(date, day.sunrise, zone)
            Prayer.DHUHR -> ZonedDateTime.of(date, day.times.getValue(Prayer.ASR), zone)
            Prayer.ASR -> ZonedDateTime.of(date, day.times.getValue(Prayer.MAGHRIB), zone)
            Prayer.MAGHRIB -> ZonedDateTime.of(date, day.times.getValue(Prayer.ISHA), zone)
            Prayer.ISHA -> ZonedDateTime.of(date.plusDays(1), java.time.LocalTime.of(0, 0), zone).plusHours(2)
        }
        val latest = periodEnd.minusMinutes(10).let { if (it.isBefore(adhan)) adhan else it }
        val at = when {
            wanted.isBefore(adhan) -> adhan
            wanted.isAfter(latest) -> latest
            else -> wanted
        }
        return Jamaat(at, adjusted = at != wanted, friday = friday)
    }

    data class Jamaat(val at: ZonedDateTime, val adjusted: Boolean, val friday: Boolean)

    /** The quiet window for one prayer on one day, whichever timing is in use. */
    fun window(cfg: PrayerConfig, date: LocalDate, prayer: Prayer, day: DayPrayerTimes = times(cfg, date)): Pair<ZonedDateTime, ZonedDateTime> {
        val zone = cfg.zone
        val friday = prayer == Prayer.DHUHR && date.dayOfWeek == DayOfWeek.FRIDAY
        val ramadanTaraweeh = if (prayer == Prayer.ISHA && cfg.isRamadan(date)) cfg.taraweehMinutes.toLong() else 0L
        return if (cfg.timing == PrayerTiming.JAMAAT) {
            val j = jamaatTime(cfg, date, prayer, day).at
            val start = j.minusMinutes((if (friday) cfg.jumuahBeforeMinutes else cfg.beforeMinutes).toLong())
            start to j.plusMinutes(cfg.afterMinutes.toLong() + ramadanTaraweeh)
        } else {
            val adhan = ZonedDateTime.of(date, day.times.getValue(prayer), zone)
            val start = adhan.plusMinutes(if (friday) 0L else cfg.delayMinutes.toLong())
            val len = (if (friday) cfg.jumuahMinutes else cfg.durationMinutes).toLong() + ramadanTaraweeh
            start to start.plusMinutes(len)
        }
    }

    /** Tahajjud's window on the night that ends with Fajr on [date], or null when it is off. */
    fun tahajjudWindow(cfg: PrayerConfig, date: LocalDate, day: DayPrayerTimes = times(cfg, date)): Pair<ZonedDateTime, ZonedDateTime>? {
        if (!cfg.tahajjud || cfg.tahajjudMinutes <= 0) return null
        val fajr = ZonedDateTime.of(date, day.times.getValue(Prayer.FAJR), cfg.zone)
        val end = fajr.minusMinutes(cfg.tahajjudBeforeFajr.toLong().coerceAtLeast(0))
        return end.minusMinutes(cfg.tahajjudMinutes.toLong()) to end
    }

    /** The Eid prayer's window on [date], or null on any other day or when it is off. */
    fun eidWindow(cfg: PrayerConfig, date: LocalDate): Pair<ZonedDateTime, ZonedDateTime>? {
        if (!cfg.eid || cfg.eidMinutes <= 0 || cfg.eidOn(date) == null) return null
        val start = ZonedDateTime.of(date, java.time.LocalTime.of(cfg.eidTime / 60 % 24, cfg.eidTime % 60), cfg.zone)
        return start to start.plusMinutes(cfg.eidMinutes.toLong())
    }

    /** Quiet windows for every enabled prayer overlapping [from, to). */
    fun windows(cfg: PrayerConfig, from: Instant, to: Instant, extra: ExtraLabels = ExtraLabels(), labels: (Prayer, Boolean) -> String): List<QuietWindow> {
        if (!cfg.enabled || cfg.enabledPrayers.isEmpty()) return emptyList()
        val zone = cfg.zone
        val out = ArrayList<QuietWindow>()
        var date = from.atZone(zone).toLocalDate().minusDays(1)
        val last = to.atZone(zone).toLocalDate()
        while (!date.isAfter(last)) {
            val day = times(cfg, date)
            for (prayer in day.times.keys) {
                if (prayer !in cfg.enabledPrayers) continue
                val isJumuah = prayer == Prayer.DHUHR && date.dayOfWeek == DayOfWeek.FRIDAY
                val (start, end) = window(cfg, date, prayer, day)
                if (end.toInstant().isAfter(from) && start.toInstant().isBefore(to)) {
                    val marker = if (cfg.timing == PrayerTiming.JAMAAT) jamaatTime(cfg, date, prayer, day).at.toInstant() else null
                    out += QuietWindow(start.toInstant(), end.toInstant(), cfg.mode, QuietSource.PRAYER, labels(prayer, isJumuah), icon = "mosque", color = 5, marker = marker, prayer = prayer)
                }
            }
            // 4.2: Tahajjud before Fajr, and the Eid prayer on its two mornings.
            tahajjudWindow(cfg, date, day)?.let { (a, b) ->
                if (b.toInstant().isAfter(from) && a.toInstant().isBefore(to))
                    out += QuietWindow(a.toInstant(), b.toInstant(), cfg.mode, QuietSource.PRAYER, extra.tahajjud, icon = "mosque", color = 5)
            }
            eidWindow(cfg, date)?.let { (a, b) ->
                if (b.toInstant().isAfter(from) && a.toInstant().isBefore(to)) {
                    val name = if (cfg.eidOn(date) == EidKind.FITR) extra.eidFitr else extra.eidAdha
                    out += QuietWindow(a.toInstant(), b.toInstant(), cfg.mode, QuietSource.PRAYER, name, icon = "mosque", color = 5, marker = a.toInstant())
                }
            }
            date = date.plusDays(1)
        }
        return out
    }
}
