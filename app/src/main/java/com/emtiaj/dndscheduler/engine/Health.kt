package com.emtiaj.dndscheduler.engine

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import androidx.core.content.getSystemService
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.ui.util.OemSettings

/**
 * One step of the reliability setup. [manual] steps can't be read from the phone. [proof] says how we know
 * a step is done: read from the phone, shown by on-time changes, or ticked by the person.
 */
data class HealthItem(val id: String, val ok: Boolean, val manual: Boolean = false, val proof: Proof = Proof.NONE) {
    enum class Proof { NONE, PHONE, RESULTS, YOU }
    companion object {
        const val DND_ACCESS = "dnd_access"
        const val EXACT_ALARMS = "exact_alarms"
        const val NOTIFICATIONS = "notifications"
        const val BATTERY = "battery"
        const val BACKGROUND = "background"
        const val AUTOSTART = "autostart"
        const val RECENTS_LOCK = "recents_lock"
        const val MODES = "modes"
    }
}

/** Checks everything that decides whether the phone lets the app switch DND on time. */
object Health {
    fun check(context: Context): List<HealthItem> {
        val app = context.applicationContext
        val prefs = Prefs.get(app)
        val s = prefs.current
        val list = ArrayList<HealthItem>()
        list += HealthItem(HealthItem.DND_ACCESS, DndController(app).hasAccess)
        list += HealthItem(HealthItem.EXACT_ALARMS, DndController.canScheduleExact(app))
        list += HealthItem(HealthItem.NOTIFICATIONS, DndController.canPostNotifications(app))
        list += HealthItem(HealthItem.BATTERY, DndController.ignoresBatteryOptimizations(app))
        list += HealthItem(HealthItem.BACKGROUND, !backgroundRestricted(app))
        val brand = OemSettings.brand()
        val proven = proven(app)
        fun manual(id: String, ticked: Boolean) = HealthItem(
            id, ticked || proven, manual = true,
            proof = when { proven -> HealthItem.Proof.RESULTS; ticked -> HealthItem.Proof.YOU; else -> HealthItem.Proof.NONE },
        )
        if (brand.autostart || brand.neverSleep) {
            val read = OemSettings.autostartOn(app, brand)
            list += if (read != null) HealthItem(HealthItem.AUTOSTART, read, proof = if (read) HealthItem.Proof.PHONE else HealthItem.Proof.NONE)
            else manual(HealthItem.AUTOSTART, s.autostartDone)
        }
        if (brand.recentsLock) list += manual(HealthItem.RECENTS_LOCK, s.recentsLockDone)
        if (prefs.modeDisabledLabel.isNotEmpty()) list += HealthItem(HealthItem.MODES, false)
        return list
    }

    private const val PREFS = "v501_health"
    const val PROOF_CHANGES = 4
    const val PROOF_DAYS = 2

    /** True once on-time changes have shown the phone leaves the app alone (see [learnFrom]). */
    fun proven(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("proven_at", 0L) > 0L

    /**
     * Steps the phone can't report are ticked by results: [PROOF_CHANGES] timed changes over [PROOF_DAYS]
     * different days in the last week, every one on time. Two late ones take the tick away again.
     */
    fun learnFrom(context: Context, events: List<com.emtiaj.dndscheduler.model.ReliabilityEvent>, now: Long = System.currentTimeMillis()): Boolean {
        val week = events.filter {
            it.type in com.emtiaj.dndscheduler.model.ReliabilityEvent.TIMED && it.plannedAt > 0 && now - it.ranAt < 7 * 86_400_000L
        }
        val late = week.count { it.delaySeconds > com.emtiaj.dndscheduler.model.ReliabilityEvent.LATE_SECONDS }
        val days = week.map { java.time.Instant.ofEpochMilli(it.ranAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }.toSet()
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val was = sp.getLong("proven_at", 0L) > 0L
        val now2 = when {
            late >= 2 -> false
            !was && late == 0 && week.size >= PROOF_CHANGES && days.size >= PROOF_DAYS -> true
            else -> was
        }
        if (now2 != was) sp.edit().putLong("proven_at", if (now2) now else 0L).apply()
        return now2
    }

    /** 0-100. */
    fun score(items: List<HealthItem>): Int = if (items.isEmpty()) 100 else items.count { it.ok } * 100 / items.size

    /** Steps without which a change can be missed or late, not just less comfortable. */
    fun critical(items: List<HealthItem>): List<HealthItem> =
        items.filter { !it.ok && it.id in setOf(HealthItem.DND_ACCESS, HealthItem.EXACT_ALARMS, HealthItem.MODES, HealthItem.BACKGROUND) }

    /** Battery restricted by the person, or the phone put the app in its most limited bucket. */
    fun backgroundRestricted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 28) return false
        val am = context.getSystemService<ActivityManager>()
        if (am?.isBackgroundRestricted == true) return true
        if (Build.VERSION.SDK_INT >= 30) {
            val bucket = context.getSystemService<UsageStatsManager>()?.appStandbyBucket ?: return false
            if (bucket >= UsageStatsManager.STANDBY_BUCKET_RESTRICTED) return true
        }
        return false
    }
}
