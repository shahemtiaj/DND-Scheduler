package com.emtiaj.dndscheduler.engine

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService

/** Thin wrapper around the platform DND switch plus permission checks. */
class DndController(private val context: Context) {
    private val nm = context.getSystemService<NotificationManager>()!!

    val hasAccess: Boolean get() = nm.isNotificationPolicyAccessGranted

    /** 1 = all (off), 2 = priority, 3 = none, 4 = alarms. 0 = unknown. */
    val currentFilter: Int get() = nm.currentInterruptionFilter

    val isDndOn: Boolean get() = currentFilter > NotificationManager.INTERRUPTION_FILTER_ALL

    fun setFilter(filter: Int): Boolean {
        if (!hasAccess) return false
        return try {
            nm.setInterruptionFilter(filter); true
        } catch (e: SecurityException) {
            Log.w("DndController", "Can't change DND", e); false
        }
    }

    fun turnOff() = setFilter(NotificationManager.INTERRUPTION_FILTER_ALL)

    companion object {
        fun canScheduleExact(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < 31) return true
            return context.getSystemService<AlarmManager>()?.canScheduleExactAlarms() == true
        }

        fun canPostNotifications(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled()

        fun ignoresBatteryOptimizations(context: Context): Boolean {
            val pm = context.getSystemService<PowerManager>() ?: return true
            return pm.isIgnoringBatteryOptimizations(context.packageName)
        }
    }
}
