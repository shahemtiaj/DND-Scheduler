package com.emtiaj.dndscheduler.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.emtiaj.dndscheduler.engine.AsrMethod
import com.emtiaj.dndscheduler.engine.CalcMethod
import com.emtiaj.dndscheduler.engine.City
import com.emtiaj.dndscheduler.engine.FocusTimer
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.QuickFocus
import com.emtiaj.dndscheduler.engine.RamadanMode
import com.emtiaj.dndscheduler.model.FocusMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val masterEnabled: Boolean = true,
    val onboardingDone: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val haptics: Boolean = true,
    val notifyTransitions: Boolean = true,
    val quickDefaultMode: FocusMode = FocusMode.PRIORITY,
    val tileMinutes: Int = 60,
    val prayer: PrayerConfig = PrayerConfig(),
    val quick: QuickFocus? = null,
    /** Last "What's new" version the user has seen (0 = none yet). */
    val seenVersion: Int = 0,
    val tutorialDone: Boolean = false,
    val charging: ChargingSleep = ChargingSleep(),
    val calendar: CalendarQuiet = CalendarQuiet(),
    val timerDefaults: TimerDefaults = TimerDefaults(),
    val timer: FocusTimer? = null,
    /** Vacation pause: schedules stay off until this moment (epoch ms, 0 = not paused). */
    val vacationUntil: Long = 0,
    val vacationKeepPrayer: Boolean = true,
    val windDown: WindDown = WindDown(),
    /** Starts and ends use clock-style alarms, which Android never postpones (4.0). */
    val preciseTiming: Boolean = true,
    /** Who may still reach you while one of the app's modes runs (Android 10+). */
    val people: PeopleRules = PeopleRules(),
    /** Grey screen, dim wallpaper, dark theme while quiet (Android 15+). */
    val calm: CalmScreen = CalmScreen(),
    /** A Friday notification with the week's numbers. */
    val weeklySummary: Boolean = true,
    /** The user said autostart and "lock in recent apps" are done (phones that stop apps). */
    val autostartDone: Boolean = false,
    val recentsLockDone: Boolean = false,
)

/**
 * Who can reach you while the app keeps the phone quiet in "Priority only".
 * [custom] false = follow the phone's own Do Not Disturb settings (the 3.0 behaviour).
 * Senders: 0 anyone, 1 contacts, 2 starred, 3 nobody.
 */
data class PeopleRules(
    val custom: Boolean = false,
    val calls: Int = 2,
    val messages: Int = 2,
    val repeatCallers: Boolean = true,
    /** 0 all conversations, 1 important (priority) conversations, 2 none. */
    val conversations: Int = 1,
    val alarms: Boolean = true,
    val media: Boolean = false,
)

/** Android 15+ "device effects" while a mode runs, and which kinds of quiet use them. */
data class CalmScreen(
    val grayscale: Boolean = false,
    val dimWallpaper: Boolean = false,
    val darkTheme: Boolean = false,
    val onPrayer: Boolean = true,
    val onSleep: Boolean = true,
    val onFocus: Boolean = false,
) {
    val any: Boolean get() = grayscale || dimWallpaper || darkTheme
}

/** At night, plugging the phone in starts sleep mode until [endMinute]. */
data class ChargingSleep(
    val enabled: Boolean = false,
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 7 * 60,
    val mode: FocusMode = FocusMode.PRIORITY,
)

/** Goes quiet during calendar events. */
data class CalendarQuiet(
    val enabled: Boolean = false,
    val busyOnly: Boolean = true,
    val mode: FocusMode = FocusMode.PRIORITY,
)

data class TimerDefaults(val workMinutes: Int = 25, val breakMinutes: Int = 5, val rounds: Int = 4)

/** A nudge before bedtime. [scheduleId] 0 = the first schedule that looks like sleep. */
data class WindDown(val enabled: Boolean = true, val scheduleId: Long = 0, val minutes: Int = 30)

/**
 * Small settings store on top of SharedPreferences ("dnd_prefs", same file as v1.0).
 * Exposes everything as one StateFlow so Compose and widgets stay in sync.
 */
