package com.emtiaj.dndscheduler.engine

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.cos

/**
 * 5.0: where mosques come from.
 *  - Offline: Bangladesh mosques from OpenStreetMap, packed into the app (assets/mosques_bd.tsv; the APK compresses it).
 *    Data © OpenStreetMap contributors, ODbL.
 *  - Online: OpenStreetMap's Overpass search around a point, for anywhere in the world.
 *  - Google Maps: a place shared from the Maps app; its link is read for the location.
 */
object MosqueDirectory {
    data class Entry(val lat: Double, val lng: Double, val nameEn: String, val nameBn: String) {
        fun name(bangla: Boolean): String = when {
            bangla && nameBn.isNotBlank() -> nameBn
            nameEn.isNotBlank() -> nameEn
            else -> nameBn
        }
        val id get() = "osm:%.5f,%.5f".format(java.util.Locale.ROOT, lat, lng)
    }

    @Volatile private var cache: List<Entry>? = null

    suspend fun all(context: Context): List<Entry> = cache ?: withContext(Dispatchers.IO) {
        cache ?: runCatching {
            context.assets.open("mosques_bd.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { l ->
                    val p = l.split('\t')
                    if (p.size < 2) null else Entry(p[0].toInt() / 1e5, p[1].toInt() / 1e5, p.getOrElse(2) { "" }, p.getOrElse(3) { "" })
                }.toList()
            }
        }.getOrDefault(emptyList()).also { cache = it }
    }

    /** Fast distance in metres, good enough under a few kilometres. */
    fun metres(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val x = Math.toRadians(lng2 - lng1) * cos(Math.toRadians((lat1 + lat2) / 2))
        val y = Math.toRadians(lat2 - lat1)
        return Math.sqrt(x * x + y * y) * 6_371_000.0
    }

    fun nearest(list: List<Entry>, lat: Double, lng: Double, n: Int = 25, withinM: Double = 5_000.0): List<Pair<Entry, Double>> =
        list.asSequence().filter { abs(it.lat - lat) < 0.06 && abs(it.lng - lng) < 0.06 }
            .map { it to metres(lat, lng, it.lat, it.lng) }.filter { it.second <= withinM }
            .sortedBy { it.second }.take(n).toList()

    private fun abs(d: Double) = if (d < 0) -d else d

    fun search(list: List<Entry>, query: String, lat: Double?, lng: Double?, n: Int = 30): List<Entry> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        val hits = list.filter { it.nameEn.lowercase().contains(q) || it.nameBn.contains(q) }
        return (if (lat != null && lng != null) hits.sortedBy { metres(lat, lng, it.lat, it.lng) } else hits).take(n)
    }

    // ---- online (OpenStreetMap) ----

    suspend fun online(lat: Double, lng: Double, radiusM: Int = 2_000): List<Entry> = withContext(Dispatchers.IO) {
        val q = "[out:json][timeout:20];nwr[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$radiusM,$lat,$lng);out center 60;"
        val c = (URL("https://overpass-api.de/api/interpreter").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 25_000
            setRequestProperty("User-Agent", "DNDScheduler-Android")
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }
        try {
            c.outputStream.use { it.write(("data=" + URLEncoder.encode(q, "UTF-8")).toByteArray()) }
            parseOverpass(c.inputStream.bufferedReader().readText())
        } finally { c.disconnect() }
    }

    fun parseOverpass(json: String): List<Entry> {
        val els = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        return (0 until els.length()).mapNotNull { i ->
            val e = els.getJSONObject(i)
            val la = if (e.has("lat")) e.getDouble("lat") else e.optJSONObject("center")?.optDouble("lat") ?: return@mapNotNull null
            val lo = if (e.has("lon")) e.getDouble("lon") else e.optJSONObject("center")?.optDouble("lon") ?: return@mapNotNull null
            val t = e.optJSONObject("tags")
            val name = t?.optString("name").orEmpty()
            val bnName = t?.optString("name:bn").orEmpty().ifBlank { if (name.any { it in '\u0980'..'\u09FF' }) name else "" }
            val enName = t?.optString("name:en").orEmpty().ifBlank { if (name.any { it in '\u0980'..'\u09FF' }) "" else name }
            Entry(la, lo, enName, bnName)
        }
    }

    // ---- Google Maps links ----

    private val urlRx = Regex("""https?://\S+""")

    fun isMapsLink(text: String): Boolean = urlRx.findAll(text).any { m ->
        val u = m.value.lowercase()
        "maps.app.goo.gl" in u || "goo.gl/maps" in u || "google.com/maps" in u || "maps.google." in u || "g.co/kgs" in u
    } || text.trim().startsWith("geo:")

    /** Coordinates written in a Maps URL, or null. The place pin (!3d…!4d) beats the map view (@…). */
    fun coordsIn(url: String): Pair<Double, Double>? {
        val u = URLDecoder.decode(url, "UTF-8")
        val pats = listOf(
            Regex("""!3d(-?\d+\.\d+)!4d(-?\d+\.\d+)"""),
            Regex("""[?&](?:q|query|ll|destination|center)=(-?\d+\.\d+),\s*(-?\d+\.\d+)"""),
            Regex("""geo:(-?\d+\.\d+),(-?\d+\.\d+)"""),
            Regex("""/search/(-?\d+\.\d+),\+?(-?\d+\.\d+)"""),
            Regex("""@(-?\d+\.\d+),(-?\d+\.\d+)"""),
        )
        for (p in pats) p.find(u)?.let { m ->
            val la = m.groupValues[1].toDouble(); val lo = m.groupValues[2].toDouble()
            if (la in -90.0..90.0 && lo in -180.0..180.0) return la to lo
        }
        return null
    }

    /** The place name: the first line that isn't a link, or the /place/… part of the URL. */
    fun nameIn(text: String): String {
        text.lines().map { it.trim() }.firstOrNull { it.isNotBlank() && urlRx.find(it) == null && !it.startsWith("geo:") }?.let { return it.take(80) }
        Regex("""/place/([^/@?]+)""").find(text)?.let { return URLDecoder.decode(it.groupValues[1], "UTF-8").replace('+', ' ').take(80) }
        return ""
    }

    data class Shared(val name: String, val lat: Double, val lng: Double)

    /** Reads a shared Maps text, opening short links to find the location (needs internet). */
    suspend fun fromShare(text: String): Shared? = withContext(Dispatchers.IO) {
        val name = nameIn(text)
        coordsIn(text)?.let { return@withContext Shared(name, it.first, it.second) }
        var url = urlRx.find(text)?.value ?: return@withContext null
        repeat(6) {
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false; connectTimeout = 10_000; readTimeout = 10_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) DNDScheduler")
            }
            try {
                val code = c.responseCode
                val loc = c.getHeaderField("Location")
                if (code in 300..399 && loc != null) {
                    url = URL(URL(url), loc).toString()
                    coordsIn(url)?.let { return@withContext Shared(name.ifBlank { nameIn(url) }, it.first, it.second) }
                    // Consent pages carry the real address in ?continue=
                    Regex("""[?&]continue=([^&]+)""").find(url)?.let { m -> url = URLDecoder.decode(m.groupValues[1], "UTF-8") }
                } else {
                    val body = c.inputStream.bufferedReader().use { r -> r.readText().take(400_000) }
                    coordsIn(body)?.let { return@withContext Shared(name.ifBlank { nameIn(url) }, it.first, it.second) }
                    return@withContext null
                }
            } finally { c.disconnect() }
        }
        null
    }
}
