package com.emtiaj.dndscheduler.engine

import android.content.Context
import androidx.core.content.edit
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.emtiaj.dndscheduler.data.DndDatabase
import android.app.PendingIntent
import android.os.Build
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.SleepSegmentRequest
import java.time.Instant
import java.time.ZoneId

/**
 * 5.0 sleep from a watch.
 *
 *  - Any watch whose app saves sleep to Health Connect (Mi Fitness for Xiaomi, Zepp for Amazfit,
 *    Samsung Health, Fitbit, Pixel Watch…): the app reads the last two weeks of nights and keeps
 *    the Sleep schedule matched to when you really fall asleep and wake up.
 *  - Live, with no watch app: the phone's own sleep detection (Google Play services) reports
 *    every 10 minutes how likely it is that you're asleep. Two sure readings in a row at night
 *    and the phone goes quiet; a clearly awake reading brings the sound back.
 */
object WatchSleep {
    private const val FILE = "v50_auto"
    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    val PERMISSIONS = setOf(HealthPermission.getReadPermission(SleepSessionRecord::class))

    data class Pattern(val startMinute: Int, val endMinute: Int, val nights: Int)

    fun available(c: Context) = HealthConnectClient.getSdkStatus(c) == HealthConnectClient.SDK_AVAILABLE

    suspend fun granted(c: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(c).permissionController.getGrantedPermissions().containsAll(PERMISSIONS)
    }.getOrDefault(false)

    fun autoMatch(c: Context) = sp(c).getBoolean("sleep_match", false)
    fun setAutoMatch(c: Context, v: Boolean) = sp(c).edit { putBoolean("sleep_match", v) }

