package com.emtiaj.dndscheduler.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.text.Normalizer
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * About 7,000 cities worldwide (Natural Earth populated places, public domain),
 * bundled so search and "use my location" work with no internet.
 */
object WorldCities {
    @Volatile private var cache: List<City>? = null

    fun all(context: Context): List<City> = cache ?: synchronized(this) {
        cache ?: load(context).also { cache = it }
    }

    private fun load(context: Context): List<City> {
        val used = HashSet<String>()
        return context.assets.open("world_cities.tsv").bufferedReader().useLines { lines ->
            lines.mapNotNull { line ->
                val p = line.split('\t')
                if (p.size < 6) return@mapNotNull null
                val name = p[0]
                val region = p[1]
                var id = City.CUSTOM_PREFIX + slug("$name-${p[2]}-$region")
                if (!used.add(id)) { var n = 2; while (!used.add("$id-$n")) n++; id = "$id-$n" }
                City(
                    id = id,
                    name = name, nameBn = "", country = p[2],
                    lat = p[3].toDoubleOrNull() ?: return@mapNotNull null,
                    lng = p[4].toDoubleOrNull() ?: return@mapNotNull null,
                    zone = p[5],
                ).also { regions[it.id] = region }
            }.toList()
        }
    }

    private val regions = HashMap<String, String>()

    private val ALIASES = mapOf(
        "mecca" to "makkah", "makka" to "makkah", "madinah" to "medina", "madina" to "medina",
        "al quds" to "jerusalem", "bombay" to "mumbai", "calcutta" to "kolkata", "dacca" to "dhaka",
        "chattogram" to "chittagong", "yangon" to "rangoon", "kiev" to "kyiv", "constantinople" to "istanbul",
        "peking" to "beijing", "new york" to "new york", "nyc" to "new york",
    )

    /** Province or state, for telling same-named cities apart. */
    fun region(city: City): String = regions[city.id].orEmpty()

    /**
     * Search: built-in cities first (they have Bangla names), then the world list.
     * Matches the start of a word, ignoring accents and case.
     */
    fun search(context: Context, query: String, limit: Int = 40): List<City> {
        val raw = fold(query.trim())
        if (raw.isEmpty()) return Cities.all
        // Common other spellings of the same city.
        val q = ALIASES.entries.firstOrNull { (k, _) -> k.startsWith(raw) && raw.length >= 3 }?.value ?: raw
        val local = Cities.all.filter { fold(it.name).contains(q) || it.nameBn.contains(query.trim()) }
        val seen = local.map { fold(it.name) to it.country }.toMutableSet()
        val world = all(context).asSequence()
            .filter { c -> fold(c.name).let { n -> n.startsWith(q) || n.contains(" $q") } || countryName(c.country).let { fold(it).startsWith(q) } }
            .filter { seen.add(fold(it.name) to it.country) }
            .take(limit)
            .toList()
        return local + world
    }

    /** Closest known city to a point, used to name the phone's location. */
    fun nearest(context: Context, lat: Double, lng: Double): City? =
        (Cities.all + all(context)).minByOrNull { distanceKm(lat, lng, it.lat, it.lng) }

    fun countryName(iso2: String, locale: Locale = Locale.getDefault()): String =
        if (iso2.isBlank()) "" else Locale("", iso2).getDisplayCountry(locale)

    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }

    private fun fold(s: String) = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('\'', ' ').replace('-', ' ')

    private fun slug(s: String) = fold(s).replace(Regex("[^a-z0-9]+"), "-").trim('-')
}

/** One coarse location fix, only when the user taps "Use my location". Nothing runs in the background. */
object LocationHelper {

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** The phone's last known position from the past day, without asking for a new fix. */
    @SuppressLint("MissingPermission")
    fun lastKnown(context: Context): Location? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        return lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }?.takeIf { System.currentTimeMillis() - it.time < 86_400_000L }
    }

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(context: Context): Location? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = lm.getProviders(true)
        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 6 * 3_600_000L) return last
        val provider = when {
            LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
            LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
            else -> return last
        }
        val fresh = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context)) { cont.resume(it) }
                } else {
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, { cont.resume(it) }, context.mainLooper)
                }
            }
        }
        return fresh ?: last
    }

    /**
     * 5.0: a location fresh enough to save a mosque or list mosques around the user.
     * Uses Google Play services' fused location ([highAccuracy] = GPS when saving the spot
     * the user is standing on); falls back to the system's GPS. A reading older than
     * [maxAgeMs] is never used, so a mosque is never saved where the user was hours ago.
     */
    @SuppressLint("MissingPermission")
    suspend fun freshLocation(context: Context, maxAgeMs: Long, highAccuracy: Boolean): Location? {
        if (!hasPermission(context)) return null
        lastKnown(context)?.let { if (System.currentTimeMillis() - it.time <= maxAgeMs && (!highAccuracy || (it.hasAccuracy() && it.accuracy <= 50f))) return it }
        val fused = withTimeoutOrNull(20_000) {
            runCatching {
                suspendCancellableCoroutine<Location?> { cont ->
                    val cts = com.google.android.gms.tasks.CancellationTokenSource()
                    cont.invokeOnCancellation { cts.cancel() }
                    com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context)
                        .getCurrentLocation(
                            if (highAccuracy) com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY
                            else com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                            cts.token,
                        )
                        .addOnSuccessListener { cont.resume(it) }
                        .addOnFailureListener { cont.resume(null) }
                }
            }.getOrNull()
        }
        if (fused != null) return fused
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val provider = if (highAccuracy && LocationManager.GPS_PROVIDER in lm.getProviders(true)) LocationManager.GPS_PROVIDER
            else lm.getProviders(true).firstOrNull { it == LocationManager.NETWORK_PROVIDER || it == LocationManager.GPS_PROVIDER } ?: return null
        return withTimeoutOrNull(20_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context)) { cont.resume(it) }
                } else {
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, { cont.resume(it) }, context.mainLooper)
                }
            }
        }
    }

    /** A place for prayer times at the phone's position, named after the nearest city. */
    fun placeFor(context: Context, loc: Location): City {
        val near = WorldCities.nearest(context, loc.latitude, loc.longitude)
        val zone = java.time.ZoneId.systemDefault().id
        return City(
            id = City.GPS_ID,
            name = near?.name ?: "%.2f, %.2f".format(Locale.US, loc.latitude, loc.longitude),
            nameBn = near?.nameBn.orEmpty(),
            country = near?.country.orEmpty(),
            lat = loc.latitude, lng = loc.longitude, zone = zone,
        )
    }
}
