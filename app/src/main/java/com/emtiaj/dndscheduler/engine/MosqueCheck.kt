package com.emtiaj.dndscheduler.engine

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * 5.0.2: the backup for mosque geofences. Some phones (many Xiaomi, Oppo and Vivo models, or any
 * phone with Google Location Accuracy turned off) deliver geofence events late or not at all.
 * So while auto-silence is on, the app also looks at the phone's location now and then:
 *  - every 15 minutes (WorkManager), with a battery-friendly reading;
 *  - a precise (GPS) reading only when the phone is within 1.5 km of a saved mosque;
 *  - every 5 minutes while at a mosque, to notice leaving;
 *  - right away when a prayer's quiet time begins, and when the user taps "Check now".
 * Readings are compared with the saved mosques on the phone and never leave it.
 */
object MosqueCheck {
    const val WORK = "mosque-check"
    private const val NOW = "mosque-check-now"
    private const val FOLLOW = "mosque-check-follow"
    /** Within this distance of a saved mosque a precise reading is worth its battery. */
    private const val NEAR_M = 1_500.0

    fun wanted(c: Context): Boolean =
        MosquePlaces.settings(c).enabled && MosquePlaces.mosques(c).isNotEmpty() && MosquePlaces.ready(c)

    fun schedule(c: Context) {
        val wm = WorkManager.getInstance(c.applicationContext)
        if (wanted(c)) {
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<Worker>(15, TimeUnit.MINUTES).build())
        } else {
            wm.cancelUniqueWork(WORK); wm.cancelUniqueWork(FOLLOW); wm.cancelUniqueWork(NOW)
        }
    }

    /** A check as soon as possible (a prayer is starting, or the user asked). */
    fun runNow(c: Context) {
        if (!wanted(c)) return
        runCatching {
            WorkManager.getInstance(c.applicationContext)
                .enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<Worker>().build())
        }
    }

    private fun follow(c: Context) = runCatching {
        WorkManager.getInstance(c.applicationContext).enqueueUniqueWork(
            FOLLOW, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<Worker>().setInitialDelay(5, TimeUnit.MINUTES).build(),
        )
    }

    /** The result of one check, for the "Check now" button. */
    enum class Outcome { ARRIVED, LEFT, STILL_HERE, NOT_NEAR, NO_LOCATION, OFF }

    suspend fun check(c: Context, now: Instant = Instant.now()): Outcome {
        val app = c.applicationContext
        if (!wanted(app)) return Outcome.OFF
        val list = MosquePlaces.mosques(app)
        val atMosque = MosquePlaces.presence(app) != null
        // A cheap reading first; a precise one if it puts the phone near a mosque (or it's at one).
        var loc = LocationHelper.freshLocation(app, 2 * 60_000L, highAccuracy = false)
        val near = loc?.let { l -> list.minOfOrNull { MosqueDirectory.metres(l.latitude, l.longitude, it.lat, it.lng) } }
        if (atMosque || near == null || near < NEAR_M || (loc?.accuracy ?: 999f) > 150f) {
            LocationHelper.freshLocation(app, 60_000L, highAccuracy = true)?.let { loc = it }
        }
        val l = loc ?: return Outcome.NO_LOCATION
        val change = MosquePlaces.evaluate(app, l.latitude, l.longitude, if (l.hasAccuracy()) l.accuracy else 100f, now)
        if (change != null) FocusEngine.reconcile(app, "mosque-place")
        val here = MosquePlaces.presence(app) != null
        if (here) follow(app)
        return when {
            change == "arrived" -> Outcome.ARRIVED
            change == "left" -> Outcome.LEFT
            here -> Outcome.STILL_HERE
            else -> Outcome.NOT_NEAR
        }
    }

    class Worker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
        override suspend fun doWork(): androidx.work.ListenableWorker.Result {
            runCatching { check(applicationContext) }
            return androidx.work.ListenableWorker.Result.success()
        }
    }
}
