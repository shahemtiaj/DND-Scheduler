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
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import java.time.Instant
import java.time.ZoneId

/**
 * 5.0 sleep from a watch.
 *
 *  - Any watch whose app saves sleep to Health Connect (Mi Fitness for Xiaomi, Zepp for Amazfit,
 *    Samsung Health, Fitbit, Pixel Watch…): the app reads the last two weeks of nights and keeps
 *    the Sleep schedule matched to when you really fall asleep and wake up.
 *  - Live:
 *     - Wear OS watches run the DND Scheduler watch app, which says "asleep" the moment the
 *       watch notices and "awake" when you get up.
 *     - Every other watch (Xiaomi and Redmi, Amazfit, Huawei, Garmin…) only shares a night after
 *       you wake, so the phone's own sleep detection does the live part. It learns your usual
 *       hours from the watch's nights, so it trusts a reading sooner near your bedtime and is
 *       stricter outside it.
 */
object WatchSleep {
    private const val FILE = "v50_auto"
    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    val PERMISSIONS = setOf(HealthPermission.getReadPermission(SleepSessionRecord::class))

    data class Pattern(val startMinute: Int, val endMinute: Int, val nights: Int)

    // ---- which watch ----

    /** How a brand's sleep reaches the phone. */
    enum class Link { WATCH_APP, HEALTH_CONNECT, MAYBE_HEALTH_CONNECT, NONE }

    /** The watches people pick from, each with the app that saves its sleep. */
    enum class Watch(val id: String, val app: String?, val link: Link, val alsoApps: List<String> = emptyList()) {
        // Mi Fitness; "com.mi.health" is the older Mi Health / Xiaomi Wear name on some phones.
        XIAOMI("xiaomi", "com.xiaomi.wearable", Link.HEALTH_CONNECT, listOf("com.mi.health")),
        WEAR_OS("wearos", "com.google.android.wearable.app", Link.WATCH_APP),
        SAMSUNG("samsung", "com.sec.android.app.shealth", Link.HEALTH_CONNECT),
        AMAZFIT("amazfit", "com.huami.watch.hmwatchmanager", Link.HEALTH_CONNECT),
        FITBIT("fitbit", "com.fitbit.FitbitMobile", Link.HEALTH_CONNECT),
        GARMIN("garmin", "com.garmin.android.apps.connectmobile", Link.MAYBE_HEALTH_CONNECT),
        HUAWEI("huawei", "com.huawei.health", Link.NONE),
        OTHER("other", null, Link.MAYBE_HEALTH_CONNECT),
        NONE("none", null, Link.NONE);
        val readsHealthConnect get() = link == Link.HEALTH_CONNECT || link == Link.MAYBE_HEALTH_CONNECT || this == WEAR_OS
    }

