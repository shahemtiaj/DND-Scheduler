package com.emtiaj.dndscheduler.model

/**
 * How quiet the phone gets. Values match the platform interruption filters:
 * PRIORITY = 2, NONE (total silence) = 3, ALARMS = 4.
 */
enum class FocusMode(val id: Int, val interruptionFilter: Int, val strictness: Int) {
    PRIORITY(1, 2, 1),
    ALARMS(2, 4, 2),
    SILENCE(3, 3, 3);

    companion object {
        fun fromId(id: Int): FocusMode = entries.firstOrNull { it.id == id } ?: PRIORITY
        fun fromFilter(filter: Int): FocusMode? = entries.firstOrNull { it.interruptionFilter == filter }
        fun strictest(a: FocusMode, b: FocusMode) = if (a.strictness >= b.strictness) a else b
    }
}
