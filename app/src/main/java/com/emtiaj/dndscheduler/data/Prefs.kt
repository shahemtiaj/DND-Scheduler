package com.emtiaj.dndscheduler.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.emtiaj.dndscheduler.engine.AsrMethod
import com.emtiaj.dndscheduler.engine.CalcMethod
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.QuickFocus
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
)

/**
 * Small settings store on top of SharedPreferences ("dnd_prefs", same file as v1.0).
 * Exposes everything as one StateFlow so Compose and widgets stay in sync.
 */
class Prefs private constructor(context: Context) {
    private val sp: SharedPreferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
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
        prayer = PrayerConfig(
            enabled = sp.getBoolean(K_PR_ENABLED, false),
            cityId = sp.getString(K_PR_CITY, "dhaka") ?: "dhaka",
            method = CalcMethod.entries.getOrElse(sp.getInt(K_PR_METHOD, 0)) { CalcMethod.KARACHI },
            asr = AsrMethod.entries.getOrElse(sp.getInt(K_PR_ASR, 1)) { AsrMethod.HANAFI },
            delayMinutes = sp.getInt(K_PR_DELAY, 10),
            durationMinutes = sp.getInt(K_PR_DURATION, 20),
            jumuahMinutes = sp.getInt(K_PR_JUMUAH, 60),
            enabledPrayers = (sp.getString(K_PR_SET, null) ?: "0,1,2,3,4").split(',')
                .mapNotNull { it.toIntOrNull()?.let { i -> Prayer.entries.getOrNull(i) } }.toSet(),
            mode = FocusMode.fromId(sp.getInt(K_PR_MODE, 1)),
        ),
        quick = if (sp.getBoolean(K_Q_ACTIVE, false)) QuickFocus(
            startedAt = Instant.ofEpochMilli(sp.getLong(K_Q_START, 0)),
            until = sp.getLong(K_Q_UNTIL, 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli),
            mode = FocusMode.fromId(sp.getInt(K_Q_MODE, 1)),
        ) else null,
        seenVersion = sp.getInt(K_SEEN_VERSION, 0),
    )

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
        putInt(K_PR_METHOD, c.method.ordinal)
        putInt(K_PR_ASR, c.asr.ordinal)
        putInt(K_PR_DELAY, c.delayMinutes)
        putInt(K_PR_DURATION, c.durationMinutes)
        putInt(K_PR_JUMUAH, c.jumuahMinutes)
        putString(K_PR_SET, c.enabledPrayers.map { it.ordinal }.sorted().joinToString(","))
        putInt(K_PR_MODE, c.mode.id)
    }

    fun setQuick(q: QuickFocus?) = write(commit = true) {
        if (q == null) {
            putBoolean(K_Q_ACTIVE, false)
        } else {
            putBoolean(K_Q_ACTIVE, true)
            putLong(K_Q_START, q.startedAt.toEpochMilli())
            putLong(K_Q_UNTIL, q.until?.toEpochMilli() ?: 0L)
            putInt(K_Q_MODE, q.mode.id)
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
    var lastActiveKey: String
        get() = sp.getString(K_LAST_ACTIVE_KEY, "") ?: ""
        set(v) = sp.edit(commit = true) { putString(K_LAST_ACTIVE_KEY, v) }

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

        @Volatile private var instance: Prefs? = null

        /** Tests only: each Robolectric test gets a new app, so forget the old one. */
        @androidx.annotation.VisibleForTesting
        fun resetForTests() { instance = null }
        fun get(context: Context): Prefs = instance ?: synchronized(this) {
            instance ?: Prefs(context).also { instance = it }
        }
    }
}
