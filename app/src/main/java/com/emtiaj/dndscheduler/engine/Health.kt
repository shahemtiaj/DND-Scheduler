package com.emtiaj.dndscheduler.engine

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import androidx.core.content.getSystemService
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.ui.util.OemSettings

/** One step of the reliability setup. [manual] steps can't be detected; the person ticks them. */
data class HealthItem(val id: String, val ok: Boolean, val manual: Boolean = false) {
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
        if (OemSettings.brand() != OemSettings.Brand.OTHER) {
            list += HealthItem(HealthItem.AUTOSTART, s.autostartDone, manual = true)
            list += HealthItem(HealthItem.RECENTS_LOCK, s.recentsLockDone, manual = true)
        }
        if (prefs.modeDisabledLabel.isNotEmpty()) list += HealthItem(HealthItem.MODES, false)
        return list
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
