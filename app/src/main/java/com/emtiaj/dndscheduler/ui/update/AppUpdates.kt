package com.emtiaj.dndscheduler.ui.update

import android.app.Activity
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/** Days an update may wait before Play's full-screen update is offered instead of the small card. */
const val IMMEDIATE_AFTER_DAYS = 14

/** What the home screen needs to show about a pending Play update. */
data class UpdateUi(
    val available: Boolean,
    val downloaded: Boolean,
    val onClick: () -> Unit,
    /** Play's version code of the new build, 0 if unknown. */
    val versionCode: Int = 0,
    /** Days since Play first told this phone about the update, or -1. */
    val staleDays: Int = -1,
)

/**
 * When the update popup may open. Play's own rules: the person can always say "Later",
 * the app never blocks itself, and the popup does not nag. It opens once per new version,
 * then again at most every 3 days while the update is still waiting.
 */
object UpdatePrompt {
    private const val FILE = "update_prompt"
    private const val K_VERSION = "version"
    private const val K_AT = "at"
    const val REPEAT_MS = 3 * 86_400_000L

    fun shouldShow(ctx: android.content.Context, versionCode: Int, now: Long = System.currentTimeMillis()): Boolean {
        val sp = ctx.getSharedPreferences(FILE, android.content.Context.MODE_PRIVATE)
        if (sp.getInt(K_VERSION, 0) != versionCode) return true
        return now - sp.getLong(K_AT, 0) >= REPEAT_MS
    }

    fun markShown(ctx: android.content.Context, versionCode: Int, now: Long = System.currentTimeMillis()) {
        ctx.getSharedPreferences(FILE, android.content.Context.MODE_PRIVATE).edit()
            .putInt(K_VERSION, versionCode).putLong(K_AT, now).apply()
    }
}

/**
 * Google Play's own in-app update flow (the "flexible" kind): the app asks Play
 * whether a newer version exists, shows a small card, and Play downloads it in
 * the background while the app stays usable. Only installs from Google Play see
 * this; sideloaded builds simply never get an update offer.
 */
@Composable
fun rememberAppUpdate(): UpdateUi? {
    if (LocalInspectionMode.current) return null
    val ctx = LocalContext.current
    val manager = remember { runCatching { AppUpdateManagerFactory.create(ctx) }.getOrNull() } ?: return null
    var info by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var downloaded by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) dismissed = true
    }

    fun check() {
        try {
            manager.appUpdateInfo
                .addOnSuccessListener { i ->
                    info = i
                    downloaded = i.installStatus() == InstallStatus.DOWNLOADED
                }
                .addOnFailureListener { e -> Log.d("AppUpdates", "No update info: ${e.message}") }
        } catch (e: Exception) {
            Log.d("AppUpdates", "Update check failed", e)
        }
    }

    DisposableEffect(manager) {
        val listener = InstallStateUpdatedListener { st -> if (st.installStatus() == InstallStatus.DOWNLOADED) downloaded = true }
        runCatching { manager.registerListener(listener) }
        onDispose { runCatching { manager.unregisterListener(listener) } }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) check() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(Unit) { check() }

    val i = info ?: return null
    val available = downloaded || (!dismissed &&
        i.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && i.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE))
    return UpdateUi(
        available = available,
        downloaded = downloaded,
        onClick = {
            if (downloaded) {
                runCatching { manager.completeUpdate() }
            } else {
                // An update that has waited two weeks gets Play's full-screen flow, which
                // installs right away. The person can still back out of it.
                val type = if ((i.clientVersionStalenessDays() ?: 0) >= IMMEDIATE_AFTER_DAYS &&
                    i.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
                runCatching {
                    manager.startUpdateFlowForResult(i, launcher, AppUpdateOptions.newBuilder(type).build())
                }
            }
        },
        versionCode = i.availableVersionCode(),
        staleDays = i.clientVersionStalenessDays() ?: -1,
    )
}
