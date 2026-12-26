package com.emtiaj.dndscheduler.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.MosquePlaces
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import java.time.Instant

/** 5.0: arrived at or left a saved mosque. */
class GeofenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return
        val app = context.applicationContext
        val ids = event.triggeringGeofences?.map { it.requestId }.orEmpty()
        when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> ids.firstOrNull()?.let {
                if (MosquePlaces.presence(app)?.mosqueId != it) MosquePlaces.setPresence(app, MosquePlaces.Presence(it, Instant.now()))
            }
            Geofence.GEOFENCE_TRANSITION_EXIT -> if (MosquePlaces.presence(app)?.mosqueId in ids) MosquePlaces.setPresence(app, null)
            else -> return
        }
        val pending = goAsync()
        FocusEngine.reconcileAsync(app, "mosque-place") { pending.finish() }
    }

    companion object { const val ACTION = "com.emtiaj.dndscheduler.action.GEOFENCE" }
}
