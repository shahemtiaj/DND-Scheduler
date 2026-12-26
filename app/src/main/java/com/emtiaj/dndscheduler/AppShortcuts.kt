package com.emtiaj.dndscheduler

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.emtiaj.dndscheduler.widget.WidgetActions

/**
 * Long-press the app icon: Quick Focus for the usual length, "I'm at the mosque" and Sleep now.
 * They open the app (always allowed) and run the same actions as the widget buttons.
 */
object AppShortcuts {
    const val EXTRA = "shortcut_action"

    fun publish(context: Context) {
        val minutes = com.emtiaj.dndscheduler.data.Prefs.get(context).current.tileMinutes
        fun intent(what: String, m: Int = 0) = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra(EXTRA, what)
            .putExtra(WidgetActions.EXTRA_MINUTES, m)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val list = listOf(
            ShortcutInfoCompat.Builder(context, "quick")
                .setShortLabel(context.getString(R.string.shortcut_quick, com.emtiaj.dndscheduler.ui.util.TimeFormat.duration(context, minutes)))
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_moon))
                .setIntent(intent(WidgetActions.START, minutes)).setRank(0).build(),
            ShortcutInfoCompat.Builder(context, "mosque")
                .setShortLabel(context.getString(R.string.at_mosque))
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_mosque))
                .setIntent(intent(WidgetActions.MOSQUE)).setRank(1).build(),
            ShortcutInfoCompat.Builder(context, "sleep")
                .setShortLabel(context.getString(R.string.bedtime_sleep_now))
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_sleep))
                .setIntent(intent(WidgetActions.UNTIL_ALARM)).setRank(2).build(),
        )
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, list) }
    }
}
