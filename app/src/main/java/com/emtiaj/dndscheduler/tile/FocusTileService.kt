package com.emtiaj.dndscheduler.tile

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusPlanner
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

/** Quick Settings tile: tap to start Quick Focus, tap again to end it. */
class FocusTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val state = FocusPlanner.stateAt(FocusEngine.timeline(applicationContext), Instant.now())
            if (state != null) FocusActions.endNow(applicationContext)
            else FocusActions.startQuick(applicationContext, Prefs.get(applicationContext).current.tileMinutes)
            refresh()
        }
    }

    private fun refresh() {
        scope.launch {
            val state = FocusPlanner.stateAt(FocusEngine.timeline(applicationContext), Instant.now())
            withContext(Dispatchers.Main) {
                val tile = qsTile ?: return@withContext
                tile.icon = Icon.createWithResource(this@FocusTileService, R.drawable.ic_stat_focus)
                tile.label = getString(R.string.tile_label)
                if (state != null) {
                    tile.state = Tile.STATE_ACTIVE
                    if (Build.VERSION.SDK_INT >= 29) {
                        tile.subtitle = state.until?.let { getString(R.string.tile_until, TimeFormat.time(this@FocusTileService, it)) }
                            ?: getString(R.string.state_on)
                    }
                } else {
                    tile.state = Tile.STATE_INACTIVE
                    if (Build.VERSION.SDK_INT >= 29) {
                        tile.subtitle = getString(R.string.tile_minutes, TimeFormat.duration(this@FocusTileService, Prefs.get(applicationContext).current.tileMinutes))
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
