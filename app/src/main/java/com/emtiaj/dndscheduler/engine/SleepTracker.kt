package com.emtiaj.dndscheduler.engine

import android.content.Context
import androidx.core.content.edit
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * The sleep tracker: keeps the last two weeks of nights from any watch, checks Health Connect
 * every 30 minutes (in the background where Health Connect allows it, and whenever the app
 * opens), learns the usual hours and moves the Sleep schedule when asked.
 *
 * Works the same for every brand: it reads whatever sleep Health Connect holds, prefers the
 * app of the watch you picked, and drops copies of the same night written by a second app
 * (for example Mi Fitness and Google Fit both saving it).
 */
object SleepTracker {
    private fun sp(c: Context) = c.getSharedPreferences("v50_sleep", Context.MODE_PRIVATE)

    const val WORK = "sleep-tracker"
    const val KEEP_DAYS = 14L
    /** Nights needed before the usual hours are trusted. */
    const val NIGHTS_TO_LEARN = 3

    /** Asks for background reads too, where this Health Connect has them. */
    fun permissions(c: Context): Set<String> =
        if (backgroundSupported(c)) WatchSleep.PERMISSIONS + HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND else WatchSleep.PERMISSIONS

    fun backgroundSupported(c: Context): Boolean = runCatching {
        WatchSleep.available(c) && HealthConnectClient.getOrCreate(c).features
            .getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
    }.getOrDefault(false)

    suspend fun backgroundGranted(c: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(c).permissionController.getGrantedPermissions()
            .contains(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND)
    }.getOrDefault(false)

    // ---- stored nights ----

    fun saved(c: Context): List<WatchSleep.Night> = runCatching {
        val a = JSONArray(sp(c).getString("nights", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            WatchSleep.Night(Instant.ofEpochMilli(it.getLong("s")), Instant.ofEpochMilli(it.getLong("e")), it.getString("a"))
        }
    }.getOrDefault(emptyList())

    private fun save(c: Context, nights: List<WatchSleep.Night>) {
        val a = JSONArray()
        nights.forEach { a.put(JSONObject().put("s", it.start.toEpochMilli()).put("e", it.end.toEpochMilli()).put("a", it.fromApp)) }
        sp(c).edit { putString("nights", a.toString()) }
    }

    fun lastChecked(c: Context): Instant? = sp(c).getLong("checked", 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
    fun lastError(c: Context): String? = sp(c).getString("error", null)
    fun morningSummary(c: Context) = sp(c).getBoolean("morning", false)
    fun setMorningSummary(c: Context, on: Boolean) = sp(c).edit { putBoolean("morning", on) }

    /**
     * Which nights to trust, from everything Health Connect holds. Pure, unit tested.
     *  - Nights of 2 to 16 hours only (no naps, no forgotten-watch days).
     *  - If the chosen watch's app wrote any, only those.
     *  - When two apps saved the same night (they overlap), keep the longer one.
     */
    fun pick(all: List<WatchSleep.Night>, preferredApps: List<String>): List<WatchSleep.Night> {
        val real = all.filter { Duration.between(it.start, it.end).toMinutes() in 120..16 * 60 }
        val mine = real.filter { it.fromApp in preferredApps }
        val use = if (mine.isNotEmpty()) mine else real
        val out = mutableListOf<WatchSleep.Night>()
        for (n in use.sortedByDescending { Duration.between(it.start, it.end) }) {
            if (out.none { it.start.isBefore(n.end) && n.start.isBefore(it.end) }) out += n
        }
        return out.sortedBy { it.start }
    }

    fun preferredApps(c: Context): List<String> = WatchSleep.watch(c)?.let { listOfNotNull(it.app) + it.alsoApps } ?: emptyList()

    data class Result(val nights: List<WatchSleep.Night>, val newNight: WatchSleep.Night?, val error: String?)

    /** Reads Health Connect now. Safe to call from the screen or the worker. */
    suspend fun refresh(c: Context, now: Instant = Instant.now()): Result {
        if (!WatchSleep.available(c) || !WatchSleep.granted(c)) return Result(saved(c), null, "no-access")
        val report = WatchSleep.diagnose(c, now)
        sp(c).edit { putLong("checked", now.toEpochMilli()); if (report.error != null) putString("error", report.error) else remove("error") }
        if (report.error != null) return Result(saved(c), null, report.error)
        val picked = pick(report.nights, preferredApps(c)).filter { it.end.isAfter(now.minus(Duration.ofDays(KEEP_DAYS))) }
        val before = saved(c).maxOfOrNull { it.end }
        save(c, picked)
        val newest = picked.maxByOrNull { it.end }
        val isNew = newest != null && (before == null || newest.end.isAfter(before))
        WatchSleep.pattern(picked.map { it.start to it.end }, ZoneId.systemDefault())?.let { p ->
            WatchSleep.saveUsual(c, p)
            if (isNew && WatchSleep.autoMatch(c)) runCatching { WatchSleep.applyPattern(c, p, c.getString(com.emtiaj.dndscheduler.R.string.sleep_default_name)) }
        }
        if (isNew && newest != null && morningSummary(c) && newest.end.isAfter(now.minus(Duration.ofHours(12)))) {
            runCatching { com.emtiaj.dndscheduler.notify.Notifier.sleepSummary(c, newest) }
        }
        return Result(picked, if (isNew) newest else null, null)
    }

    /** Every 30 minutes; Android may stretch it while the phone sleeps. */
    fun schedule(c: Context) = runCatching {
        val wm = WorkManager.getInstance(c.applicationContext)
        if (WatchSleep.watch(c)?.readsHealthConnect == true) {
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<Worker>(30, TimeUnit.MINUTES).build())
        } else wm.cancelUniqueWork(WORK)
        Unit
    }

    class Worker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
        override suspend fun doWork(): androidx.work.ListenableWorker.Result {
            runCatching { refresh(applicationContext) }
            return androidx.work.ListenableWorker.Result.success()
        }
    }
}
