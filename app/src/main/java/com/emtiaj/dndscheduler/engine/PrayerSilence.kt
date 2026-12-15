package com.emtiaj.dndscheduler.engine

import com.emtiaj.dndscheduler.model.FocusMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

data class City(val id: String, val name: String, val nameBn: String, val country: String, val lat: Double, val lng: Double, val zone: String)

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
}

data class PrayerConfig(
    val enabled: Boolean = false,
    val cityId: String = "dhaka",
    val method: CalcMethod = CalcMethod.KARACHI,
    val asr: AsrMethod = AsrMethod.HANAFI,
    val delayMinutes: Int = 10,      // jamaat usually starts a little after adhan
    val durationMinutes: Int = 20,
    val jumuahMinutes: Int = 60,
    val enabledPrayers: Set<Prayer> = Prayer.entries.toSet(),
    val mode: FocusMode = FocusMode.PRIORITY,
)

object PrayerSilence {

    fun times(cfg: PrayerConfig, date: LocalDate): DayPrayerTimes {
        val c = Cities.byId(cfg.cityId)
        return PrayerTimes.calculate(date, c.lat, c.lng, ZoneId.of(c.zone), cfg.method, cfg.asr)
    }

    /** Quiet windows for every enabled prayer overlapping [from, to). */
    fun windows(cfg: PrayerConfig, from: Instant, to: Instant, labels: (Prayer, Boolean) -> String): List<QuietWindow> {
        if (!cfg.enabled || cfg.enabledPrayers.isEmpty()) return emptyList()
        val city = Cities.byId(cfg.cityId)
        val zone = ZoneId.of(city.zone)
        val out = ArrayList<QuietWindow>()
        var date = from.atZone(zone).toLocalDate().minusDays(1)
        val last = to.atZone(zone).toLocalDate()
        while (!date.isAfter(last)) {
            val day = PrayerTimes.calculate(date, city.lat, city.lng, zone, cfg.method, cfg.asr)
            for ((prayer, time) in day.times) {
                if (prayer !in cfg.enabledPrayers) continue
                val isJumuah = prayer == Prayer.DHUHR && date.dayOfWeek == DayOfWeek.FRIDAY
                val start = ZonedDateTime.of(date, time, zone).plusMinutes(if (isJumuah) 0L else cfg.delayMinutes.toLong())
                val len = if (isJumuah) cfg.jumuahMinutes else cfg.durationMinutes
                val end = start.plusMinutes(len.toLong())
                if (end.toInstant().isAfter(from) && start.toInstant().isBefore(to)) {
                    out += QuietWindow(start.toInstant(), end.toInstant(), cfg.mode, QuietSource.PRAYER, labels(prayer, isJumuah), icon = "mosque", color = 5)
                }
            }
            date = date.plusDays(1)
        }
        return out
    }
}
