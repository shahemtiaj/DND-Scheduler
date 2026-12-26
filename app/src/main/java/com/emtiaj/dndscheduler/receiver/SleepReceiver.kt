package com.emtiaj.dndscheduler.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.WatchSleep
import com.google.android.gms.location.SleepClassifyEvent
import java.time.Instant

/** Readings from the phone's sleep detection (about every 10 minutes). */
class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!SleepClassifyEvent.hasEvents(intent)) return
        val app = context.applicationContext
        val latest = SleepClassifyEvent.extractEvents(intent).maxByOrNull { it.timestampMillis } ?: return
        if (WatchSleep.onReading(app, latest.confidence, Instant.ofEpochMilli(latest.timestampMillis))) {
            FocusEngine.reconcileAsync(app, "sleep-detect")
        }
    }
}
