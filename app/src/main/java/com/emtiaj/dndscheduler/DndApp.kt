package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.notify.Notifier

class DndApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Keep the last crash on the phone so the next open can offer to send it (no server).
        com.emtiaj.dndscheduler.engine.CrashLog.install(this)
        Notifier.createChannels(this)
        // While the app process is alive, notice when DND is changed from Quick Settings
        // so widgets and the "you turned it off" logic react straight away.
        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    FocusEngine.reconcileAsync(context, "filter-changed")
                }
            },
            IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        FocusEngine.reconcileAsync(this, "app-start")
    }
}
