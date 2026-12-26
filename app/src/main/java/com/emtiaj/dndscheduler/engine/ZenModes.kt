package com.emtiaj.dndscheduler.engine

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.service.notification.Condition
import android.service.notification.ZenDeviceEffects
import android.service.notification.ZenPolicy
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.core.content.edit
import androidx.core.content.getSystemService
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.AppSettings
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.model.FocusMode

/** Which of the app's DND modes a window uses. Each shows by name in the phone's settings. */
enum class ModeGroup { PRAYER, SLEEP, FOCUS }

fun QuietWindow.group(): ModeGroup = when (source) {
    QuietSource.PRAYER -> ModeGroup.PRAYER
    QuietSource.CHARGING -> ModeGroup.SLEEP
    QuietSource.PLACE -> ModeGroup.PRAYER
    QuietSource.SLEEP_TRACK -> ModeGroup.SLEEP
    QuietSource.SCHEDULE -> if (icon == "moon") ModeGroup.SLEEP else ModeGroup.FOCUS
    else -> ModeGroup.FOCUS
}

/** One of the app's DND modes: what it is for, and how quiet it gets. */
data class RuleKey(val group: ModeGroup, val mode: FocusMode) {
    fun encode() = "${group.name}:${mode.id}"

    /** Stable id the phone uses to tell the app's modes apart. */
    val conditionId: Uri get() = Uri.parse("dndscheduler://mode/${group.name.lowercase()}/${mode.id}")

    companion object {
        fun decode(s: String?): RuleKey? {
            val parts = s?.split(':') ?: return null
            if (parts.size != 2) return null
            val g = ModeGroup.entries.firstOrNull { it.name == parts[0] } ?: return null
            val m = parts[1].toIntOrNull()?.let { FocusMode.fromId(it) } ?: return null
            return RuleKey(g, m)
        }
    }
}

/**
 * What the engine needs from the phone's Do Not Disturb modes. The real one talks to
 * Android; tests use a fake that behaves like the phone, including a person turning
 * DND off by hand.
 */
interface ZenApi {
    /** Android 10 and newer can run the app's own modes. */
    val supported: Boolean
    /** Makes sure the mode exists and matches the current settings. Returns its id, or null. */
    fun ensure(key: RuleKey): String?
    fun setActive(key: RuleKey, id: String, active: Boolean): Boolean
    /** False when the person switched this mode off in the phone's settings. */
    fun isEnabled(id: String): Boolean
    fun currentFilter(): Int
    /** Every mode this app has made, so strays can be switched off. */
    fun allRules(): Map<String, RuleKey>
    /**
     * Removes the app's other modes: on Android 15+, 3.0's classic switch left an
     * automatic "DND Scheduler" mode in the phone's list. Returns how many went.
     */
    fun removeLeftovers(): Int = 0
}

object ZenModes {
    @VisibleForTesting
    var override: ((Context) -> ZenApi)? = null

    fun api(context: Context): ZenApi = override?.invoke(context)
        // Robolectric has no DND modes; tests that need them pass a fake through [override].
        ?: if (Build.FINGERPRINT == "robolectric") Unsupported else PlatformZenApi(context.applicationContext)

    private object Unsupported : ZenApi {
        override val supported = false
        override fun ensure(key: RuleKey): String? = null
        override fun setActive(key: RuleKey, id: String, active: Boolean) = false
        override fun isEnabled(id: String) = false
        override fun currentFilter() = NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        override fun allRules(): Map<String, RuleKey> = emptyMap()
    }

    /** Whether the engine should use the app's own modes right now. */
    fun inUse(context: Context, prefs: Prefs, api: ZenApi = api(context)): Boolean =
        api.supported && prefs.modesBrokenOnVersion != appVersion(context)

    fun appVersion(context: Context): Int = runCatching {
        val pi = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else @Suppress("DEPRECATION") pi.versionCode
    }.getOrDefault(1)

