package com.emtiaj.dndscheduler.engine

import android.app.AlarmManager
import android.content.Context
import androidx.core.content.getSystemService
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.model.FocusMode
import java.time.Instant

/** User actions shared by the app, widgets, notification buttons and the Quick Settings tile. */
object FocusActions {

    /** Start Quick Focus. [minutes] null = until turned off. */
    suspend fun startQuick(context: Context, minutes: Int?, mode: FocusMode? = null) {
        val prefs = Prefs.get(context)
        val now = Instant.now()
        val m = mode ?: prefs.current.quickDefaultMode
        prefs.overrideUntil = 0
        // Starting a new focus restarts the session so it is logged as Quick Focus.
        prefs.setQuick(QuickFocus(now, minutes?.let { now.plusSeconds(it * 60L) }, m))
        takeOverIfManagedBySchedule(prefs)
        FocusEngine.reconcile(context, "quick-start")
    }

    /** Quiet until the user's next alarm clock. Returns false if no alarm is set. */
    suspend fun startUntilAlarm(context: Context, mode: FocusMode? = null): Boolean {
        val next = nextAlarm(context) ?: return false
        val prefs = Prefs.get(context)
        val now = Instant.now()
        prefs.overrideUntil = 0
        prefs.setQuick(QuickFocus(now, Instant.ofEpochMilli(next), mode ?: prefs.current.quickDefaultMode))
        takeOverIfManagedBySchedule(prefs)
        FocusEngine.reconcile(context, "quick-alarm")
        return true
    }

    suspend fun extendQuick(context: Context, minutes: Int) {
        val prefs = Prefs.get(context)
        val q = prefs.current.quick ?: return
        val base = maxOf(q.until ?: return, Instant.now())
        prefs.setQuick(q.copy(until = base.plusSeconds(minutes * 60L)))
        FocusEngine.reconcile(context, "quick-extend")
    }

    suspend fun stopQuick(context: Context) {
        Prefs.get(context).setQuick(null)
        FocusEngine.reconcile(context, "quick-stop")
    }

    /** "Turn off now": ends Quick Focus, or pauses the running schedule until it would end. */
    suspend fun endNow(context: Context) {
        val prefs = Prefs.get(context)
        if (prefs.current.quick != null) { stopQuick(context); return }
        val st = FocusPlanner.stateAt(FocusEngine.timeline(context), Instant.now()) ?: return
        prefs.overrideUntil = (st.until ?: Instant.now().plusSeconds(3600)).toEpochMilli()
        FocusEngine.reconcile(context, "end-now")
    }

    /** Skip the next (or current) occurrence of a schedule. */
    suspend fun skipNext(context: Context, scheduleId: Long) {
        val now = Instant.now()
        val windows = FocusEngine.timeline(context, now).filter { it.scheduleId == scheduleId && it.end.isAfter(now) }
        val target = windows.minByOrNull { it.start } ?: return
        DndDatabase.get(context).dndDao().setSkipUntil(scheduleId, target.end.toEpochMilli())
        FocusEngine.reconcile(context, "skip")
    }

    suspend fun clearSkip(context: Context, scheduleId: Long) {
        DndDatabase.get(context).dndDao().setSkipUntil(scheduleId, 0)
        FocusEngine.reconcile(context, "unskip")
    }

    suspend fun setMaster(context: Context, enabled: Boolean) {
        Prefs.get(context).apply { setMaster(enabled); overrideUntil = 0 }
        FocusEngine.reconcile(context, "master")
    }

    fun nextAlarm(context: Context): Long? =
        context.getSystemService<AlarmManager>()?.nextAlarmClock?.triggerTime
            ?.takeIf { it > System.currentTimeMillis() }

    /** If a schedule currently owns DND, let the new Quick Focus own it instead (keeps stats honest). */
    private fun takeOverIfManagedBySchedule(prefs: Prefs) {
        if (prefs.managedFilter != 0 && prefs.sessionKind != com.emtiaj.dndscheduler.model.DndUsage.KIND_QUICK) {
            prefs.sessionKind = com.emtiaj.dndscheduler.model.DndUsage.KIND_QUICK
            prefs.sessionLabel = "Quick Focus"
        }
    }
}
