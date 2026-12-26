package com.emtiaj.dndscheduler.widget

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.DndController
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Every widget button goes through [WidgetActionActivity], an invisible screen that does
 * the job and closes at once.
 *
 * Why not a broadcast: phones like Xiaomi (HyperOS/MIUI), Oppo and Vivo block broadcasts
 * to an app whose process is asleep unless "Autostart" is on, so widget buttons that send
 * broadcasts silently did nothing there. Opening a screen after a tap is always allowed.
 */
object WidgetActions {
    const val START = "start"
    const val UNTIL_ALARM = "until_alarm"
    const val EXTEND = "extend"
    const val PLUS_TEN = "plus_ten"
    const val END = "end"
    const val TOGGLE = "toggle"
    const val MOSQUE = "mosque"
    /** 5.0: cycle today's mark for one prayer (the prayer's index goes in "minutes"). */
    const val TRACK = "track"
    const val EXTRA_MINUTES = "minutes"

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The last job started by a tap, so tests can wait for it. */
    @Volatile var lastJob: kotlinx.coroutines.Job? = null

    fun intent(context: Context, what: String, minutes: Int = 0): Intent =
        Intent(context, WidgetActionActivity::class.java)
            .setAction("com.emtiaj.dndscheduler.widget.$what")
            // A distinct address per button, so Android keeps one PendingIntent per button.
            .setData(Uri.parse("dndscheduler://widget/$what/$minutes"))
            .putExtra(EXTRA_MINUTES, minutes)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)

    fun action(context: Context, what: String, minutes: Int = 0): Action = actionStartActivity(intent(context, what, minutes))

    /** Does the work. Returns a short line to confirm it, or null when nothing changed. */
    suspend fun run(context: Context, what: String, minutes: Int): String? {
        val app = context.applicationContext
        val msg = when (what) {
            START -> {
                FocusActions.startQuick(app, minutes.takeIf { it > 0 })
                if (minutes > 0) app.getString(R.string.widget_done_quiet_for, TimeFormat.duration(app, minutes))
                else app.getString(R.string.widget_done_quiet_on)
            }
            UNTIL_ALARM -> {
                if (FocusActions.startUntilAlarm(app)) app.getString(R.string.widget_done_until_alarm)
                else { FocusActions.startQuick(app, 8 * 60); app.getString(R.string.widget_done_quiet_for, TimeFormat.duration(app, 8 * 60)) }
            }
            EXTEND -> { FocusActions.extendQuick(app, 15); app.getString(R.string.widget_done_added, TimeFormat.duration(app, 15)) }
            PLUS_TEN -> if (FocusActions.extendCurrent(app, 10)) app.getString(R.string.widget_done_added, TimeFormat.duration(app, 10)) else null
            END -> { FocusActions.endNow(app); app.getString(R.string.widget_done_off) }
            MOSQUE -> {
                val until = FocusActions.startAtMosque(app)
                app.getString(R.string.mosque_done, TimeFormat.time(app, until))
            }
            TRACK -> {
                val p = com.emtiaj.dndscheduler.engine.Prayer.entries.getOrNull(minutes) ?: return null
                val day = java.time.LocalDate.now(com.emtiaj.dndscheduler.data.Prefs.get(app).current.prayer.zone)
                val m = com.emtiaj.dndscheduler.engine.PrayerTracker.cycle(app, day, p)
                com.emtiaj.dndscheduler.engine.Milestones.check(app)
                val name = com.emtiaj.dndscheduler.engine.FocusEngine.prayerLabel(app, p, false)
                when (m) {
                    com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED -> app.getString(R.string.widget_track_prayed, name)
                    com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.MISSED -> app.getString(R.string.widget_track_missed, name)
                    else -> app.getString(R.string.widget_track_cleared, name)
                }
            }
            TOGGLE -> if (FocusActions.toggle(app)) app.getString(R.string.widget_done_quiet_on) else app.getString(R.string.widget_done_off)
            else -> null
        }
        WidgetSync.updateAll(app)
        return msg
    }
}

class WidgetActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val what = intent?.action?.substringAfterLast('.').orEmpty()
        val minutes = intent?.getIntExtra(WidgetActions.EXTRA_MINUTES, 0) ?: 0
        val app = applicationContext
        if (what != WidgetActions.TRACK && !DndController(app).hasAccess) {
            // Without DND access nothing can work: open the app, which asks for it.
            startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            WidgetActions.lastJob = WidgetActions.scope.launch {
                val msg = runCatching { WidgetActions.run(app, what, minutes) }.getOrNull()
                if (msg != null) launch(Dispatchers.Main) { Toast.makeText(app, msg, Toast.LENGTH_SHORT).show() }
            }
        }
        finish()
        if (android.os.Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        else @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }
}
