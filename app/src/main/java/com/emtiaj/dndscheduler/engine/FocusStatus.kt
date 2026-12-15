package com.emtiaj.dndscheduler.engine

import android.content.Context
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.model.FocusMode
import java.time.Instant

/**
 * One snapshot of "what is going on right now", shared by the app, the widgets
 * and the Quick Settings tile so they always agree with each other.
 *
 * [state] is what the app is keeping quiet right now (a paused schedule is not
 * counted). [systemDndOn] is what the phone is really doing, which can differ
 * when DND was turned on from Quick Settings or by another app.
 */
data class FocusStatus(
    val now: Instant = Instant.now(),
    val windows: List<QuietWindow> = emptyList(),
    val state: FocusState? = null,
    val pausedUntil: Instant? = null,
    /** Name of the schedule or prayer that is paused ("Office"). */
    val pausedLabel: String? = null,
    val next: QuietWindow? = null,
    val systemDndOn: Boolean = false,
    val systemMode: FocusMode? = null,
    val hasAccess: Boolean = true,
    val masterEnabled: Boolean = true,
) {
    val isPaused: Boolean get() = pausedUntil != null
    val isQuick: Boolean get() = state?.primary?.source == QuietSource.QUICK

    /** DND is on, but not because of anything in this app. */
    val externalDnd: Boolean get() = state == null && systemDndOn

    /** True when the phone is quiet for any reason; used by toggles. */
    val anyQuiet: Boolean get() = state != null || systemDndOn

    companion object {
        suspend fun load(context: Context, now: Instant = Instant.now()): FocusStatus {
            val app = context.applicationContext
            val prefs = Prefs.get(app)
            val dnd = DndController(app)
            val windows = FocusEngine.timeline(app, now)
            val raw = FocusPlanner.stateAt(windows, now)
            val override = prefs.overrideUntil
            val paused = raw != null && raw.primary.source != QuietSource.QUICK && override > now.toEpochMilli()
            val filter = dnd.currentFilter
            return FocusStatus(
                now = now,
                windows = windows,
                state = if (paused) null else raw,
                pausedUntil = if (paused) Instant.ofEpochMilli(override) else null,
                pausedLabel = if (paused) raw?.primary?.label else null,
                next = FocusPlanner.nextWindow(windows, now),
                systemDndOn = dnd.isDndOn,
                systemMode = FocusMode.fromFilter(filter),
                hasAccess = dnd.hasAccess,
                masterEnabled = prefs.current.masterEnabled,
            )
        }
    }
}