    /** Name shown in the phone's settings, e.g. "Salah time" or "Sleep · alarms only". */
    fun name(context: Context, key: RuleKey): String {
        val base = context.getString(
            when (key.group) {
                ModeGroup.PRAYER -> R.string.zen_rule_prayer
                ModeGroup.SLEEP -> R.string.zen_rule_sleep
                ModeGroup.FOCUS -> R.string.zen_rule_focus
            }
        )
        return when (key.mode) {
            FocusMode.PRIORITY -> base
            FocusMode.ALARMS -> context.getString(R.string.zen_rule_suffix, base, context.getString(R.string.mode_alarms))
            FocusMode.SILENCE -> context.getString(R.string.zen_rule_suffix, base, context.getString(R.string.mode_silence))
        }
    }

    /** Opens the phone's own page for one of the app's modes (Android 15+), else DND settings. */
    fun settingsIntent(context: Context, ruleId: String?): android.content.Intent {
        if (Build.VERSION.SDK_INT >= 35 && ruleId != null) {
            return android.content.Intent(android.provider.Settings.ACTION_AUTOMATIC_ZEN_RULE_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_AUTOMATIC_ZEN_RULE_ID, ruleId)
        }
        return android.content.Intent("android.settings.ZEN_MODE_SETTINGS")
    }
}

/** The real thing: Android's AutomaticZenRule API. */
class PlatformZenApi(private val context: Context) : ZenApi {
    private val nm = context.getSystemService<NotificationManager>()!!
    private val sp = context.getSharedPreferences("zen_modes", Context.MODE_PRIVATE)

    override val supported: Boolean get() = Build.VERSION.SDK_INT >= 29

    override fun currentFilter(): Int = nm.currentInterruptionFilter

    override fun allRules(): Map<String, RuleKey> {
        if (Build.VERSION.SDK_INT < 29) return emptyMap()
        return try {
            nm.automaticZenRules.mapNotNull { (id, r) -> keyOf(r.conditionId)?.let { id to it } }.toMap()
        } catch (e: Exception) { Log.w(TAG, "Can't list modes", e); emptyMap() }
    }

    private fun keyOf(uri: Uri?): RuleKey? {
        if (uri == null || uri.scheme != "dndscheduler" || uri.host != "mode") return null
        val seg = uri.pathSegments
        if (seg.size != 2) return null
        val g = ModeGroup.entries.firstOrNull { it.name.equals(seg[0], true) } ?: return null
        val m = seg[1].toIntOrNull()?.let { FocusMode.fromId(it) } ?: return null
        return RuleKey(g, m)
    }

