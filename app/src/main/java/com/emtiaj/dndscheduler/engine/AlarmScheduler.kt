package com.emtiaj.dndscheduler.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.getSystemService
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.emtiaj.dndscheduler.receiver.DndReceiver
import java.time.Instant
import java.util.concurrent.TimeUnit

/** Wakes the engine at the next planned change, with a WorkManager safety net. */
object AlarmScheduler {
    private const val REQUEST_CODE = 4100

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DndReceiver::class.java).setAction(DndReceiver.ACTION_TICK)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun scheduleAt(context: Context, at: Instant?) {
        val am = context.getSystemService<AlarmManager>() ?: return
        val pi = pendingIntent(context)
        if (at == null) { am.cancel(pi); return }
        val t = at.toEpochMilli().coerceAtLeast(System.currentTimeMillis() + 1000)
        try {
            if (DndController.canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
            } else {
                // Without exact-alarm access Android may delay this by a few minutes.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
            }
        } catch (e: SecurityException) {
            Log.w("AlarmScheduler", "Exact alarm refused, using inexact", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        }
    }

    fun ensureSafetyNet(context: Context) {
        val req = PeriodicWorkRequestBuilder<SafetyWorker>(15, TimeUnit.MINUTES).build()
        try {
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("focus-safety-net", ExistingPeriodicWorkPolicy.KEEP, req)
        } catch (e: IllegalStateException) {
            // WorkManager not ready (only happens in tests or a broken install); alarms still run.
            Log.w("AlarmScheduler", "Safety net not scheduled", e)
        }
    }
}
