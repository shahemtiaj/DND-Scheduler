package com.emtiaj.dndscheduler

import android.Manifest
import android.app.Application
import android.content.Context
import com.emtiaj.dndscheduler.data.Prefs
import org.robolectric.Shadows.shadowOf

/** Grants what a set-up phone would have, so the "allow permissions" sheet stays away in UI tests. */
object TestPerms {
    fun grant(ctx: Context) {
        shadowOf(ctx as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Prefs.get(ctx).lastPermissionAsk = System.currentTimeMillis()
        Prefs.get(ctx).salahTipShown = true
    }
}
