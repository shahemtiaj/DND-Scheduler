package com.emtiaj.dndscheduler.engine

import android.content.Context
import android.provider.CalendarContract
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.emtiaj.dndscheduler.data.Prefs
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Jobs that wait for something other than a time:
 * - charging at night (WorkManager runs it as soon as the phone is plugged in),
 * - calendar changes (re-plans when an event is added or moved).
 * Android no longer lets apps listen for "power connected" in the background,
 * so a charging constraint is the battery-friendly way to do it.
 */
object BackgroundJobs {
    private const val CHARGING = "charging-sleep"
    private const val CALENDAR = "calendar-watch"

    fun sync(context: Context, prefs: Prefs, replace: Boolean = false) {
        val wm = try { WorkManager.getInstance(context) } catch (e: IllegalStateException) {
            Log.w("BackgroundJobs", "WorkManager not ready", e); return
        }
        val s = prefs.current
        if (s.charging.enabled && s.masterEnabled && kotlin.math.abs(prefs.chargingUntil) <= System.currentTimeMillis()) {
            val now = zoneNow(Instant.now())
            val delay = if (ChargingSource.inWindow(s.charging, now)) Duration.ZERO
            else Duration.between(now, ChargingSource.startAfter(s.charging, now))
            val req = OneTimeWorkRequestBuilder<ChargingWorker>()
                .setConstraints(Constraints.Builder().setRequiresCharging(true).build())
                .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
                .build()
            wm.enqueueUniqueWork(CHARGING, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, req)
        } else if (!s.charging.enabled) {
            wm.cancelUniqueWork(CHARGING)
        }

        if (s.calendar.enabled && CalendarSource.hasPermission(context)) {
            val req = OneTimeWorkRequestBuilder<CalendarWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .addContentUriTrigger(CalendarContract.Events.CONTENT_URI, true)
                        .setTriggerContentUpdateDelay(5, TimeUnit.SECONDS)
                        .build()
                ).build()
            wm.enqueueUniqueWork(CALENDAR, ExistingWorkPolicy.KEEP, req)
        } else {
            wm.cancelUniqueWork(CALENDAR)
        }
    }
}

class ChargingWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val started = FocusActions.startChargingSleep(applicationContext)
        // Outside the window (or already running): just re-plan; sync() queues the next night.
        if (!started) FocusEngine.reconcile(applicationContext, "charging-check")
        return Result.success()
    }
}

class CalendarWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        FocusEngine.reconcile(applicationContext, "calendar-changed")
        return Result.success()
    }
}
