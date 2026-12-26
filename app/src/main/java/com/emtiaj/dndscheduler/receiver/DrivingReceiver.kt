package com.emtiaj.dndscheduler.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.SmartAuto
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import java.time.Instant

/** 5.0: started or stopped driving, as Google Play services saw it. */
class DrivingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!ActivityTransitionResult.hasResult(intent)) return
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val app = context.applicationContext
        val last = result.transitionEvents.lastOrNull { it.activityType == DetectedActivity.IN_VEHICLE } ?: return
        when (last.transitionType) {
            ActivityTransition.ACTIVITY_TRANSITION_ENTER -> if (SmartAuto.drivingSince(app) == null) SmartAuto.setDriving(app, Instant.now())
            ActivityTransition.ACTIVITY_TRANSITION_EXIT -> SmartAuto.setDriving(app, null)
        }
        val pending = goAsync()
        FocusEngine.reconcileAsync(app, "driving") { pending.finish() }
    }

    companion object { const val ACTION = "com.emtiaj.dndscheduler.action.DRIVING" }
}
