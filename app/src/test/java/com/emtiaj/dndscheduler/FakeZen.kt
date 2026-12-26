package com.emtiaj.dndscheduler

import android.app.NotificationManager
import com.emtiaj.dndscheduler.engine.RuleKey
import com.emtiaj.dndscheduler.engine.ZenApi
import com.emtiaj.dndscheduler.model.FocusMode

/**
 * Behaves like Android's DND modes: active modes make the phone quiet, a person turning
 * DND off "snoozes" them until the app switches them off, a mode can be disabled in
 * settings, and some phones ignore modes completely.
 */
class FakeZen : ZenApi {
    override var supported = true
    val rules = LinkedHashMap<String, RuleKey>()
    val enabled = HashMap<String, Boolean>()
    val active = LinkedHashSet<RuleKey>()
    val snoozed = HashSet<RuleKey>()
    /** The person's own DND (Quick Settings). */
    var manualFilter = NotificationManager.INTERRUPTION_FILTER_ALL
    /** The phone ignores the app's modes. */
    var ignoresModes = false
    /** Xiaomi-style: "Alarms only" is reported as "Priority". */
    var reportsAlarmsAsPriority = false
    var ensureFails = false
    var setActiveCalls = 0

    private fun strict(f: Int) = when (f) {
        NotificationManager.INTERRUPTION_FILTER_NONE -> 3
        NotificationManager.INTERRUPTION_FILTER_ALARMS -> 2
        NotificationManager.INTERRUPTION_FILTER_PRIORITY -> 1
        else -> 0
    }

    override fun ensure(key: RuleKey): String? {
        if (ensureFails) return null
        rules.entries.firstOrNull { it.value == key }?.let { return it.key }
        val id = "rule${rules.size + 1}"
        rules[id] = key; enabled[id] = true
        return id
    }

    override fun setActive(key: RuleKey, id: String, active: Boolean): Boolean {
        setActiveCalls++
        if (active) {
            if (ignoresModes || enabled[id] == false || key in snoozed) return true
            this.active += key
        } else {
            this.active -= key; snoozed -= key
        }
        return true
    }

    override fun isEnabled(id: String) = enabled[id] ?: false

    override fun currentFilter(): Int {
        val filters = (active - snoozed).map { it.mode.interruptionFilter } + manualFilter
        val f = filters.maxBy { strict(it) }
        return if (reportsAlarmsAsPriority && f == NotificationManager.INTERRUPTION_FILTER_ALARMS) NotificationManager.INTERRUPTION_FILTER_PRIORITY else f
    }

    override fun allRules(): Map<String, RuleKey> = rules.toMap()

    /** A person taps DND off in Quick Settings. */
    fun personTurnsDndOff() { snoozed += active; manualFilter = NotificationManager.INTERRUPTION_FILTER_ALL }

    /** The phone restarted: mode states are gone. */
    fun reboot() { active.clear(); snoozed.clear() }

    val quiet get() = currentFilter() != NotificationManager.INTERRUPTION_FILTER_ALL
    fun isOn(mode: FocusMode) = active.any { it.mode == mode } && quiet
}
