package com.emtiaj.dndscheduler.engine

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * A mosque's timetable as a short line of text, for QR codes and messages:
 *
 *     DNDS1;p=dhaka;m=F360,F810,F960,A5,F1140/810;s=F270,F810,F1020,A5,F1230/810;ss=401;ws=1001
 *
 * One person types the times in once; everyone else scans or pastes the line.
 * Works offline: nothing is uploaded anywhere.
 */
object MosqueCode {
    const val PREFIX = "DNDS1;"

    /** What a code carries. [place] is null when the sender's place isn't included. */
    data class Shared(
        val place: City?,
        val main: SeasonSet,
        val seasons: Seasons,
    )

    fun encodeSet(s: SeasonSet): String =
        Prayer.entries.joinToString(",") { (s.jamaat[it] ?: JamaatRule.GENERIC.getValue(it)).encode() } + "/" + s.jumuahTime

    fun decodeSet(raw: String?): SeasonSet? {
        if (raw.isNullOrBlank()) return null
        val (rules, jum) = raw.split('/').let { (it.getOrNull(0) ?: "") to it.getOrNull(1) }
        val parts = rules.split(',')
        if (parts.size != Prayer.entries.size) return null
        val map = Prayer.entries.mapIndexedNotNull { i, p -> JamaatRule.decode(parts[i])?.let { p to it } }.toMap()
        if (map.size != Prayer.entries.size) return null
        val j = jum?.toIntOrNull()?.takeIf { it in 0..1439 } ?: (13 * 60 + 30)
        return SeasonSet(map, j)
    }

    fun encode(cfg: PrayerConfig, includePlace: Boolean = true): String {
        val parts = ArrayList<String>()
        if (includePlace) {
            val pl = cfg.place
            if (pl.isCustom) {
                parts += "n=" + enc(pl.name)
                parts += "la=" + "%.4f".format(java.util.Locale.ROOT, pl.lat)
                parts += "lo=" + "%.4f".format(java.util.Locale.ROOT, pl.lng)
                parts += "z=" + enc(pl.zone)
                parts += "c=" + enc(pl.country)
            } else parts += "p=" + pl.id
        }
        parts += "m=" + encodeSet(cfg.set(Season.MAIN))
        cfg.seasons.summer?.let {
            parts += "s=" + encodeSet(it)
            parts += "ss=" + cfg.seasons.summerStart
            parts += "ws=" + cfg.seasons.winterStart
        }
        cfg.seasons.ramadan?.let { parts += "r=" + encodeSet(it) }
        return PREFIX + parts.joinToString(";")
    }

    /** Finds a code anywhere in [text] (a pasted WhatsApp message, a scanned QR). */
    fun decode(text: String?): Shared? {
        if (text == null) return null
        val start = text.indexOf(PREFIX)
        if (start < 0) return null
        val body = text.substring(start + PREFIX.length).trim().split(Regex("\\s")).first()
        val kv = body.split(';').mapNotNull { p -> p.indexOf('=').takeIf { it > 0 }?.let { p.substring(0, it) to p.substring(it + 1) } }.toMap()
        val main = decodeSet(kv["m"]) ?: return null
        val place = when {
            kv["p"] != null -> Cities.find(kv["p"])
            kv["la"] != null && kv["lo"] != null -> {
                val lat = kv["la"]!!.toDoubleOrNull()
                val lng = kv["lo"]!!.toDoubleOrNull()
                if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) null
                else City(
                    id = City.CUSTOM_PREFIX + "shared", name = dec(kv["n"]).take(60), nameBn = "",
                    country = dec(kv["c"]).take(4), lat = lat, lng = lng,
                    zone = dec(kv["z"]).takeIf { z -> runCatching { java.time.ZoneId.of(z) }.isSuccess } ?: "UTC",
                )
            }
            else -> null
        }
        val seasons = Seasons(
            summer = decodeSet(kv["s"]),
            summerStart = kv["ss"]?.toIntOrNull()?.takeIf { validMonthDay(it) } ?: 401,
            winterStart = kv["ws"]?.toIntOrNull()?.takeIf { validMonthDay(it) } ?: 1001,
            ramadan = decodeSet(kv["r"]),
        )
        return Shared(place, main, seasons)
    }

    /** The config after taking a shared timetable (and, if wanted, its place). */
    fun apply(cfg: PrayerConfig, shared: Shared, usePlace: Boolean): PrayerConfig {
        var c = cfg.copy(
            timing = PrayerTiming.JAMAAT,
            jamaat = shared.main.jamaat,
            jumuahTime = shared.main.jumuahTime,
            seasons = shared.seasons,
        )
        val p = shared.place
        if (usePlace && p != null) c = if (p.isCustom) c.copy(cityId = p.id, customPlace = p) else c.copy(cityId = p.id, customPlace = null)
        return c
    }

    fun validMonthDay(v: Int): Boolean {
        val m = v / 100; val d = v % 100
        return m in 1..12 && d in 1..java.time.YearMonth.of(2024, m).lengthOfMonth()
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun dec(s: String?) = s?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() } ?: ""
}
