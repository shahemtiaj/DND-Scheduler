package com.emtiaj.dndscheduler.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.health.services.client.HealthServices
import androidx.health.services.client.PassiveListenerService
import androidx.health.services.client.data.PassiveListenerConfig
import androidx.health.services.client.data.UserActivityInfo
import androidx.health.services.client.data.UserActivityState
import com.google.android.gms.wearable.Wearable

/** Talks to the phone: "asleep" or "awake" on one path the phone app listens to. */
object Sleep {
    const val PATH = "/dnd-scheduler/sleep"
    private const val FILE = "sleep"

    fun enabled(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("on", false)
    fun lastState(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("last", "") ?: ""

    fun register(c: Context, on: Boolean) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("on", on).apply()
        val client = HealthServices.getClient(c).passiveMonitoringClient
        if (on) {
            val config = PassiveListenerConfig.builder().setShouldUserActivityInfoBeRequested(true).build()
            client.setPassiveListenerServiceAsync(SleepListenerService::class.java, config)
        } else {
            client.clearPassiveListenerServiceAsync()
            send(c, "awake")
        }
    }

    fun send(c: Context, state: String) {
        val app = c.applicationContext
        if (state == lastState(app)) return
        app.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("last", state).apply()
        Wearable.getNodeClient(app).connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach { Wearable.getMessageClient(app).sendMessage(it.id, PATH, state.toByteArray()) }
        }
    }
}

/** Health Services calls this when the user's state changes (asleep, passive, active, exercise). */
class SleepListenerService : PassiveListenerService() {
    override fun onUserActivityInfoReceived(info: UserActivityInfo) {
        if (!Sleep.enabled(this)) return
        Sleep.send(this, if (info.userActivityState == UserActivityState.USER_ACTIVITY_ASLEEP) "asleep" else "awake")
    }
}

/** Health Services forgets the registration after a reboot or an update; put it back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (Sleep.enabled(context)) runCatching { Sleep.register(context, true) }
    }
}