    /** A sleep app's name, even when Android hides the app from us. */
    fun appName(c: Context, pkg: String): String = KNOWN_APPS[pkg] ?: runCatching {
        val pm = c.packageManager; pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })

    private val KNOWN_APPS = mapOf(
        "com.xiaomi.wearable" to "Mi Fitness", "com.mi.health" to "Mi Fitness",
        "com.sec.android.app.shealth" to "Samsung Health", "com.huami.watch.hmwatchmanager" to "Zepp",
        "com.xiaomi.hm.health" to "Zepp Life", "com.fitbit.FitbitMobile" to "Fitbit",
        "com.garmin.android.apps.connectmobile" to "Garmin Connect", "com.google.android.apps.fitness" to "Google Fit",
        "com.google.android.apps.healthdata" to "Health Connect", "com.huawei.health" to "Huawei Health",
        "com.ouraring.oura" to "Oura", "com.withings.wiscale2" to "Withings", "com.whoop.android" to "WHOOP",
        "com.coros.coros" to "COROS", "com.polar.polarflow" to "Polar Flow", "com.oneplus.health.international" to "OHealth",
        "com.heytap.health.international" to "OHealth", "com.realme.link" to "realme Link", "com.zepp.life" to "Zepp Life",
    )

    fun watch(c: Context): Watch? = sp(c).getString("watch_brand", null)?.let { id -> Watch.entries.firstOrNull { it.id == id } }
    fun setWatch(c: Context, w: Watch) = sp(c).edit { putString("watch_brand", w.id) }

    /** The usual hours learned from the watch, kept so the live detector can use them offline. */
    fun usual(c: Context): Pattern? = sp(c).getInt("usual_start", -1).takeIf { it >= 0 }?.let { Pattern(it, sp(c).getInt("usual_end", 0), sp(c).getInt("usual_nights", 0)) }
    fun saveUsual(c: Context, p: Pattern) = sp(c).edit { putInt("usual_start", p.startMinute); putInt("usual_end", p.endMinute); putInt("usual_nights", p.nights) }

    /** Last night as the watch shared it, with the app that saved it. */
    data class Night(val start: Instant, val end: Instant, val fromApp: String)

    suspend fun lastNight(c: Context, now: Instant = Instant.now()): Night? =
        diagnose(c, now).nights.filter { it.end.isAfter(now.minusSeconds(36 * 3600L)) && java.time.Duration.between(it.start, it.end).toMinutes() >= 120 }
            .maxByOrNull { it.end }

    /** What Health Connect really holds: every sleep record of the last 30 days and the apps that wrote it. */
    data class Report(val records: Int, val apps: List<String>, val nights: List<Night>, val error: String? = null)

    suspend fun diagnose(c: Context, now: Instant = Instant.now()): Report = runCatching {
        val recs = HealthConnectClient.getOrCreate(c).readRecords(
            ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(now.minusSeconds(30 * 86_400L), now), pageSize = 1000)
        ).records
        val pieces = recs.map { Night(it.startTime, it.endTime, it.metadata.dataOrigin.packageName) }
        Report(recs.size, pieces.map { it.fromApp }.distinct(), merge(pieces))
    }.getOrElse { Report(0, emptyList(), emptyList(), it.javaClass.simpleName) }

    /**
     * Some apps save one night as several short pieces (each stretch of sleep, or each sync).
     * Pieces from the same app less than 45 minutes apart become one night. Pure, unit tested.
     */
    fun merge(pieces: List<Night>): List<Night> = pieces.groupBy { it.fromApp }.values.flatMap { mine ->
        val out = mutableListOf<Night>()
        for (p in mine.sortedBy { it.start }) {
            val last = out.lastOrNull()
            if (last != null && !p.start.isAfter(last.end.plusSeconds(45 * 60))) out[out.size - 1] = last.copy(end = maxOf(last.end, p.end))
            else out += p
        }
        out
    }.sortedBy { it.start }

    fun available(c: Context) = HealthConnectClient.getSdkStatus(c) == HealthConnectClient.SDK_AVAILABLE

    suspend fun granted(c: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(c).permissionController.getGrantedPermissions().containsAll(PERMISSIONS)
    }.getOrDefault(false)

    fun autoMatch(c: Context) = sp(c).getBoolean("sleep_match", false)
    fun setAutoMatch(c: Context, v: Boolean) = sp(c).edit { putBoolean("sleep_match", v) }

    /** Last two weeks of nights from Health Connect, as (fell asleep, woke up). */
    suspend fun nights(c: Context, now: Instant = Instant.now()): List<Pair<Instant, Instant>> =
        diagnose(c, now).nights.filter { it.end.isAfter(now.minusSeconds(15 * 86_400L)) }.map { it.start to it.end }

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
        pattern(nights(c), ZoneId.systemDefault())?.let { saveUsual(c, it); applyPattern(c, it, name) }
    }

    /** Learns the usual hours each day (even without "keep it matched"), for the smart detector. */
    suspend fun learn(c: Context) {
        if (!available(c) || !granted(c)) return
        val last = sp(c).getLong("usual_checked", 0)
        if (System.currentTimeMillis() - last < 20 * 3_600_000L) return
        sp(c).edit { putLong("usual_checked", System.currentTimeMillis()) }
        pattern(nights(c), ZoneId.systemDefault())?.let { saveUsual(c, it) }
    }

    // ---- live ----

    const val PATH = "/dnd-scheduler/sleep"
    const val MAX_HOURS = 14L
    /** Confidence (0 to 100) that counts as asleep near your usual bedtime, elsewhere, and as awake. */
    const val SURE_ASLEEP_USUAL = 75
    const val SURE_ASLEEP = 85
    const val SURE_AWAKE = 30

    fun asleepSince(c: Context): Instant? = sp(c).getLong("asleep_since", 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
    fun setAsleep(c: Context, since: Instant?) = sp(c).edit { if (since == null) remove("asleep_since") else putLong("asleep_since", since.toEpochMilli()) }
    fun liveEnabled(c: Context) = sp(c).getBoolean("sleep_live2", false)
    fun setLiveEnabled(c: Context, v: Boolean) = sp(c).edit { putBoolean("sleep_live2", v) }

    /** With a Wear OS watch the watch app says when you're asleep; otherwise the phone works it out. */
    fun usesPhoneDetection(c: Context) = watch(c) != Watch.WEAR_OS

    /** Only between 8 pm and 6 am, so a nap on the sofa at noon doesn't silence the day. */
    fun isNight(t: Instant, zone: ZoneId = ZoneId.systemDefault()) = t.atZone(zone).hour.let { it >= 20 || it < 6 }

    /** From 90 minutes before your usual bedtime to your usual wake-up. Pure. */
    fun nearUsual(p: Pattern?, t: Instant, zone: ZoneId): Boolean {
        if (p == null) return false
        val m = t.atZone(zone).let { it.hour * 60 + it.minute }
        val from = (p.startMinute - 90 + 1440) % 1440
        val to = p.endMinute
        return if (from <= to) m in from until to else m >= from || m < to
    }

    /**
     * One reading from the phone's sleep detector. Returns true when it changed anything.
     * Asleep needs two sure readings in a row (about 20 minutes): 75% near the bedtime your watch
     * taught it, 85% at other night hours, never in the day. Awake needs one clear reading.
     */
    fun onReading(c: Context, confidence: Int, now: Instant, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (!liveEnabled(c) || !usesPhoneDetection(c)) return false
        val sure = sp(c).getInt("sure_count", 0)
        val usual = nearUsual(usual(c), now, zone)
        val needed = if (usual) SURE_ASLEEP_USUAL else SURE_ASLEEP
        return if (asleepSince(c) == null) {
            if (confidence >= needed && (usual || isNight(now, zone))) {
                if (sure + 1 >= 2) { sp(c).edit { putInt("sure_count", 0) }; setAsleep(c, now); true }
                else { sp(c).edit { putInt("sure_count", sure + 1) }; false }
            } else { if (sure != 0) sp(c).edit { putInt("sure_count", 0) }; false }
        } else if (confidence <= SURE_AWAKE) { setAsleep(c, null); true } else false
    }

    /** "asleep" or "awake" from the Wear OS watch app. Returns true when it changed anything. */
    fun onMessage(c: Context, msg: String, now: Instant): Boolean = when (msg) {
        "asleep" -> if (liveEnabled(c) && asleepSince(c) == null) {
            if (watch(c) == null) setWatch(c, Watch.WEAR_OS)
            setAsleep(c, now); true
        } else false
        "awake" -> if (asleepSince(c) != null) { setAsleep(c, null); true } else false
        else -> false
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
        if (!liveEnabled(app) || !usesPhoneDetection(app) || !SmartAuto.hasActivityPermission(app)) {
            runCatching { client.removeSleepSegmentUpdates(intent(app)) }
            if (!liveEnabled(app) && asleepSince(app) != null) setAsleep(app, null)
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

/** Receives "asleep" / "awake" from the DND Scheduler watch app on a Wear OS watch. */
class WatchSleepService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WatchSleep.PATH) return
        val app = applicationContext
        if (WatchSleep.onMessage(app, String(event.data), Instant.now())) FocusEngine.reconcileAsync(app, "watch-sleep")
    }
}
