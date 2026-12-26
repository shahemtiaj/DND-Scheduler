package com.emtiaj.dndscheduler.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.getSystemService
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Keeps countdowns and stats on widgets fresh.
 *
 * Uses a non-waking, inexact alarm every few minutes, and only while a widget
 * that shows the clock is on the home screen. A non-waking alarm costs no
 * battery: if the phone is asleep it simply fires the next time the screen is on.
 */
object WidgetTicker {
    private const val REQUEST_CODE = 4200
    private const val STEP_MS = 5 * 60_000L

    private fun pendingIntent(context: Context) = PendingIntent.getBroadcast(
        context, REQUEST_CODE,
        Intent(context, WidgetTickReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    suspend fun schedule(context: Context) {
        val am = context.getSystemService<AlarmManager>() ?: return
        val pi = pendingIntent(context)
        if (!hasTimeWidgets(context)) { am.cancel(pi); return }
        val now = System.currentTimeMillis()
        val next = now - now % STEP_MS + STEP_MS + 2_000
        am.set(AlarmManager.RTC, next, pi)
    }

    private suspend fun hasTimeWidgets(context: Context): Boolean = runCatching {
        val m = GlanceAppWidgetManager(context)
        listOf(PrayerWidget::class.java, StatsWidget::class.java, StatusWidget::class.java, WeekWidget::class.java,
            BedtimeWidget::class.java, SalahTimesWidget::class.java)
            .any { m.getGlanceIds(it).isNotEmpty() }
    }.getOrDefault(false)
}

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try { WidgetSync.updateTimeBased(app) } finally { pending.finish() }
        }
    }
}