    /** Last two weeks of nights from Health Connect, as (fell asleep, woke up). */
    suspend fun nights(c: Context, now: Instant = Instant.now()): List<Pair<Instant, Instant>> = runCatching {
        HealthConnectClient.getOrCreate(c).readRecords(
            ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(now.minusSeconds(15 * 86_400L), now))
        ).records.map { it.startTime to it.endTime }
    }.getOrDefault(emptyList())

    /**
     * The usual bedtime and wake-up, from nights of 3 hours or more, rounded to 15 minutes.
     * Bedtimes are measured from noon so 11 pm and 1 am average correctly. Pure, unit tested.
     */
    fun pattern(nights: List<Pair<Instant, Instant>>, zone: ZoneId): Pattern? {
        val real = nights.filter { java.time.Duration.between(it.first, it.second).toMinutes() in 180..14 * 60 }
        if (real.size < 3) return null
        fun fromNoon(t: Instant) = t.atZone(zone).let { ((it.hour * 60 + it.minute) - 720 + 1440) % 1440 }
        val starts = real.map { fromNoon(it.first) }.sorted()
        val ends = real.map { fromNoon(it.second) }.sorted()
        fun back(m: Int) = (((m + 720) % 1440) + 7) / 15 * 15 % 1440
        return Pattern(back(starts[starts.size / 2]), back(ends[ends.size / 2]), real.size)
    }

    /** The schedule the app treats as "Sleep": the first one with the moon icon. */
    suspend fun sleepScheduleId(c: Context): Long? =
        DndDatabase.get(c).dndDao().getAll().firstOrNull { !it.isDeleted && it.icon == "moon" }?.id

    /** Moves the Sleep schedule to the watch's pattern, or makes one. Returns true if anything changed. */
    suspend fun applyPattern(c: Context, p: Pattern, newName: String): Boolean {
        val dao = DndDatabase.get(c).dndDao()
        val s = dao.getAll().firstOrNull { !it.isDeleted && it.icon == "moon" }
        val changed = if (s == null) {
            dao.insert(com.emtiaj.dndscheduler.model.DndSchedule(name = newName, startHour = p.startMinute / 60, startMinute = p.startMinute % 60,
                endHour = p.endMinute / 60, endMinute = p.endMinute % 60, icon = "moon", color = 1))
            true
        } else if (s.startMinuteOfDay != p.startMinute || s.endMinuteOfDay != p.endMinute) {
            dao.update(s.copy(startHour = p.startMinute / 60, startMinute = p.startMinute % 60, endHour = p.endMinute / 60, endMinute = p.endMinute % 60))
            true
        } else false
        if (changed) FocusEngine.reconcileAsync(c, "schedule")
        return changed
    }

    /** Daily, when "keep it matched" is on. */
    suspend fun autoUpdate(c: Context, name: String) {
        if (!autoMatch(c) || !available(c) || !granted(c)) return
        val last = sp(c).getLong("sleep_checked", 0)
        if (System.currentTimeMillis() - last < 20 * 3_600_000L) return
        sp(c).edit { putLong("sleep_checked", System.currentTimeMillis()) }
        pattern(nights(c), ZoneId.systemDefault())?.let { applyPattern(c, it, name) }
    }

    // ---- live, from the phone's own sleep detection ----

    const val MAX_HOURS = 14L
    /** Confidence (0 to 100) that counts as asleep, and as awake again. */
    const val SURE_ASLEEP = 85
    const val SURE_AWAKE = 30

    fun asleepSince(c: Context): Instant? = sp(c).getLong("asleep_since", 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
    fun setAsleep(c: Context, since: Instant?) = sp(c).edit { if (since == null) remove("asleep_since") else putLong("asleep_since", since.toEpochMilli()) }
    fun liveEnabled(c: Context) = sp(c).getBoolean("sleep_live2", false)
    fun setLiveEnabled(c: Context, v: Boolean) = sp(c).edit { putBoolean("sleep_live2", v) }

    /** Only between 8 pm and 6 am, so a nap on the sofa at noon doesn't silence the day. */
    fun isNight(t: Instant, zone: ZoneId = ZoneId.systemDefault()) = t.atZone(zone).hour.let { it >= 20 || it < 6 }

    /**
     * One reading from the sleep detector. Returns true when it changed anything.
     * Asleep needs two sure readings in a row (about 20 minutes) at night; awake needs one clear one.
     */
    fun onReading(c: Context, confidence: Int, now: Instant, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (!liveEnabled(c)) return false
        val sure = sp(c).getInt("sure_count", 0)
        return if (asleepSince(c) == null) {
            if (confidence >= SURE_ASLEEP && isNight(now, zone)) {
                if (sure + 1 >= 2) { sp(c).edit { putInt("sure_count", 0) }; setAsleep(c, now); true }
                else { sp(c).edit { putInt("sure_count", sure + 1) }; false }
            } else { if (sure != 0) sp(c).edit { putInt("sure_count", 0) }; false }
        } else if (confidence <= SURE_AWAKE) { setAsleep(c, null); true } else false
    }

    private fun intent(c: Context) = PendingIntent.getBroadcast(
        c, 51, android.content.Intent(c, com.emtiaj.dndscheduler.receiver.SleepReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
    )

    /** Starts or stops the sleep readings to match the switch and the permission (checked first). */
    @android.annotation.SuppressLint("MissingPermission")
    fun syncLive(c: Context) {
        val app = c.applicationContext
        val client = ActivityRecognition.getClient(app)
        if (!liveEnabled(app) || !SmartAuto.hasActivityPermission(app)) {
            runCatching { client.removeSleepSegmentUpdates(intent(app)) }
            if (asleepSince(app) != null) setAsleep(app, null)
            return
        }
        runCatching {
            client.requestSleepSegmentUpdates(intent(app), SleepSegmentRequest(SleepSegmentRequest.CLASSIFY_EVENTS_ONLY))
        }
    }

    /** Pure, unit tested. */
    fun liveWindow(enabled: Boolean, since: Instant?, now: Instant, label: String): QuietWindow? {
        if (!enabled || since == null) return null
        val end = since.plusSeconds(MAX_HOURS * 3600)
        if (!end.isAfter(now)) return null
        return QuietWindow(since, end, com.emtiaj.dndscheduler.model.FocusMode.PRIORITY, QuietSource.SLEEP_TRACK, label, icon = "moon", color = 1)
    }
}
