package com.emtiaj.dndscheduler.engine

import android.content.Context
import androidx.core.content.edit
import com.emtiaj.dndscheduler.data.Prefs
import java.time.Instant
import java.time.ZoneId

/**
 * 4.2: when the phone moves to another time zone (a trip, Umrah, a flight home), prayer
 * times for the old city would be hours off. Offer to switch to a city in the new zone.
 * Nothing changes without a tap.
 */
object Travel {
    private const val FILE = "v42_travel"
    private const val K_DISMISSED = "dismissed_zone"

    /** True when the prayer city's clock differs from the phone's right now. */
    fun zoneMismatch(cfg: PrayerConfig, phone: ZoneId, now: Instant): Boolean =
        cfg.enabled && cfg.zone.rules.getOffset(now) != phone.rules.getOffset(now)

    /**
     * The city to offer. A fix near the phone wins; otherwise a built-in city in that zone;
     * otherwise the first world city in that zone (the list is ordered by population).
     */
    fun pick(phone: ZoneId, near: City?, builtIn: List<City>, world: List<City>): City? {
        if (near != null && sameZone(near, phone)) return near
        return builtIn.firstOrNull { sameZone(it, phone) } ?: world.firstOrNull { sameZone(it, phone) }
    }

    private fun sameZone(c: City, z: ZoneId) = runCatching { ZoneId.of(c.zone).normalized() == z.normalized() || ZoneId.of(c.zone).id == z.id }.getOrDefault(false)

    /** What to offer right now, or null. Uses a recent location only if the user already allowed it. */
    suspend fun suggestion(context: Context, now: Instant = Instant.now(), phone: ZoneId = ZoneId.systemDefault()): City? {
        val cfg = Prefs.get(context).current.prayer
        if (!zoneMismatch(cfg, phone, now)) return null
        if (dismissed(context) == phone.id) return null
        val near = runCatching {
            LocationHelper.lastKnown(context)?.let { WorldCities.nearest(context, it.latitude, it.longitude) }
        }.getOrNull()
        return pick(phone, near, Cities.all, WorldCities.all(context))
    }

    fun dismiss(context: Context, phone: ZoneId = ZoneId.systemDefault()) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(K_DISMISSED, phone.id) }

    private fun dismissed(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(K_DISMISSED, null)

    /** Switch prayer times to [city]. Jamaat timetables stay; they are offsets from adhan or fixed clock times. */
    suspend fun switchTo(context: Context, city: City) {
        val prefs = Prefs.get(context)
        val cfg = prefs.current.prayer
        prefs.setPrayer(if (city.isCustom) cfg.copy(cityId = city.id, customPlace = city) else cfg.copy(cityId = city.id, customPlace = null))
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { remove(K_DISMISSED) }
        FocusEngine.reconcile(context, "travel")
    }
}
