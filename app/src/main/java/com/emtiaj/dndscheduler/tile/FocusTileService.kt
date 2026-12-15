package com.emtiaj.dndscheduler.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusStatus
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick Settings tile: tap to start Quick Focus, tap again to turn DND off.
 * Uses the same [FocusStatus] as the app, so a paused schedule shows as off
 * and DND from elsewhere shows as on (and can be turned off from here).
 */
class FocusTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val status = FocusStatus.load(applicationContext)
            if (!status.hasAccess) {
                withContext(Dispatchers.Main) { openApp() }
                return@launch
            }
            FocusActions.toggle(applicationContext)
            refresh()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refresh() {
        scope.launch {
            val status = FocusStatus.load(applicationContext)
            val minutes = Prefs.get(applicationContext).current.tileMinutes
            withContext(Dispatchers.Main) {
                val tile = qsTile ?: return@withContext
                tile.icon = Icon.createWithResource(this@FocusTileService, R.drawable.ic_stat_focus)
                tile.label = getString(R.string.tile_label)
                val ctx = this@FocusTileService
                if (status.anyQuiet) {
                    tile.state = Tile.STATE_ACTIVE
                    if (Build.VERSION.SDK_INT >= 29) {
                        tile.subtitle = status.state?.until?.let { getString(R.string.tile_until, TimeFormat.time(ctx, it)) }
                            ?: getString(R.string.focus_on)
                    }
                } else {
                    tile.state = Tile.STATE_INACTIVE
                    if (Build.VERSION.SDK_INT >= 29) {
                        tile.subtitle = if (!status.hasAccess) getString(R.string.needs_access_short)
                        else getString(R.string.tile_minutes, TimeFormat.duration(ctx, minutes))
                    }
                }
                tile.updateTile()
            }
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            try {
                requestListeningState(context, ComponentName(context, FocusTileService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
