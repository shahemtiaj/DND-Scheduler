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
        (withinM / 100_000.0 + 0.01).let { box -> list.asSequence().filter { abs(it.lat - lat) < box && abs(it.lng - lng) < box } }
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

    /** Overpass servers, tried in turn: the main one is often busy. */
    private val OVERPASS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
    )

    /** What an online search found: the mosques, and how far out it had to look. null = no server answered. */
    data class OnlineResult(val list: List<Entry>, val radiusM: Int)

    /**
     * 5.0.2: OpenStreetMap search around a point. Starts at 2 km and widens to 5 and then 10 km
     * when nothing is found, since villages often have no mosque mapped close by.
     * Mosques are matched by their tags and, for buildings mapped without them, by name.
     */
    suspend fun onlineSearch(lat: Double, lng: Double, radii: List<Int> = listOf(2_000, 5_000, 10_000)): OnlineResult? = withContext(Dispatchers.IO) {
        var answered = false
        for (r in radii) {
            val found = overpass(query(lat, lng, r)) ?: continue
            answered = true
            if (found.isNotEmpty()) return@withContext OnlineResult(dedupe(found), r)
        }
        if (answered) OnlineResult(emptyList(), radii.last()) else null
    }

    /** Kept for callers and tests that want a single radius. */
    suspend fun online(lat: Double, lng: Double, radiusM: Int = 2_000): List<Entry> =
        onlineSearch(lat, lng, listOf(radiusM))?.list ?: throw java.io.IOException("OpenStreetMap didn't answer")

    /**
     * Only an approximate position leaves the phone: rounded to 0.01° (about 1 km), and the
     * search widened by 1 km to make up for it. Distances are worked out on the phone.
     */
    fun query(lat: Double, lng: Double, radiusM: Int): String {
        val at = "(around:${radiusM + 1_000},${"%.2f".format(java.util.Locale.ROOT, lat)},${"%.2f".format(java.util.Locale.ROOT, lng)})"
        return "[out:json][timeout:25];(" +
            "nwr[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"]$at;" +
            "nwr[\"building\"=\"mosque\"]$at;" +
            "nwr[\"amenity\"=\"place_of_worship\"][\"name\"~\"mosque|masjid|mosjid|musjid|jame|মসজিদ\",i]$at;" +
            ");out center 80;"
    }

    private fun overpass(q: String): List<Entry>? {
        for (server in OVERPASS) {
            val r = runCatching {
                val c = (URL(server).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; doOutput = true; connectTimeout = 12_000; readTimeout = 30_000
                    setRequestProperty("User-Agent", "DNDScheduler-Android (github.com/shahemtiaj/DND-Scheduler)")
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    setRequestProperty("Accept-Encoding", "gzip")
                }
                try {
                    c.outputStream.use { it.write(("data=" + URLEncoder.encode(q, "UTF-8")).toByteArray()) }
                    if (c.responseCode != 200) null else parseOverpass(readText(c, 4_000_000))
                } finally { c.disconnect() }
            }.getOrNull()
            if (r != null) return r
        }
        return null
    }

    // ---- online (Google Maps) ----

    /**
     * Reads an answer as text, unpacking gzip ourselves: Google sometimes compresses even when not
     * asked, and Android only unpacks it by itself when it added the header. So ask for gzip
     * explicitly ([open] does) and always unpack here, on every phone and in tests alike.
     */
    fun readText(c: HttpURLConnection, limit: Int): String {
        val raw = java.io.BufferedInputStream(c.inputStream)
        raw.mark(2)
        val b0 = raw.read(); val b1 = raw.read()
        raw.reset()
        val gz = c.contentEncoding.equals("gzip", true) || (b0 == 0x1f && b1 == 0x8b)
        val stream = if (gz) java.util.zip.GZIPInputStream(raw) else raw
        return stream.bufferedReader(Charsets.UTF_8).use { r ->
            val sb = StringBuilder(); val buf = CharArray(16_384)
            while (sb.length < limit) { val n = r.read(buf); if (n < 0) break; sb.append(buf, 0, n) }
            sb.take(limit).toString()
        }
    }

    private fun open(url: String, followRedirects: Boolean = true): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = followRedirects; connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("User-Agent", DESKTOP_UA); setRequestProperty("Accept-Language", "en")
            setRequestProperty("Accept-Encoding", "gzip")
            // Java's default Accept list makes Google answer some requests in a binary format.
            setRequestProperty("Accept", "*/*")
        }

    /** Google's search result rows: "[null,null,lat,lng],\"0x…:0x…\",\"Name\"". */
    fun parseGooglePlaces(body: String): List<Entry> {
        val rx = Regex("""\[null,null,(-?\d+\.\d+),(-?\d+\.\d+)\],"0x[0-9a-fA-F]+:0x[0-9a-fA-F]+","((?:[^"\\]|\\.){0,120})"""")
        return dedupe(rx.findAll(body).mapNotNull { m ->
            val la = m.groupValues[1].toDouble(); val lo = m.groupValues[2].toDouble()
            if (la !in -90.0..90.0 || lo !in -180.0..180.0) return@mapNotNull null
            val name = unescapeJson(m.groupValues[3])
            if (name.any { it in '\u0980'..'\u09FF' }) Entry(la, lo, "", name) else Entry(la, lo, name, "")
        }.toList())
    }

    private fun unescapeJson(s: String): String = runCatching { org.json.JSONArray("[\"$s\"]").getString(0) }.getOrDefault(s)

    /** The search link a Maps page carries for its own results, made fetchable. */
    fun embeddedLink(page: String, prefix: String): String? {
        val raw = Regex(Regex.escape(prefix) + """[^"'\s<>]+""").find(page)?.value ?: return null
        return raw.replace("&amp;", "&").replace("\\u0026", "&").replace("\u0026", "&").replace("\\u003d", "=").replace("\u003d", "=")
            // A signed link ("&sig=…") is answered in Google's binary format; without it, in readable JSON.
            .replace(Regex("""&sig=[^&]*"""), "")
    }

    private fun get(url: String, limit: Int = 800_000): String? = runCatching {
        val c = open(url)
        try { if (c.responseCode == 200) readText(c, limit) else null } finally { c.disconnect() }
    }.getOrNull()

    /**
     * 5.0.3: mosques around a point from Google Maps, which knows far more village mosques than
     * OpenStreetMap (in Gunoi, Habiganj, OpenStreetMap's nearest is 5 km away; Google lists
     * twenty within 3 km). Only an approximate position (0.01°, about 1 km) is sent; the map
     * page for that spot carries the link to its own results, which hold each place's
     * coordinates. null = Google didn't answer.
     */
    suspend fun googleNearby(lat: Double, lng: Double): List<Entry>? = withContext(Dispatchers.IO) {
        val at = "%.2f,%.2f".format(java.util.Locale.ROOT, lat, lng)
        var answered = false
        // Google now and then answers with an empty list; a second or third try (a different zoom) fills it.
        for ((i, zoom) in listOf(14, 15, 13).withIndex()) {
            if (i > 0) kotlinx.coroutines.delay(700L * i)
            val page = get("https://www.google.com/maps/search/mosque/@$at,${zoom}z?hl=en") ?: continue
            answered = true
            val fromPage = parseGooglePlaces(page)
            if (fromPage.isNotEmpty()) return@withContext fromPage
            val link = embeddedLink(page, "/search?tbm=map") ?: continue
            val found = get("https://www.google.com$link")?.let { parseGooglePlaces(it) }.orEmpty()
            if (found.isNotEmpty()) return@withContext found
        }
        if (answered) emptyList() else null
    }

    /** All online sources together: Google Maps first, OpenStreetMap to fill gaps. null = neither answered. */
    suspend fun nearbyOnline(lat: Double, lng: Double): List<Entry>? {
        val g = googleNearby(lat, lng)
        val o = if (g.isNullOrEmpty()) onlineSearch(lat, lng)?.list else runCatching { onlineSearch(lat, lng, listOf(2_000))?.list }.getOrNull()
        if (g == null && o == null) return null
        return dedupe(g.orEmpty() + o.orEmpty())
    }

    /** The same mosque mapped twice (a building and a point) shows once. */
    fun dedupe(list: List<Entry>): List<Entry> {
        val out = ArrayList<Entry>()
        for (e in list) if (out.none { metres(it.lat, it.lng, e.lat, e.lng) < 25 }) out += e
        return out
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
        // Web pages carry stray "%" signs that make the decoder throw; read those as they are.
        val u = runCatching { URLDecoder.decode(url, "UTF-8") }.getOrElse { url.replace("%2C", ",").replace("%2c", ",") }
        val pats = listOf(
            Regex("""!3d(-?\d+\.\d+)!4d(-?\d+\.\d+)"""),
            Regex("""[?&](?:q|query|ll|destination|center)=(-?\d+\.\d+),\s*(-?\d+\.\d+)"""),
            Regex("""geo:(-?\d+\.\d+),(-?\d+\.\d+)"""),
            Regex("""/search/(-?\d+\.\d+),\+?(-?\d+\.\d+)"""),
            Regex("""@(-?\d+\.\d+),(-?\d+\.\d+)"""),
            Regex("""[?&]center=(-?\d+\.\d+),(-?\d+\.\d+)"""),
        )
        for (p in pats) p.find(u)?.let { m ->
            val la = m.groupValues[1].toDouble(); val lo = m.groupValues[2].toDouble()
            if (la in -90.0..90.0 && lo in -180.0..180.0) return la to lo
        }
        return null
    }

    /** The place name: the first line that isn't a link, or the /place/… part of the URL. */
    fun nameIn(text: String): String {
        text.lines().map { it.trim().removePrefix("- ").trim() }.firstOrNull { it.isNotBlank() && urlRx.find(it) == null && !it.startsWith("geo:") }?.let { return it.take(80) }
        Regex("""/place/([^/@?]+)""").find(text)?.let { return URLDecoder.decode(it.groupValues[1], "UTF-8").replace('+', ' ').take(80) }
        return ""
    }

    data class Shared(val name: String, val lat: Double, val lng: Double)

    /** Google's id for a place, as Maps links carry it ("ftid=0x…:0x…" or "!1s0x…:0x…"). */
    fun ftidIn(text: String): String? {
        val t = runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)
        return Regex("""(0x[0-9a-fA-F]+:0x[0-9a-fA-F]+)""").find(t)?.groupValues?.get(1)?.lowercase()
    }

    /** The search words of a Maps link (?q=…), without any coordinates. */
    fun queryIn(url: String): String? {
        val m = Regex("""[?&]q=([^&#]+)""").find(url) ?: return null
        val q = runCatching { URLDecoder.decode(m.groupValues[1], "UTF-8") }.getOrDefault(m.groupValues[1]).trim()
        return q.takeIf { it.isNotBlank() && Regex("""^-?\d+\.\d+,\s*-?\d+\.\d+$""").find(it) == null }
    }

    /**
     * Where Google's place search puts a place: each result is "[null,null,lat,lng],\"0x…:0x…\"".
     * With [ftid], only the place with that id; without, the first result.
     */
    fun coordsInPlaceSearch(body: String, ftid: String?): Pair<Double, Double>? {
        val rx = Regex("""\[null,null,(-?\d+\.\d+),(-?\d+\.\d+)\],"(0x[0-9a-fA-F]+:0x[0-9a-fA-F]+)"""")
        val all = rx.findAll(body).map { Triple(it.groupValues[1].toDouble(), it.groupValues[2].toDouble(), it.groupValues[3].lowercase()) }.toList()
        val hit = (if (ftid != null) all.firstOrNull { it.third == ftid } else all.firstOrNull()) ?: return null
        return (hit.first to hit.second).takeIf { it.first in -90.0..90.0 && it.second in -180.0..180.0 }
    }

    /** A place's own answer: the first "[null,null,lat,lng]" after the map view is the place. */
    fun coordsInPreviewPlace(body: String): Pair<Double, Double>? =
        Regex("""\[null,null,(-?\d+\.\d+),(-?\d+\.\d+)\]""").find(body)?.let { m ->
            (m.groupValues[1].toDouble() to m.groupValues[2].toDouble()).takeIf { it.first in -90.0..90.0 && it.second in -180.0..180.0 }
        }

    private const val DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"

    /**
     * 5.0.2: links to a named place (the usual share from the Maps app) carry its name and
     * Google's place id but no coordinates; the page that opens finds them later with
     * JavaScript. Google's place search for that name returns the coordinates next to each
     * place id, so the place is matched by id.
     */
    private fun placeSearch(query: String): String? = get("https://www.google.com/search?tbm=map&hl=en&q=" + URLEncoder.encode(query, "UTF-8"), 600_000)

    /**
     * Tries the place's own name first ("Name" out of "Name, Address"), which Google answers
     * with a list carrying place ids; then the whole text. The place whose id matches wins.
     */
    private fun lookUpPlace(query: String, ftid: String?): Pair<Double, Double>? {
        val tries = listOf(query.substringBefore(',').trim(), query.trim()).filter { it.length >= 2 }.distinct()
        var fallback: Pair<Double, Double>? = null
        for (q in tries) {
            val body = placeSearch(q) ?: continue
            if (ftid != null) coordsInPlaceSearch(body, ftid)?.let { return it }
            if (fallback == null) fallback = coordsInPlaceSearch(body, null)
        }
        return fallback
    }

    /** Reads a shared Maps text, opening short links to find the location (needs internet). */
    suspend fun fromShare(text: String): Shared? = withContext(Dispatchers.IO) {
        val name = nameIn(text)
        coordsIn(text)?.let { return@withContext Shared(name, it.first, it.second) }
        var url = urlRx.find(text)?.value ?: return@withContext null
        val seen = mutableListOf(url)
        for (hop in 0 until 6) {
            val c = open(url, followRedirects = false)
            try {
                val code = runCatching { c.responseCode }.getOrDefault(-1)
                val loc = c.getHeaderField("Location")
                if (code in 300..399 && loc != null) {
                    url = URL(URL(url), loc).toString()
                    // Consent pages carry the real address in ?continue=
                    Regex("""[?&]continue=([^&]+)""").find(url)?.let { m -> url = runCatching { URLDecoder.decode(m.groupValues[1], "UTF-8") }.getOrDefault(url) }
                    seen += url
                    coordsIn(url)?.let { return@withContext Shared(name.ifBlank { nameIn(url) }, it.first, it.second) }
                } else {
                    if (code == 200) {
                        val body = readText(c, 600_000)
                        // A pin written into the page (old links, dropped pins).
                        Regex("""!3d(-?\d+\.\d+)!4d(-?\d+\.\d+)""").find(body)?.let { m ->
                            return@withContext Shared(name.ifBlank { nameIn(url) }, m.groupValues[1].toDouble(), m.groupValues[2].toDouble())
                        }
                        // 5.0.3: a named place. The page carries the link it uses to load the place, whose
                        // answer starts with the place's coordinates.
                        embeddedLink(body, "/maps/preview/place?")?.let { link ->
                            for (attempt in 0 until 3) {
                                if (attempt > 0) Thread.sleep(600L * attempt)
                                get("https://www.google.com$link")?.let { place -> coordsInPreviewPlace(place) }?.let {
                                    return@withContext Shared(name.ifBlank { nameIn(url) }, it.first, it.second)
                                }
                            }
                        }
                    }
                    break
                }
            } finally { c.disconnect() }
        }
        // A named place: look its coordinates up by name and Google's place id.
        val all = seen.joinToString(" ")
        val ftid = ftidIn(all)
        val words = seen.firstNotNullOfOrNull { queryIn(it) } ?: name.ifBlank { null }
        if (words != null) lookUpPlace(words, ftid)?.let { return@withContext Shared(name.ifBlank { words.substringBefore(',').take(80) }, it.first, it.second) }
        null
    }
}
