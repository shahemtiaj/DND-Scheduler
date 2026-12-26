package com.emtiaj.dndscheduler.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Alarm target. The class name is the same as v1.0, so any alarm the old
 * version left behind also lands here and simply triggers a fresh check.
 */
class DndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val kind = intent.getStringExtra(EXTRA_KIND) ?: "alarm"
        FocusEngine.reconcileAsync(context, kind) { pending.finish() }
    }

    companion object {
        const val ACTION_TICK = "com.emtiaj.dndscheduler.action.TICK"
        const val EXTRA_KIND = "kind"
    }
}

/** Re-arms everything after reboot, app update, clock or time-zone changes. Name kept from v1.0. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reason = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON" -> "boot"
            Intent.ACTION_MY_PACKAGE_REPLACED -> "updated"
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> "time-change"
            else -> intent.action ?: "system"
        }
        val pending = goAsync()
        FocusEngine.reconcileAsync(context, reason) {
            if (intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
                // 4.2: offer prayer times for the new place.
                CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                    try {
                        com.emtiaj.dndscheduler.engine.Travel.suggestion(context.applicationContext)
                            ?.let { com.emtiaj.dndscheduler.notify.Notifier.travel(context.applicationContext, it) }
                    } finally { pending.finish() }
                }
            } else pending.finish()
        }
    }
}

/** Buttons on the Quick Focus notification. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                if (intent.action == ACTION_LIVE_TICK) {
                    com.emtiaj.dndscheduler.notify.Notifier.refreshLive(app)
                    return@launch
                }
                when (intent.action) {
                    ACTION_TRAVEL_SWITCH -> {
                        com.emtiaj.dndscheduler.engine.Travel.suggestion(app)?.let { com.emtiaj.dndscheduler.engine.Travel.switchTo(app, it) }
                        com.emtiaj.dndscheduler.notify.Notifier.cancel(app, com.emtiaj.dndscheduler.notify.Notifier.ID_TRAVEL)
                    }
                    ACTION_TRAVEL_KEEP -> {
                        com.emtiaj.dndscheduler.engine.Travel.dismiss(app)
                        com.emtiaj.dndscheduler.notify.Notifier.cancel(app, com.emtiaj.dndscheduler.notify.Notifier.ID_TRAVEL)
                    }
                    ACTION_PRAYED, ACTION_MISSED -> {
                        val day = java.time.LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DAY, 0))
                        val p = com.emtiaj.dndscheduler.engine.Prayer.valueOf(intent.getStringExtra(EXTRA_PRAYER) ?: "FAJR")
                        com.emtiaj.dndscheduler.engine.PrayerTracker.set(app, day, p,
                            if (intent.action == ACTION_PRAYED) com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED
                            else com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED)
                        com.emtiaj.dndscheduler.notify.Notifier.cancel(app, com.emtiaj.dndscheduler.notify.Notifier.ID_CHECKIN)
                        com.emtiaj.dndscheduler.engine.Milestones.check(app)
                        com.emtiaj.dndscheduler.widget.WidgetSync.updateAll(app)
                    }
                    ACTION_END -> FocusActions.endNow(app)
                    ACTION_EXTEND -> FocusActions.extendQuick(app, 15)
                    ACTION_PLUS_TEN -> FocusActions.extendCurrent(app, 10)
                    ACTION_TIMER_STOP -> FocusActions.stopTimer(app)
                    ACTION_SKIP_WINDOW -> FocusActions.skipUpcoming(app, intent.getLongExtra(EXTRA_AT, 0))
                    ACTION_START_EARLY -> FocusActions.startEarly(app, intent.getLongExtra(EXTRA_AT, 0))
                }
                if (intent.action != ACTION_PLUS_TEN) androidx.core.app.NotificationManagerCompat.from(app).cancel(12)
            } finally { pending.finish() }
        }
    }

    companion object {
        const val ACTION_END = "com.emtiaj.dndscheduler.action.END"
        const val ACTION_EXTEND = "com.emtiaj.dndscheduler.action.EXTEND"
        const val ACTION_TIMER_STOP = "com.emtiaj.dndscheduler.action.TIMER_STOP"
        const val ACTION_TRAVEL_SWITCH = "com.emtiaj.dndscheduler.action.TRAVEL_SWITCH"
        const val ACTION_TRAVEL_KEEP = "com.emtiaj.dndscheduler.action.TRAVEL_KEEP"
        const val ACTION_PRAYED = "com.emtiaj.dndscheduler.action.PRAYED"
        const val ACTION_MISSED = "com.emtiaj.dndscheduler.action.MISSED"
        const val EXTRA_DAY = "day"
        const val EXTRA_PRAYER = "prayer"
        const val ACTION_SKIP_WINDOW = "com.emtiaj.dndscheduler.action.SKIP_WINDOW"
        const val ACTION_START_EARLY = "com.emtiaj.dndscheduler.action.START_EARLY"
        const val ACTION_LIVE_TICK = "com.emtiaj.dndscheduler.action.LIVE_TICK"
        const val ACTION_PLUS_TEN = "com.emtiaj.dndscheduler.action.PLUS_TEN"
        const val EXTRA_AT = "at"
    }
}
