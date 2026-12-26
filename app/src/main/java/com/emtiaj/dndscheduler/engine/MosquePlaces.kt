package com.emtiaj.dndscheduler.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.receiver.GeofenceReceiver
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * 5.0 mosque auto-silence: the phone goes quiet within about 120 m of a saved mosque and
 * comes back when you walk away. Uses Google Play services geofencing, which watches
 * location in the system's own low-power way; this app never tracks a route.
 */
object MosquePlaces {
    data class Mosque(val id: String, val name: String, val lat: Double, val lng: Double)

    data class Settings(
        val enabled: Boolean = false,
        val radius: Int = 120,
        /** Only silence around prayer times, for people who live or work next to a mosque. */
        val onlyPrayerTimes: Boolean = false,
        val mode: FocusMode = FocusMode.PRIORITY,
    )

    /** Where the phone is right now, as the last geofence event said. */
    data class Presence(val mosqueId: String, val since: Instant)

    const val MIN_RADIUS = 80
    const val MAX_RADIUS = 250
    /** Never stay quiet longer than this from one arrival, in case the "left" event is lost. */
    const val MAX_HOURS = 3L
    private const val MAX_MOSQUES = 30
    private const val FILE = "v50_places"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ---- saved mosques and settings ----

    fun mosques(c: Context): List<Mosque> = runCatching {
        val a = JSONArray(sp(c).getString("list", "[]"))
        (0 until a.length()).map { i -> a.getJSONObject(i).let { Mosque(it.getString("id"), it.getString("n"), it.getDouble("la"), it.getDouble("lo")) } }
    }.getOrDefault(emptyList())

    private fun save(c: Context, list: List<Mosque>) = sp(c).edit {
        putString("list", JSONArray(list.map { JSONObject().put("id", it.id).put("n", it.name).put("la", it.lat).put("lo", it.lng) }).toString())
    }

    /** Adds a mosque (a near-duplicate within 30 m replaces the old one). Returns false when the list is full. */
    fun add(c: Context, m: Mosque): Boolean {
        val cur = mosques(c).filterNot { WorldCities.distanceKm(it.lat, it.lng, m.lat, m.lng) < 0.03 }
        if (cur.size >= MAX_MOSQUES) return false
        save(c, cur + m); return true
    }

    fun remove(c: Context, id: String) {
        save(c, mosques(c).filterNot { it.id == id })
        if (presence(c)?.mosqueId == id) setPresence(c, null)
    }

    fun settings(c: Context) = sp(c).let {
        Settings(it.getBoolean("on", false), it.getInt("r", 120), it.getBoolean("prayer", false), FocusMode.fromId(it.getInt("mode", FocusMode.PRIORITY.id)))
    }

    fun setSettings(c: Context, s: Settings) = sp(c).edit {
        putBoolean("on", s.enabled); putInt("r", s.radius.coerceIn(MIN_RADIUS, MAX_RADIUS)); putBoolean("prayer", s.onlyPrayerTimes); putInt("mode", s.mode.id)
    }

    fun presence(c: Context): Presence? {
        val id = sp(c).getString("at", null) ?: return null
        return Presence(id, Instant.ofEpochMilli(sp(c).getLong("since", 0)))
    }

    fun setPresence(c: Context, p: Presence?) = sp(c).edit {
        if (p == null) { remove("at"); remove("since") } else { putString("at", p.mosqueId); putLong("since", p.since.toEpochMilli()) }
    }

    /** A geofence said the phone arrived at one of [ids]. A stay already running keeps its start. */
    fun arrived(c: Context, ids: List<String>, now: Instant) {
        val known = mosques(c).map { it.id }.toSet()
        val id = ids.firstOrNull { it in known } ?: return
        if (presence(c)?.mosqueId != id) setPresence(c, Presence(id, now))
    }

    /** A geofence said the phone left [ids]. Leaving another mosque doesn't end this stay. */
    fun left(c: Context, ids: List<String>) {
        if (presence(c)?.mosqueId in ids) setPresence(c, null)
    }

    // ---- the quiet window ----

    /**
     * The window to add to the timeline while the phone is at a mosque. Pure, unit tested.
     * With [Settings.onlyPrayerTimes], only the parts that overlap a prayer's quiet time
     * (15 minutes either side) count.
     */
    fun windows(s: Settings, p: Presence?, name: String, label: String, prayer: List<QuietWindow>, now: Instant): List<QuietWindow> {
        if (!s.enabled || p == null) return emptyList()
        val end = p.since.plusSeconds(MAX_HOURS * 3600)
        if (!end.isAfter(now)) return emptyList()
        val full = QuietWindow(p.since, end, s.mode, QuietSource.PLACE, label.ifBlank { name }, icon = "mosque", color = 5)
        if (!s.onlyPrayerTimes) return listOf(full)
        return prayer.filter { it.prayer != null }.mapNotNull { w ->
            val a = maxOf(full.start, w.start.minusSeconds(900))
            val b = minOf(full.end, w.end.plusSeconds(900))
            if (b.isAfter(a)) full.copy(start = a, end = b) else null
        }
    }

    // ---- permissions and geofences ----

    fun hasFine(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasBackground(c: Context) = Build.VERSION.SDK_INT < 29 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun ready(c: Context) = hasFine(c) && hasBackground(c)

    private fun pending(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 77, Intent(c, GeofenceReceiver::class.java).setAction(GeofenceReceiver.ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
    )

    /**
     * Registers one geofence per saved mosque, or removes them all when the feature is off.
     * Geofences are cleared by a reboot or an app update, so this runs on every reconcile
     * reason that follows those.
     */
    @SuppressLint("MissingPermission")
    fun sync(c: Context) {
        val app = c.applicationContext
        val s = settings(app)
        val client = runCatching { LocationServices.getGeofencingClient(app) }.getOrNull() ?: return
        val list = mosques(app)
        if (!s.enabled || list.isEmpty() || !ready(app)) {
            runCatching { client.removeGeofences(pending(app)) }
            if (!s.enabled || list.isEmpty()) setPresence(app, null)
            return
        }
        val fences = list.map {
            Geofence.Builder().setRequestId(it.id).setCircularRegion(it.lat, it.lng, s.radius.toFloat())
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
                .setNotificationResponsiveness(60_000)
                .build()
        }
        val req = GeofencingRequest.Builder().setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER).addGeofences(fences).build()
        runCatching {
            client.removeGeofences(pending(app)).addOnCompleteListener {
                runCatching { client.addGeofences(req, pending(app)) }
            }
        }
    }
}