class Prefs private constructor(context: Context) {
    private val sp: SharedPreferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    init { migrate() }
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> _settings.value = read() }

    init { sp.registerOnSharedPreferenceChangeListener(listener) }

    /**
     * Always read straight from SharedPreferences.
     *
     * v2 returned the cached flow value here. That cache is refreshed by a listener
     * that Android runs on the main thread a moment *after* a background write, so
     * the engine (which runs in the background) often saw the old value: tapping a
     * Quick Focus tile saved it, but the engine still thought it was off and never
     * switched DND on. Reading the preferences directly is always up to date.
     */
    val current: AppSettings get() = read()

    /** Pushes a change to the UI straight away instead of waiting for the listener. */
    private inline fun write(commit: Boolean = false, block: SharedPreferences.Editor.() -> Unit) {
        sp.edit(commit = commit, action = block)
        _settings.value = read()
    }

    private fun read(): AppSettings = AppSettings(
        masterEnabled = sp.getBoolean(K_MASTER, true),
        onboardingDone = sp.getBoolean(K_ONBOARDING, false),
        themeMode = ThemeMode.entries.getOrElse(sp.getInt(K_THEME, 0)) { ThemeMode.SYSTEM },
        dynamicColor = sp.getBoolean(K_DYNAMIC, false),
        haptics = sp.getBoolean(K_HAPTICS, true),
        notifyTransitions = sp.getBoolean(K_NOTIFY, true),
        quickDefaultMode = FocusMode.fromId(sp.getInt(K_QUICK_DEFAULT_MODE, 1)),
        tileMinutes = sp.getInt(K_TILE_MINUTES, 60),
        prayer = readPrayer(),
        quick = if (sp.getBoolean(K_Q_ACTIVE, false)) QuickFocus(
            startedAt = Instant.ofEpochMilli(sp.getLong(K_Q_START, 0)),
            until = sp.getLong(K_Q_UNTIL, 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli),
            mode = FocusMode.fromId(sp.getInt(K_Q_MODE, 1)),
            atMosque = sp.getBoolean(K_Q_MOSQUE, false),
        ) else null,
        seenVersion = sp.getInt(K_SEEN_VERSION, 0),
        tutorialDone = sp.getBoolean(K_TUTORIAL, false),
        charging = ChargingSleep(
            enabled = sp.getBoolean(K_CH_ENABLED, false),
            startMinute = sp.getInt(K_CH_START, 22 * 60),
            endMinute = sp.getInt(K_CH_END, 7 * 60),
            mode = FocusMode.fromId(sp.getInt(K_CH_MODE, 1)),
        ),
        calendar = CalendarQuiet(
            enabled = sp.getBoolean(K_CAL_ENABLED, false),
            busyOnly = sp.getBoolean(K_CAL_BUSY, true),
            mode = FocusMode.fromId(sp.getInt(K_CAL_MODE, 1)),
        ),
        timerDefaults = TimerDefaults(
            workMinutes = sp.getInt(K_TM_WORK, 25),
            breakMinutes = sp.getInt(K_TM_BREAK, 5),
            rounds = sp.getInt(K_TM_ROUNDS, 4),
        ),
        timer = sp.getLong(K_TM_START, 0).takeIf { it > 0 }?.let {
            FocusTimer(
                startedAt = Instant.ofEpochMilli(it),
                workMinutes = sp.getInt(K_TM_RUN_WORK, 25),
                breakMinutes = sp.getInt(K_TM_RUN_BREAK, 5),
                rounds = sp.getInt(K_TM_RUN_ROUNDS, 4),
                mode = FocusMode.fromId(sp.getInt(K_TM_RUN_MODE, 1)),
            )
        },
        vacationUntil = sp.getLong(K_VAC_UNTIL, 0),
        vacationKeepPrayer = sp.getBoolean(K_VAC_PRAYER, true),
        windDown = WindDown(
            enabled = sp.getBoolean(K_WD_ENABLED, true),
            scheduleId = sp.getLong(K_WD_SCHEDULE, 0),
            minutes = sp.getInt(K_WD_MINUTES, 30),
        ),
        preciseTiming = sp.getBoolean(K_PRECISE, true),
        people = PeopleRules(
            custom = sp.getBoolean(K_PP_CUSTOM, false),
            calls = sp.getInt(K_PP_CALLS, 2),
            messages = sp.getInt(K_PP_MESSAGES, 2),
            repeatCallers = sp.getBoolean(K_PP_REPEAT, true),
            conversations = sp.getInt(K_PP_CONVO, 1),
            alarms = sp.getBoolean(K_PP_ALARMS, true),
            media = sp.getBoolean(K_PP_MEDIA, false),
        ),
        calm = CalmScreen(
            grayscale = sp.getBoolean(K_CS_GRAY, false),
            dimWallpaper = sp.getBoolean(K_CS_DIM, false),
            darkTheme = sp.getBoolean(K_CS_DARK, false),
            onPrayer = sp.getBoolean(K_CS_PRAYER, true),
            onSleep = sp.getBoolean(K_CS_SLEEP, true),
            onFocus = sp.getBoolean(K_CS_FOCUS, false),
        ),
        weeklySummary = sp.getBoolean(K_WEEKLY, true),
        autostartDone = sp.getBoolean(K_AUTOSTART_DONE, false),
        recentsLockDone = sp.getBoolean(K_RECENTS_DONE, false),
    )

    private fun readPrayer(): PrayerConfig {
        val cityId = sp.getString(K_PR_CITY, "dhaka") ?: "dhaka"
        val custom = if (cityId.startsWith(City.CUSTOM_PREFIX) && sp.contains(K_PL_LAT)) City(
            id = cityId,
            name = sp.getString(K_PL_NAME, "") ?: "",
            nameBn = sp.getString(K_PL_NAME_BN, "") ?: "",
            country = sp.getString(K_PL_COUNTRY, "") ?: "",
            lat = sp.getFloat(K_PL_LAT, 0f).toDouble(),
            lng = sp.getFloat(K_PL_LNG, 0f).toDouble(),
            zone = sp.getString(K_PL_ZONE, "UTC") ?: "UTC",
        ) else null
        return PrayerConfig(
            enabled = sp.getBoolean(K_PR_ENABLED, false),
            cityId = if (cityId.startsWith(City.CUSTOM_PREFIX) && custom == null) "dhaka" else cityId,
            customPlace = custom,
            methodAuto = sp.getBoolean(K_PR_METHOD_AUTO, true),
            method = CalcMethod.entries.getOrElse(sp.getInt(K_PR_METHOD, CalcMethod.IFB.ordinal)) { CalcMethod.IFB },
            asrAuto = sp.getBoolean(K_PR_ASR_AUTO, true),
            asr = AsrMethod.entries.getOrElse(sp.getInt(K_PR_ASR, 1)) { AsrMethod.HANAFI },
            delayMinutes = sp.getInt(K_PR_DELAY, 0),
            durationMinutes = sp.getInt(K_PR_DURATION, 30),
            jumuahMinutes = sp.getInt(K_PR_JUMUAH, 60),
            enabledPrayers = (sp.getString(K_PR_SET, null) ?: "0,1,2,3,4").split(',')
                .mapNotNull { it.toIntOrNull()?.let { i -> Prayer.entries.getOrNull(i) } }.toSet(),
            mode = FocusMode.fromId(sp.getInt(K_PR_MODE, 1)),
            hijriOffset = sp.getInt(K_PR_HIJRI, 0),
            ramadan = RamadanMode.entries.getOrElse(sp.getInt(K_PR_RAMADAN, 0)) { RamadanMode.AUTO },
            taraweehMinutes = sp.getInt(K_PR_TARAWEEH, 60),
            tahajjud = sp.getBoolean(K_PR_TAHAJJUD, false),
            tahajjudMinutes = sp.getInt(K_PR_TAHAJJUD_LEN, 30),
            tahajjudBeforeFajr = sp.getInt(K_PR_TAHAJJUD_BEFORE, 30),
            eid = sp.getBoolean(K_PR_EID, true),
            eidTime = sp.getInt(K_PR_EID_TIME, 8 * 60),
            eidMinutes = sp.getInt(K_PR_EID_LEN, 60),
            headsUp = sp.getBoolean(K_PR_HEADSUP, true),
            // Not chosen yet: Bangladesh defaults to mosque (jamaat) times, which is how people
            // there actually pray; elsewhere it starts at adhan.
            timing = if (!sp.contains(K_PR_TIMING)) {
                if ((custom?.country ?: com.emtiaj.dndscheduler.engine.Cities.byId(cityId).country).equals("BD", true))
                    com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT else com.emtiaj.dndscheduler.engine.PrayerTiming.ADHAN
            } else com.emtiaj.dndscheduler.engine.PrayerTiming.entries.getOrElse(sp.getInt(K_PR_TIMING, 0)) { com.emtiaj.dndscheduler.engine.PrayerTiming.ADHAN },
            jamaat = Prayer.entries.mapNotNull { p ->
                com.emtiaj.dndscheduler.engine.JamaatRule.decode(sp.getString(K_PR_JAMAAT + p.ordinal, null))?.let { p to it }
            }.toMap(),
            jumuahTime = sp.getInt(K_PR_JUMUAH_TIME, 13 * 60 + 30),
            beforeMinutes = sp.getInt(K_PR_BEFORE, 15),
            afterMinutes = sp.getInt(K_PR_AFTER, 15),
            jumuahBeforeMinutes = sp.getInt(K_PR_JUMUAH_BEFORE, 30),
            seasons = com.emtiaj.dndscheduler.engine.Seasons(
                summer = readSet(K_SS_SUMMER),
                summerStart = sp.getInt(K_SS_SUMMER_START, 401),
                winterStart = sp.getInt(K_SS_WINTER_START, 1001),
                ramadan = readSet(K_SS_RAMADAN),
            ),
        )
    }

    /** A saved timetable: "F360,F810,F960,A5,F1140|810", or null. */
    private fun readSet(key: String): com.emtiaj.dndscheduler.engine.SeasonSet? =
        com.emtiaj.dndscheduler.engine.MosqueCode.decodeSet(sp.getString(key, null))

    /**
     * One-time move from v2 settings. v2 users who never touched the prayer
     * timing get the new default (quiet from adhan for 30 minutes), and anyone
     * still on the old default method gets the country's own method.
     */
    private fun migrate() {
        if (!sp.getBoolean(K_V3_MIGRATED, false)) sp.edit(commit = true) {
            val delay = sp.getInt(K_PR_DELAY, 10)
            val dur = sp.getInt(K_PR_DURATION, 20)
            if (delay == 10 && dur == 20) { putInt(K_PR_DELAY, 0); putInt(K_PR_DURATION, 30) }
            if (!sp.contains(K_PR_METHOD_AUTO)) {
                val chosen = sp.contains(K_PR_METHOD) && sp.getInt(K_PR_METHOD, 0) != 0
                putBoolean(K_PR_METHOD_AUTO, !chosen)
                putBoolean(K_PR_ASR_AUTO, !sp.contains(K_PR_ASR))
            }
            putBoolean(K_V3_MIGRATED, true)
        }
        // Once: everyone in Bangladesh starts on the Islamic Foundation timetable with
        // Hanafi Asr (v2 could have saved Shafi'i or Karachi). Later choices are kept.
        if (!sp.getBoolean(K_BD_DEFAULTS, false)) {
            val city = sp.getString(K_PR_CITY, "dhaka") ?: "dhaka"
            val country = if (city.startsWith(City.CUSTOM_PREFIX)) sp.getString(K_PL_COUNTRY, null)
                else com.emtiaj.dndscheduler.engine.Cities.byId(city).country
            sp.edit(commit = true) {
                if (country.equals("BD", true)) { putBoolean(K_PR_METHOD_AUTO, true); putBoolean(K_PR_ASR_AUTO, true) }
                putBoolean(K_BD_DEFAULTS, true)
            }
        }
    }

    fun setMaster(v: Boolean) = write { putBoolean(K_MASTER, v) }
    fun setOnboardingDone() = write { putBoolean(K_ONBOARDING, true) }
    fun setTheme(v: ThemeMode) = write { putInt(K_THEME, v.ordinal) }
    fun setDynamic(v: Boolean) = write { putBoolean(K_DYNAMIC, v) }
    fun setHaptics(v: Boolean) = write { putBoolean(K_HAPTICS, v) }
    fun setNotify(v: Boolean) = write { putBoolean(K_NOTIFY, v) }
    fun setQuickDefaultMode(v: FocusMode) = write { putInt(K_QUICK_DEFAULT_MODE, v.id) }
    fun setTileMinutes(v: Int) = write { putInt(K_TILE_MINUTES, v) }
    fun setSeenVersion(v: Int) = write { putInt(K_SEEN_VERSION, v) }

    fun setPrayer(c: PrayerConfig) = write {
        putBoolean(K_PR_ENABLED, c.enabled)
        putString(K_PR_CITY, c.cityId)
        c.customPlace?.takeIf { it.id == c.cityId }?.let { p ->
            putString(K_PL_NAME, p.name); putString(K_PL_NAME_BN, p.nameBn); putString(K_PL_COUNTRY, p.country)
            putFloat(K_PL_LAT, p.lat.toFloat()); putFloat(K_PL_LNG, p.lng.toFloat()); putString(K_PL_ZONE, p.zone)
        }
        putBoolean(K_PR_METHOD_AUTO, c.methodAuto)
        putInt(K_PR_METHOD, c.method.ordinal)
        putBoolean(K_PR_ASR_AUTO, c.asrAuto)
        putInt(K_PR_ASR, c.asr.ordinal)
        putInt(K_PR_DELAY, c.delayMinutes)
        putInt(K_PR_DURATION, c.durationMinutes)
        putInt(K_PR_JUMUAH, c.jumuahMinutes)
        putString(K_PR_SET, c.enabledPrayers.map { it.ordinal }.sorted().joinToString(","))
        putInt(K_PR_MODE, c.mode.id)
        putInt(K_PR_HIJRI, c.hijriOffset)
        putInt(K_PR_RAMADAN, c.ramadan.ordinal)
        putInt(K_PR_TARAWEEH, c.taraweehMinutes)
        putBoolean(K_PR_TAHAJJUD, c.tahajjud); putInt(K_PR_TAHAJJUD_LEN, c.tahajjudMinutes); putInt(K_PR_TAHAJJUD_BEFORE, c.tahajjudBeforeFajr)
        putBoolean(K_PR_EID, c.eid); putInt(K_PR_EID_TIME, c.eidTime); putInt(K_PR_EID_LEN, c.eidMinutes)
        putBoolean(K_PR_HEADSUP, c.headsUp)
        putInt(K_PR_TIMING, c.timing.ordinal)
        Prayer.entries.forEach { p ->
            val r = c.jamaat[p]
            if (r == null) remove(K_PR_JAMAAT + p.ordinal) else putString(K_PR_JAMAAT + p.ordinal, r.encode())
        }
        putInt(K_PR_JUMUAH_TIME, c.jumuahTime)
        putInt(K_PR_BEFORE, c.beforeMinutes)
        putInt(K_PR_AFTER, c.afterMinutes)
        putInt(K_PR_JUMUAH_BEFORE, c.jumuahBeforeMinutes)
        c.seasons.summer.let { if (it == null) remove(K_SS_SUMMER) else putString(K_SS_SUMMER, com.emtiaj.dndscheduler.engine.MosqueCode.encodeSet(it)) }
        c.seasons.ramadan.let { if (it == null) remove(K_SS_RAMADAN) else putString(K_SS_RAMADAN, com.emtiaj.dndscheduler.engine.MosqueCode.encodeSet(it)) }
        putInt(K_SS_SUMMER_START, c.seasons.summerStart)
        putInt(K_SS_WINTER_START, c.seasons.winterStart)
    }

    fun setTutorialDone(v: Boolean = true) = write { putBoolean(K_TUTORIAL, v) }
    fun setCharging(c: ChargingSleep) = write {
        putBoolean(K_CH_ENABLED, c.enabled); putInt(K_CH_START, c.startMinute); putInt(K_CH_END, c.endMinute); putInt(K_CH_MODE, c.mode.id)
    }
    fun setCalendar(c: CalendarQuiet) = write {
        putBoolean(K_CAL_ENABLED, c.enabled); putBoolean(K_CAL_BUSY, c.busyOnly); putInt(K_CAL_MODE, c.mode.id)
    }
    fun setTimerDefaults(t: TimerDefaults) = write {
        putInt(K_TM_WORK, t.workMinutes); putInt(K_TM_BREAK, t.breakMinutes); putInt(K_TM_ROUNDS, t.rounds)
    }
    fun setTimer(t: FocusTimer?) = write(commit = true) {
        if (t == null) putLong(K_TM_START, 0) else {
            putLong(K_TM_START, t.startedAt.toEpochMilli()); putInt(K_TM_RUN_WORK, t.workMinutes)
            putInt(K_TM_RUN_BREAK, t.breakMinutes); putInt(K_TM_RUN_ROUNDS, t.rounds); putInt(K_TM_RUN_MODE, t.mode.id)
        }
    }
    fun setVacation(until: Long, keepPrayer: Boolean) = write(commit = true) {
        putLong(K_VAC_UNTIL, until); putBoolean(K_VAC_PRAYER, keepPrayer)
    }
    fun setWindDown(w: WindDown) = write {
        putBoolean(K_WD_ENABLED, w.enabled); putLong(K_WD_SCHEDULE, w.scheduleId); putInt(K_WD_MINUTES, w.minutes)
    }

    fun setPreciseTiming(v: Boolean) = write { putBoolean(K_PRECISE, v) }
    fun setPeople(p: PeopleRules) = write {
        putBoolean(K_PP_CUSTOM, p.custom); putInt(K_PP_CALLS, p.calls); putInt(K_PP_MESSAGES, p.messages)
        putBoolean(K_PP_REPEAT, p.repeatCallers); putInt(K_PP_CONVO, p.conversations)
        putBoolean(K_PP_ALARMS, p.alarms); putBoolean(K_PP_MEDIA, p.media)
    }
    fun setCalm(c: CalmScreen) = write {
        putBoolean(K_CS_GRAY, c.grayscale); putBoolean(K_CS_DIM, c.dimWallpaper); putBoolean(K_CS_DARK, c.darkTheme)
        putBoolean(K_CS_PRAYER, c.onPrayer); putBoolean(K_CS_SLEEP, c.onSleep); putBoolean(K_CS_FOCUS, c.onFocus)
    }
    fun setWeeklySummary(v: Boolean) = write { putBoolean(K_WEEKLY, v) }
    fun setAutostartDone(v: Boolean) = write { putBoolean(K_AUTOSTART_DONE, v) }
    fun setRecentsLockDone(v: Boolean) = write { putBoolean(K_RECENTS_DONE, v) }

    /** Everything a backup needs, as plain key/value pairs (engine bookkeeping left out). */
    fun exportAll(): Map<String, Any?> = sp.all.filterKeys { k -> k !in RUNTIME_KEYS }

    fun importAll(values: Map<String, Any?>) = write(commit = true) {
        values.forEach { (k, v) ->
            if (k in RUNTIME_KEYS) return@forEach
            when (v) {
                is Boolean -> putBoolean(k, v)
                is Int -> putInt(k, v)
                is Long -> putLong(k, v)
                is Float -> putFloat(k, v)
                is String -> putString(k, v)
            }
        }
    }

    fun setQuick(q: QuickFocus?) = write(commit = true) {
        if (q == null) {
            putBoolean(K_Q_ACTIVE, false)
        } else {
            putBoolean(K_Q_ACTIVE, true)
            putLong(K_Q_START, q.startedAt.toEpochMilli())
            putLong(K_Q_UNTIL, q.until?.toEpochMilli() ?: 0L)
            putInt(K_Q_MODE, q.mode.id)
            putBoolean(K_Q_MOSQUE, q.atMosque)
        }
    }

    // ---- engine bookkeeping (not part of AppSettings) ----
    var managedFilter: Int
        get() = sp.getInt(K_MANAGED_FILTER, 0)
        set(v) = sp.edit(commit = true) { putInt(K_MANAGED_FILTER, v) }
    var sessionStart: Long
        get() = sp.getLong(K_SESSION_START, 0)
        set(v) = sp.edit(commit = true) { putLong(K_SESSION_START, v) }
    var sessionLabel: String
        get() = sp.getString(K_SESSION_LABEL, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_SESSION_LABEL, v) }
    var sessionKind: Int
        get() = sp.getInt(K_SESSION_KIND, 0)
        set(v) = sp.edit(commit = true) { putInt(K_SESSION_KIND, v) }
    var overrideUntil: Long
        get() = sp.getLong(K_OVERRIDE_UNTIL, 0)
        set(v) = sp.edit(commit = true) { putLong(K_OVERRIDE_UNTIL, v) }
    /** Charging sleep: when the current charging session ends (epoch ms, 0 = none). */
    /** The "set your mosque's times" tip was shown after turning on Salah Silence. */
    var salahTipShown: Boolean
        get() = sp.getBoolean(K_SALAH_TIP, false)
        set(v) = sp.edit { putBoolean(K_SALAH_TIP, v) }

    /** When the permission sheet was last closed (epoch ms). */
    var lastPermissionAsk: Long
        get() = sp.getLong(K_PERM_ASK, 0)
        set(v) = sp.edit { putLong(K_PERM_ASK, v) }
    var chargingFrom: Long
        get() = sp.getLong(K_CH_FROM, 0)
        set(v) = sp.edit(commit = true) { putLong(K_CH_FROM, v) }
    var chargingUntil: Long
        get() = sp.getLong(K_CH_UNTIL, 0)
        set(v) = sp.edit(commit = true) { putLong(K_CH_UNTIL, v) }
    /** Last reminder (heads-up / wind-down) shown, so it never fires twice. */
    var lastReminderKey: String
        get() = sp.getString(K_REMINDER_KEY, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_REMINDER_KEY, v) }
    /** The schedule or prayer window shown as a live card: "label|startMs|untilMs" (until 0 = no end). */
    var liveCard: String
        get() = sp.getString(K_LIVE_CARD, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_LIVE_CARD, v) }
    var lastActiveKey: String
        get() = sp.getString(K_LAST_ACTIVE_KEY, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_LAST_ACTIVE_KEY, v) }

    // ---- 4.0 engine bookkeeping ----
    /** The app's own DND mode that is switched on right now ("PRAYER:1"), "" = none. */
    var activeRule: String
        get() = sp.getString(K_ACTIVE_RULE, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_ACTIVE_RULE, v) }
    /** A quiet session the app started is still running (used for live stats). */
    val sessionActive: Boolean get() = (activeRule.isNotEmpty() || managedFilter != 0) && sessionStart > 0
    /** When the next planned change is (epoch ms), so a clock alarm can be put back after peeking. */
    var nextChangeAt: Long
        get() = sp.getLong(K_NEXT_CHANGE, 0)
        set(v) = sp.edit(commit = true) { putLong(K_NEXT_CHANGE, v) }
    /**
     * The phone did not react to the app's own DND mode, so the classic switch is used.
     * Stores the app version that found it, so an update tries the modes again.
     */
    var modesBrokenOnVersion: Int
        get() = sp.getInt(K_MODES_BROKEN, 0)
        set(v) = sp.edit(commit = true) { putInt(K_MODES_BROKEN, v) }
    /** A mode the user switched off in the phone's settings: "label" ("" = fine). */
    var modeDisabledLabel: String
        get() = sp.getString(K_MODE_DISABLED, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_MODE_DISABLED, v) }
    /** Key of the window where DND was already on when it started, so it is logged once. */
    var externalNoteKey: String
        get() = sp.getString(K_EXTERNAL_NOTE, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_EXTERNAL_NOTE, v) }
    /** When the one-minute check is due (epoch ms, 0 = none). */
    var verifyAt: Long
        get() = sp.getLong(K_VERIFY_AT, 0)
        set(v) = sp.edit(commit = true) { putLong(K_VERIFY_AT, v) }
    /** Extra minutes added to running windows ("+10 min"): "key=minutes;key=minutes". */
    var extensions: String
        get() = sp.getString(K_EXTENSIONS, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_EXTENSIONS, v) }
    /** App version that last removed leftover DND modes. */
    var leftoversCleanedOn: Int
        get() = sp.getInt(K_LEFTOVERS, 0)
        set(v) = sp.edit(commit = true) { putInt(K_LEFTOVERS, v) }
    /** When "Finish phone setup" on the home screen was put off (epoch ms). */
    var setupNudgeDismissed: Long
        get() = sp.getLong(K_SETUP_NUDGE, 0)
        set(v) = sp.edit { putLong(K_SETUP_NUDGE, v) }
    /** When the "silence ran late" card was last dismissed (epoch ms). */
    /** 4.2: the last prayer check-in shown, so it is asked once. */
    var lastCheckInKey: String
        get() = sp.getString("v42_last_checkin", "") ?: ""
        set(v) = sp.edit { putString("v42_last_checkin", v) }
    var lateNudgeDismissed: Long
        get() = sp.getLong(K_LATE_NUDGE, 0)
        set(v) = sp.edit { putLong(K_LATE_NUDGE, v) }
    /** Last Friday summary sent (epoch day). */
    var lastWeeklyDay: Long
        get() = sp.getLong(K_WEEKLY_DAY, 0)
        set(v) = sp.edit(commit = true) { putLong(K_WEEKLY_DAY, v) }

    companion object {
        const val FILE = "dnd_prefs"
        private const val K_MASTER = "v2_master_enabled"
        private const val K_ONBOARDING = "v2_onboarding_done"
        private const val K_THEME = "v2_theme"
        private const val K_DYNAMIC = "v2_dynamic_color"
        private const val K_HAPTICS = "v2_haptics"
        private const val K_NOTIFY = "v2_notify_transitions"
        private const val K_QUICK_DEFAULT_MODE = "v2_quick_default_mode"
        private const val K_TILE_MINUTES = "v2_tile_minutes"
        private const val K_PR_ENABLED = "v2_prayer_enabled"
        private const val K_PR_CITY = "v2_prayer_city"
        private const val K_PR_METHOD = "v2_prayer_method"
        private const val K_PR_ASR = "v2_prayer_asr"
        private const val K_PR_DELAY = "v2_prayer_delay"
        private const val K_PR_DURATION = "v2_prayer_duration"
        private const val K_PR_JUMUAH = "v2_prayer_jumuah"
        private const val K_PR_SET = "v2_prayer_set"
        private const val K_PR_MODE = "v2_prayer_mode"
        private const val K_Q_ACTIVE = "v2_quick_active"
        private const val K_Q_START = "v2_quick_start"
        private const val K_Q_UNTIL = "v2_quick_until"
        private const val K_Q_MODE = "v2_quick_mode"
        private const val K_MANAGED_FILTER = "v2_managed_filter"
        private const val K_SESSION_START = "v2_session_start"
        private const val K_SESSION_LABEL = "v2_session_label"
        private const val K_SESSION_KIND = "v2_session_kind"
        private const val K_OVERRIDE_UNTIL = "v2_override_until"
        private const val K_LAST_ACTIVE_KEY = "v2_last_active_key"
        private const val K_SEEN_VERSION = "v3_seen_version"
        private const val K_V3_MIGRATED = "v3_migrated"
        private const val K_TUTORIAL = "v3_tutorial_done"
        private const val K_PR_METHOD_AUTO = "v3_prayer_method_auto"
        private const val K_PR_ASR_AUTO = "v3_prayer_asr_auto"
        private const val K_PR_HIJRI = "v3_prayer_hijri_offset"
        private const val K_PR_RAMADAN = "v3_prayer_ramadan"
        private const val K_PR_TARAWEEH = "v3_prayer_taraweeh"
        private const val K_Q_MOSQUE = "v42_quick_mosque"
        private const val K_PR_TAHAJJUD = "v42_prayer_tahajjud"
        private const val K_PR_TAHAJJUD_LEN = "v42_prayer_tahajjud_len"
        private const val K_PR_TAHAJJUD_BEFORE = "v42_prayer_tahajjud_before"
        private const val K_PR_EID = "v42_prayer_eid"
        private const val K_PR_EID_TIME = "v42_prayer_eid_time"
        private const val K_PR_EID_LEN = "v42_prayer_eid_len"
        private const val K_PR_HEADSUP = "v3_prayer_headsup"
        private const val K_PR_TIMING = "v3_prayer_timing"
        private const val K_PR_JAMAAT = "v3_prayer_jamaat_"
        private const val K_PR_JUMUAH_TIME = "v3_prayer_jumuah_time"
        private const val K_PR_BEFORE = "v3_prayer_before"
        private const val K_PR_AFTER = "v3_prayer_after"
        private const val K_PR_JUMUAH_BEFORE = "v3_prayer_jumuah_before"
        private const val K_PL_NAME = "v3_place_name"
        private const val K_PL_NAME_BN = "v3_place_name_bn"
        private const val K_PL_COUNTRY = "v3_place_country"
        private const val K_PL_LAT = "v3_place_lat"
        private const val K_PL_LNG = "v3_place_lng"
        private const val K_PL_ZONE = "v3_place_zone"
        private const val K_CH_ENABLED = "v3_charging_enabled"
        private const val K_CH_START = "v3_charging_start"
        private const val K_CH_END = "v3_charging_end"
        private const val K_CH_MODE = "v3_charging_mode"
        private const val K_CH_UNTIL = "v3_charging_until"
        private const val K_CH_FROM = "v3_charging_from"
        private const val K_PERM_ASK = "v3_perm_ask"
        private const val K_BD_DEFAULTS = "v3_bd_defaults"
        private const val K_SALAH_TIP = "v3_salah_tip"
        private const val K_LIVE_CARD = "v3_live_card"
        private const val K_CAL_ENABLED = "v3_calendar_enabled"
        private const val K_CAL_BUSY = "v3_calendar_busy_only"
        private const val K_CAL_MODE = "v3_calendar_mode"
        private const val K_TM_WORK = "v3_timer_work"
        private const val K_TM_BREAK = "v3_timer_break"
        private const val K_TM_ROUNDS = "v3_timer_rounds"
        private const val K_TM_START = "v3_timer_run_start"
        private const val K_TM_RUN_WORK = "v3_timer_run_work"
        private const val K_TM_RUN_BREAK = "v3_timer_run_break"
        private const val K_TM_RUN_ROUNDS = "v3_timer_run_rounds"
        private const val K_TM_RUN_MODE = "v3_timer_run_mode"
        private const val K_VAC_UNTIL = "v3_vacation_until"
        private const val K_VAC_PRAYER = "v3_vacation_keep_prayer"
        private const val K_WD_ENABLED = "v3_winddown_enabled"
        private const val K_WD_SCHEDULE = "v3_winddown_schedule"
        private const val K_WD_MINUTES = "v3_winddown_minutes"
        private const val K_REMINDER_KEY = "v3_last_reminder"
        private const val K_PRECISE = "v4_precise_timing"
        private const val K_PP_CUSTOM = "v4_people_custom"
        private const val K_PP_CALLS = "v4_people_calls"
        private const val K_PP_MESSAGES = "v4_people_messages"
        private const val K_PP_REPEAT = "v4_people_repeat"
        private const val K_PP_CONVO = "v4_people_conversations"
        private const val K_PP_ALARMS = "v4_people_alarms"
        private const val K_PP_MEDIA = "v4_people_media"
        private const val K_CS_GRAY = "v4_calm_gray"
        private const val K_CS_DIM = "v4_calm_dim"
        private const val K_CS_DARK = "v4_calm_dark"
        private const val K_CS_PRAYER = "v4_calm_prayer"
        private const val K_CS_SLEEP = "v4_calm_sleep"
        private const val K_CS_FOCUS = "v4_calm_focus"
        private const val K_WEEKLY = "v4_weekly_summary"
        private const val K_AUTOSTART_DONE = "v4_autostart_done"
        private const val K_RECENTS_DONE = "v4_recents_done"
        private const val K_ACTIVE_RULE = "v4_active_rule"
        private const val K_NEXT_CHANGE = "v4_next_change"
        private const val K_MODES_BROKEN = "v4_modes_broken"
        private const val K_MODE_DISABLED = "v4_mode_disabled"
        private const val K_EXTERNAL_NOTE = "v4_external_note"
        private const val K_VERIFY_AT = "v4_verify_at"
        private const val K_EXTENSIONS = "v4_extensions"
        private const val K_WEEKLY_DAY = "v4_weekly_day"
        private const val K_LATE_NUDGE = "late_nudge_dismissed"
        private const val K_SETUP_NUDGE = "v4_setup_nudge"
        private const val K_LEFTOVERS = "v4_leftovers_cleaned"
        private const val K_SS_SUMMER = "v4_season_summer"
        private const val K_SS_RAMADAN = "v4_season_ramadan"
        private const val K_SS_SUMMER_START = "v4_season_summer_start"
        private const val K_SS_WINTER_START = "v4_season_winter_start"

        /** Live engine state that must never be restored from a backup. */
        private val RUNTIME_KEYS = setOf(
            K_MANAGED_FILTER, K_SESSION_START, K_SESSION_LABEL, K_SESSION_KIND, K_OVERRIDE_UNTIL,
            K_LAST_ACTIVE_KEY, K_Q_ACTIVE, K_Q_START, K_Q_UNTIL, K_Q_MODE, K_CH_UNTIL, K_CH_FROM, K_REMINDER_KEY, K_PERM_ASK, K_LIVE_CARD, K_BD_DEFAULTS, K_SALAH_TIP,
            K_TM_START, K_TM_RUN_WORK, K_TM_RUN_BREAK, K_TM_RUN_ROUNDS, K_TM_RUN_MODE, K_V3_MIGRATED,
            K_ONBOARDING, K_TUTORIAL, K_SEEN_VERSION,
            K_ACTIVE_RULE, K_NEXT_CHANGE, K_MODES_BROKEN, K_MODE_DISABLED, K_EXTERNAL_NOTE, K_VERIFY_AT,
            K_EXTENSIONS, K_WEEKLY_DAY, K_SETUP_NUDGE, K_LATE_NUDGE, K_LEFTOVERS, K_AUTOSTART_DONE, K_RECENTS_DONE,
        )

        @Volatile private var instance: Prefs? = null

        /** Tests only: each Robolectric test gets a new app, so forget the old one. */
        @androidx.annotation.VisibleForTesting
        fun resetForTests() { instance = null }
        fun get(context: Context): Prefs = instance ?: synchronized(this) {
            instance ?: Prefs(context).also { instance = it }
        }
    }
}
