package com.emtiaj.dndscheduler.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.receiver.DrivingReceiver
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity
import org.json.JSONObject
import java.time.Instant

/** 5.0 automations: quiet while driving, and a summary of what came in while quiet. */
object SmartAuto {
    private const val FILE = "v50_auto"
    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    data class Settings(val driving: Boolean = false, val drivingMode: FocusMode = FocusMode.PRIORITY, val summary: Boolean = false)

    fun settings(c: Context) = sp(c).let { Settings(it.getBoolean("drive", false), FocusMode.fromId(it.getInt("drive_mode", FocusMode.PRIORITY.id)), it.getBoolean("summary", false)) }
    fun setSettings(c: Context, s: Settings) = sp(c).edit { putBoolean("drive", s.driving); putInt("drive_mode", s.drivingMode.id); putBoolean("summary", s.summary) }

    // ---- driving ----

    const val DRIVE_MAX_HOURS = 4L

    fun drivingSince(c: Context): Instant? = sp(c).getLong("drive_since", 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
    fun setDriving(c: Context, since: Instant?) = sp(c).edit { if (since == null) remove("drive_since") else putLong("drive_since", since.toEpochMilli()) }

    /** Started (true) or stopped driving. Ignored while the feature is off. */
    fun onDriving(c: Context, started: Boolean, now: Instant) {
        if (!started) { setDriving(c, null); return }
        if (settings(c).driving && drivingSince(c) == null) setDriving(c, now)
    }

    /** Pure, unit tested. */
    fun drivingWindow(s: Settings, since: Instant?, now: Instant, label: String): QuietWindow? {
        if (!s.driving || since == null) return null
        val end = since.plusSeconds(DRIVE_MAX_HOURS * 3600)
        if (!end.isAfter(now)) return null
        return QuietWindow(since, end, s.drivingMode, QuietSource.DRIVING, label, icon = "car", color = 3)
    }

    fun hasActivityPermission(c: Context) = Build.VERSION.SDK_INT < 29 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    private fun drivingIntent(c: Context) = PendingIntent.getBroadcast(
        c, 78, Intent(c, DrivingReceiver::class.java).setAction(DrivingReceiver.ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
    )

    /** Starts or stops listening for "in a vehicle" from Google Play services. */
    @SuppressLint("MissingPermission")
    fun syncDriving(c: Context) {
        val app = c.applicationContext
        val client = runCatching { ActivityRecognition.getClient(app) }.getOrNull() ?: return
        if (!settings(app).driving || !hasActivityPermission(app)) {
            runCatching { client.removeActivityTransitionUpdates(drivingIntent(app)) }
            setDriving(app, null)
            return
        }
        val transitions = listOf(ActivityTransition.ACTIVITY_TRANSITION_ENTER, ActivityTransition.ACTIVITY_TRANSITION_EXIT).map {
            ActivityTransition.Builder().setActivityType(DetectedActivity.IN_VEHICLE).setActivityTransition(it).build()
        }
        runCatching { client.requestActivityTransitionUpdates(ActivityTransitionRequest(transitions), drivingIntent(app)) }
    }

    // ---- what you missed ----

    fun listenerEnabled(c: Context): Boolean {
        val flat = android.provider.Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: return false
        return flat.split(':').any { ComponentName.unflattenFromString(it)?.packageName == c.packageName }
    }

    fun listenerSettings(): Intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")

    data class Tally(val calls: Int, val messages: Int, val other: Int, val apps: Map<String, Int>) {
        val total get() = calls + messages + other
    }

    fun tally(c: Context): Tally {
        val o = runCatching { JSONObject(sp(c).getString("missed_apps", "{}")!!) }.getOrDefault(JSONObject())
        return Tally(sp(c).getInt("missed_calls", 0), sp(c).getInt("missed_msgs", 0), sp(c).getInt("missed_other", 0),
            o.keys().asSequence().associateWith { o.getInt(it) })
    }

    fun reset(c: Context) = sp(c).edit { remove("missed_calls"); remove("missed_msgs"); remove("missed_other"); remove("missed_apps"); remove("missed_keys") }

    enum class Kind { CALL, MESSAGE, OTHER }

    /** Pure, unit tested. */
    fun classify(category: String?, pkg: String): Kind = when {
        category == Notification.CATEGORY_CALL || category == Notification.CATEGORY_MISSED_CALL -> Kind.CALL
        category == Notification.CATEGORY_MESSAGE || pkg in MESSENGERS -> Kind.MESSAGE
        else -> Kind.OTHER
    }

    private val MESSENGERS = setOf(
        "com.whatsapp", "com.whatsapp.w4b", "com.facebook.orca", "org.telegram.messenger", "com.viber.voip",
        "com.imo.android.imoim", "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.instagram.android",
    )

    fun record(c: Context, key: String, category: String?, pkg: String) {
        val keys = sp(c).getStringSet("missed_keys", emptySet())!!
        if (key in keys) return
        val k = classify(category, pkg)
        val apps = runCatching { JSONObject(sp(c).getString("missed_apps", "{}")!!) }.getOrDefault(JSONObject())
        apps.put(pkg, apps.optInt(pkg) + 1)
        sp(c).edit {
            putStringSet("missed_keys", (keys.toList().takeLast(300) + key).toSet())
            putString("missed_apps", apps.toString())
            when (k) {
                Kind.CALL -> putInt("missed_calls", sp(c).getInt("missed_calls", 0) + 1)
                Kind.MESSAGE -> putInt("missed_msgs", sp(c).getInt("missed_msgs", 0) + 1)
                Kind.OTHER -> putInt("missed_other", sp(c).getInt("missed_other", 0) + 1)
            }
        }
    }

    /** Quiet time ended: show the summary (if anything came in) and start fresh. */
    fun flush(c: Context) {
        val t = tally(c)
        if (settings(c).summary && t.total > 0) com.emtiaj.dndscheduler.notify.Notifier.missedSummary(c, t)
        reset(c)
    }
}

/**
 * Counts notifications that arrive while the phone is quiet, so the user gets one calm
 * summary afterwards. Only counts (and app names) are kept, never message text.
 */
class QuietListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = applicationContext
        if (!SmartAuto.settings(app).summary) return
        if (Prefs.get(app).lastActiveKey.isEmpty()) return
        if (sbn.packageName == packageName || sbn.packageName == "android" || sbn.packageName == "com.android.systemui") return
        val n = sbn.notification
        if (sbn.isOngoing || (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val ranking = Ranking()
        if (currentRanking?.getRanking(sbn.key, ranking) == true && ranking.importance <= android.app.NotificationManager.IMPORTANCE_LOW) return
        SmartAuto.record(app, sbn.key + ":" + sbn.postTime, n.category, sbn.packageName)
    }
}