    override fun ensure(key: RuleKey): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        return try {
            val s = Prefs.get(context).current
            val fingerprint = fingerprint(key, s)
            val existing = nm.automaticZenRules.entries.firstOrNull { it.value.conditionId == key.conditionId }
            if (existing == null) {
                val id = nm.addAutomaticZenRule(build(key, s, enabled = true))
                sp.edit { putString(key.encode(), fingerprint) }
                id
            } else {
                if (sp.getString(key.encode(), null) != fingerprint) {
                    // Keep the person's on/off choice for the mode.
                    nm.updateAutomaticZenRule(existing.key, build(key, s, enabled = existing.value.isEnabled))
                    sp.edit { putString(key.encode(), fingerprint) }
                }
                existing.key
            }
        } catch (e: Exception) {
            Log.w(TAG, "Can't create or update mode ${key.encode()}", e)
            null
        }
    }

    override fun setActive(key: RuleKey, id: String, active: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return try {
            val state = if (active) Condition.STATE_TRUE else Condition.STATE_FALSE
            val summary = ZenModes.name(context, key)
            val condition = if (Build.VERSION.SDK_INT >= 35) {
                // "Schedule" source: a person's own on/off choice always wins over the app.
                Condition(key.conditionId, summary, state, Condition.SOURCE_SCHEDULE)
            } else Condition(key.conditionId, summary, state)
            nm.setAutomaticZenRuleState(id, condition)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Can't switch mode ${key.encode()}", e)
            false
        }
    }

    override fun removeLeftovers(): Int {
        if (Build.VERSION.SDK_INT < 29) return 0
        return try {
            val stale = nm.automaticZenRules.filter { (_, r) -> keyOf(r.conditionId) == null }.keys
            stale.forEach { nm.removeAutomaticZenRule(it) }
            stale.size
        } catch (e: Exception) { Log.w(TAG, "Can't tidy old modes", e); 0 }
    }

    override fun isEnabled(id: String): Boolean = try {
        nm.getAutomaticZenRule(id)?.isEnabled ?: false
    } catch (e: Exception) { true }

    /** Changes when anything that shapes the mode changes, so it is rebuilt only then. */
    private fun fingerprint(key: RuleKey, s: AppSettings): String = buildString {
        append(ZenModes.name(context, key)); append('|')
        append(key.mode.interruptionFilter); append('|')
        if (key.mode == FocusMode.PRIORITY && s.people.custom) append(s.people.toString())
        append('|')
        if (calmFor(key, s)) append(s.calm.toString())
        append("|v2")
    }

    private fun calmFor(key: RuleKey, s: AppSettings): Boolean = Build.VERSION.SDK_INT >= 35 && s.calm.any && when (key.group) {
        ModeGroup.PRAYER -> s.calm.onPrayer
        ModeGroup.SLEEP -> s.calm.onSleep
        ModeGroup.FOCUS -> s.calm.onFocus
    }

    @RequiresApi(29)
    private fun build(key: RuleKey, s: AppSettings, enabled: Boolean): AutomaticZenRule {
        val name = ZenModes.name(context, key)
        val owner = ComponentName(context, MainActivity::class.java)
        val filter = key.mode.interruptionFilter
        val policy = if (key.mode == FocusMode.PRIORITY && s.people.custom) policy(s) else null
        if (Build.VERSION.SDK_INT >= 35) {
            val b = AutomaticZenRule.Builder(name, key.conditionId)
                .setConfigurationActivity(owner)
                .setInterruptionFilter(filter)
                .setType(AutomaticZenRule.TYPE_SCHEDULE_TIME)
                .setIconResId(
                    when (key.group) {
                        ModeGroup.PRAYER -> R.drawable.ic_w_mosque
                        ModeGroup.SLEEP -> R.drawable.ic_w_moon
                        ModeGroup.FOCUS -> R.drawable.ic_stat_focus
                    }
                )
                .setTriggerDescription(
                    context.getString(
                        when (key.group) {
                            ModeGroup.PRAYER -> R.string.zen_trigger_prayer
                            ModeGroup.SLEEP -> R.string.zen_trigger_sleep
                            ModeGroup.FOCUS -> R.string.zen_trigger_focus
                        }
                    )
                )
                .setManualInvocationAllowed(false)
                .setEnabled(enabled)
            if (policy != null) b.setZenPolicy(policy)
            if (calmFor(key, s)) {
                b.setDeviceEffects(
                    ZenDeviceEffects.Builder()
                        .setShouldDisplayGrayscale(s.calm.grayscale)
                        .setShouldDimWallpaper(s.calm.dimWallpaper)
                        .setShouldUseNightMode(s.calm.darkTheme)
                        .build()
                )
            }
            return b.build()
        }
        return AutomaticZenRule(name, null, owner, key.conditionId, policy, filter, enabled)
    }

    // people() only ever returns ZenPolicy.PEOPLE_TYPE_* values; lint can't follow the when.
    @android.annotation.SuppressLint("WrongConstant")
    @RequiresApi(29)
    private fun policy(s: AppSettings): ZenPolicy {
        val p = s.people
        fun people(v: Int) = when (v) {
            0 -> ZenPolicy.PEOPLE_TYPE_ANYONE
            1 -> ZenPolicy.PEOPLE_TYPE_CONTACTS
            2 -> ZenPolicy.PEOPLE_TYPE_STARRED
            else -> ZenPolicy.PEOPLE_TYPE_NONE
        }
        val b = ZenPolicy.Builder()
            .allowCalls(people(p.calls))
            .allowMessages(people(p.messages))
            .allowRepeatCallers(p.repeatCallers)
            .allowAlarms(p.alarms)
            .allowMedia(p.media)
        if (Build.VERSION.SDK_INT >= 30) {
            b.allowConversations(
                when (p.conversations) {
                    0 -> ZenPolicy.CONVERSATION_SENDERS_ANYONE
                    1 -> ZenPolicy.CONVERSATION_SENDERS_IMPORTANT
                    else -> ZenPolicy.CONVERSATION_SENDERS_NONE
                }
            )
        }
        return b.build()
    }

    companion object { private const val TAG = "ZenModes" }
}
