package com.emtiaj.dndscheduler.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusState
import com.emtiaj.dndscheduler.engine.QuickFocus
import com.emtiaj.dndscheduler.receiver.ActionReceiver
import com.emtiaj.dndscheduler.ui.util.TimeFormat

object Notifier {
    const val CHANNEL_STATUS = "focus_status"
    const val CHANNEL_QUICK = "quick_focus"
    private const val ID_TRANSITION = 10
    private const val ID_QUICK = 11

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_STATUS, context.getString(R.string.channel_status), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_status_desc)
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_QUICK, context.getString(R.string.channel_quick), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_quick_desc)
                setShowBadge(false)
            }
        )
        // v1.0 had a foreground-service channel; it isn't used any more.
        nm.notificationChannels.filter { it.id !in setOf(CHANNEL_STATUS, CHANNEL_QUICK) }.forEach {
            nm.deleteNotificationChannel(it.id)
        }
    }

    private fun canPost(context: Context) =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(context: Context, action: String, code: Int) = PendingIntent.getBroadcast(
        context, code, Intent(context, ActionReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Silent heads-up when a schedule or prayer window starts or ends. */
    fun onTransition(context: Context, state: FocusState?, wasActive: Boolean) {
        if (!canPost(context) || !Prefs.get(context).current.notifyTransitions) return
        val nm = NotificationManagerCompat.from(context)
        if (state == null) {
            if (!wasActive) return
            val n = NotificationCompat.Builder(context, CHANNEL_STATUS)
                .setSmallIcon(R.drawable.ic_stat_focus)
                .setContentTitle(context.getString(R.string.notif_ended_title))
                .setContentText(context.getString(R.string.notif_ended_text))
                .setContentIntent(openApp(context))
                .setAutoCancel(true)
                .setTimeoutAfter(10 * 60_000L)
                .setSilent(true)
                .build()
            try { nm.notify(ID_TRANSITION, n) } catch (_: SecurityException) {}
            return
        }
        if (state.primary.source == com.emtiaj.dndscheduler.engine.QuietSource.QUICK) {
            nm.cancel(ID_TRANSITION); return
        }
        val text = state.until?.let { context.getString(R.string.notif_until, TimeFormat.time(context, it)) }
            ?: context.getString(R.string.notif_no_end)
        val n = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(R.string.notif_started_title, state.primary.label))
            .setContentText(text)
            .setContentIntent(openApp(context))
            .addAction(0, context.getString(R.string.action_turn_off_now), action(context, ActionReceiver.ACTION_END, 21))
            .setAutoCancel(true)
            .setSilent(true)
            .apply { state.until?.let { setTimeoutAfter(it.toEpochMilli() - System.currentTimeMillis()) } }
            .build()
        try { nm.notify(ID_TRANSITION, n) } catch (_: SecurityException) {}
    }

    /** Ongoing card with a live countdown while Quick Focus runs. */
    fun updateQuickFocus(context: Context, quick: QuickFocus?) {
        val nm = NotificationManagerCompat.from(context)
        if (quick == null || !canPost(context)) { nm.cancel(ID_QUICK); return }
        val b = NotificationCompat.Builder(context, CHANNEL_QUICK)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(context.getString(R.string.quick_focus_on))
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setColor(0xFF2F6BFF.toInt())
            .addAction(0, context.getString(R.string.action_end), action(context, ActionReceiver.ACTION_END, 22))
        if (quick.until != null) {
            b.setContentText(context.getString(R.string.notif_until, TimeFormat.time(context, quick.until)))
                .setWhen(quick.until.toEpochMilli())
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .addAction(0, context.getString(R.string.action_plus_15), action(context, ActionReceiver.ACTION_EXTEND, 23))
                .setTimeoutAfter(quick.until.toEpochMilli() - System.currentTimeMillis() + 5_000)
        } else {
            b.setContentText(context.getString(R.string.notif_no_end))
        }
        try { nm.notify(ID_QUICK, b.build()) } catch (_: SecurityException) {}
    }
}
