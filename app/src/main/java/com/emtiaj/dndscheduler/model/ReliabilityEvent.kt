package com.emtiaj.dndscheduler.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One line of the reliability log: a planned start or end, when it really ran,
 * and what happened. Kept for 14 days so a missed prayer can be explained.
 */
@Entity(tableName = "reliability_log", indices = [Index("ranAt")])
data class ReliabilityEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The moment the change was due (epoch ms). 0 when it was a tap, not a plan. */
    val plannedAt: Long,
    /** When the app actually made the change (epoch ms). */
    val ranAt: Long,
    val type: Int,
    /** "Maghrib", "Office", "Quick Focus". */
    val label: String,
    /** What woke the app: alarm, check, boot, app, safety-net… */
    val trigger: String,
    /** Extra facts, plain words, for the shared report. */
    val detail: String = "",
) {
    /** How late the change ran, in seconds (0 for taps). */
    val delaySeconds: Long get() = if (plannedAt <= 0) 0 else ((ranAt - plannedAt) / 1000).coerceAtLeast(0)

    val isProblem: Boolean get() = type in PROBLEMS || (type in TIMED && delaySeconds > LATE_SECONDS)

    companion object {
        const val STARTED = 1
        const val ENDED = 2
        /** The one-minute check found the wrong state and fixed it. */
        const val FIXED = 3
        /** You switched the app's quiet off by hand; that one window is skipped. */
        const val TURNED_OFF_BY_YOU = 4
        /** DND was already on from somewhere else when the window started. */
        const val ALREADY_ON = 5
        /** No Do Not Disturb access, so nothing could change. */
        const val NO_ACCESS = 6
        /** The app's mode is switched off in the phone's settings. */
        const val MODE_DISABLED = 7
        /** The phone ignored the app's DND mode; the classic switch was used instead. */
        const val FALLBACK = 8
        /** The phone kept refusing the change. */
        const val FAILED = 9
        /** Started or ended with "+10 min" or similar. */
        const val EXTENDED = 10

        const val LATE_SECONDS = 60L
        val TIMED = setOf(STARTED, ENDED)
        val PROBLEMS = setOf(NO_ACCESS, MODE_DISABLED, FAILED)
    }
}
