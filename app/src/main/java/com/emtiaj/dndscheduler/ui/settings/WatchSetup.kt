package com.emtiaj.dndscheduler.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.WatchSleep
import com.emtiaj.dndscheduler.engine.WatchSleep.Link
import com.emtiaj.dndscheduler.engine.WatchSleep.Watch
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import kotlinx.coroutines.launch

/** What each watch is called, and the app that saves its sleep. */
fun watchName(w: Watch): Int = when (w) {
    Watch.XIAOMI -> R.string.watch_xiaomi
    Watch.WEAR_OS -> R.string.watch_wearos
    Watch.SAMSUNG -> R.string.watch_samsung
    Watch.AMAZFIT -> R.string.watch_amazfit
    Watch.FITBIT -> R.string.watch_fitbit
    Watch.GARMIN -> R.string.watch_garmin
    Watch.HUAWEI -> R.string.watch_huawei
    Watch.OTHER -> R.string.watch_other
    Watch.NONE -> R.string.watch_none
}

fun watchAppName(w: Watch): Int? = when (w) {
    Watch.XIAOMI -> R.string.app_mi_fitness
    Watch.SAMSUNG -> R.string.app_samsung_health
    Watch.AMAZFIT -> R.string.app_zepp
    Watch.FITBIT -> R.string.app_fitbit
    Watch.GARMIN -> R.string.app_garmin
    Watch.HUAWEI -> R.string.app_huawei_health
    else -> null
}

/** One line on what the person gets with this watch. */
fun watchGets(w: Watch): Int = when (w.link) {
    Link.WATCH_APP -> R.string.watch_gets_live
    Link.HEALTH_CONNECT -> R.string.watch_gets_hc
    Link.MAYBE_HEALTH_CONNECT -> R.string.watch_gets_maybe
    Link.NONE -> if (w == Watch.NONE) R.string.watch_gets_phone else R.string.watch_gets_none
}

private fun open(ctx: android.content.Context, uri: String) =
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

/**
 * Opens the brand's app. If it isn't installed, opens its page in Google Play itself, not the
 * phone maker's store (Xiaomi's GetApps can't show Play links), then the Play website.
 */
fun openWatchApp(ctx: android.content.Context, w: Watch) {
    val pkg = w.app ?: return
    val pm = ctx.packageManager
    val launch = (listOf(pkg) + w.alsoApps).firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) }
    if (launch != null && runCatching { ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    openInPlay(ctx, pkg)
}

/** A Play Store page, always in Google Play when it's there. */
fun openInPlay(ctx: android.content.Context, pkg: String): Boolean {
    val play = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { ctx.startActivity(play) }.isSuccess) return true
    return open(ctx, "https://play.google.com/store/apps/details?id=$pkg")
}

@Composable
fun WatchPicker(current: Watch?, onPick: (Watch) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 20.dp).testTag("watch-picker"),
        ) {
            Text(stringResource(R.string.watch_pick_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.watch_pick_sub), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary,
                modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(12.dp))
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Watch.entries.forEach { w ->
                    val on = w == current
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onPick(w) }.testTag("watch-${w.id}")
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(watchName(w)), style = MaterialTheme.typography.bodyLarge, fontWeight = if (on) FontWeight.SemiBold else null)
                            Text(stringResource(watchGets(w)), style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary)
                        }
                        Box(
                            Modifier.size(22.dp).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primary else AppTheme.ext.groupedBackground),
                            contentAlignment = Alignment.Center,
                        ) { if (on) androidx.compose.material3.Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                    }
                }
            }
        }
    }
}

/**
 * Setup steps for the chosen watch, each with the button that does it, and a check that
 * shows the last night the watch shared, so people know it really works.
 */
@Composable
fun WatchSteps(w: Watch, hcAvailable: Boolean, hcGranted: Boolean, onChecked: () -> Unit = {}, onAllowHc: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var check by remember(w) { mutableStateOf<String?>(null) }
    var showHc by remember(w) { mutableStateOf(false) }
    val appName = watchAppName(w)?.let { stringResource(it) }
    Column(Modifier.padding(16.dp).testTag("watch-steps"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(watchHow(w)), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
        var n = 1
        if (w == Watch.WEAR_OS) {
            Step(n++, stringResource(R.string.watch_step_install), stringResource(R.string.watch_step_install_btn), "step-install") {
                // The watch app ships in the same Play listing; its page offers "Install on watch".
                if (!openInPlay(ctx, ctx.packageName.removeSuffix(".preview"))) open(ctx, "https://github.com/shahemtiaj/DND-Scheduler/releases/latest")
            }
            Step(n++, stringResource(R.string.watch_step_turn_on), null, "step-turn-on") {}
        }
        if (w.readsHealthConnect) {
            if (!hcAvailable) {
                Step(n++, stringResource(R.string.sleep_hc_missing), stringResource(R.string.watch_get), "step-hc-get") {
                    openInPlay(ctx, "com.google.android.apps.healthdata")
                }
            }
            if (appName != null) {
                // Where the switch really is in each app, in the app's own words.
                val share = when (w) {
                    Watch.XIAOMI -> stringResource(R.string.watch_step_share_xiaomi)
                    else -> stringResource(R.string.watch_step_share, appName)
                }
                Step(n++, share, stringResource(R.string.watch_open), "step-open-app") { openWatchApp(ctx, w) }
            }
            Step(n++, stringResource(R.string.watch_step_allow), if (hcGranted) null else stringResource(R.string.watch_allow), "step-allow", done = hcGranted, onClick = onAllowHc)
            Step(n, stringResource(R.string.watch_step_check), stringResource(R.string.watch_check), "step-check", enabled = hcGranted) {
                scope.launch {
                    // Say exactly what Health Connect holds, so a missing night has a clear reason.
                    val now = java.time.Instant.now()
                    val r = WatchSleep.diagnose(ctx, now)
                    val night = com.emtiaj.dndscheduler.engine.SleepTracker.refresh(ctx, now).nights
                        .filter { it.end.isAfter(now.minusSeconds(36 * 3600L)) }.maxByOrNull { it.end }
                    onChecked()
                    val zone = java.time.ZoneId.systemDefault()
                    fun t(i: java.time.Instant) = TimeFormat.time(ctx, i.atZone(zone).toLocalTime())
                    val app = appName ?: ctx.getString(R.string.watch_your_app)
                    check = when {
                        r.error != null -> ctx.getString(R.string.watch_check_error, r.error)
                        night != null -> ctx.getString(R.string.watch_check_ok, t(night.start), t(night.end), appLabel(ctx, night.fromApp))
                        r.records == 0 -> ctx.getString(R.string.watch_check_empty, app)
                        else -> {
                            val latest = r.nights.maxBy { it.end }
                            ctx.getString(R.string.watch_check_old, TimeFormat.number(ctx, r.records), r.apps.joinToString { appLabel(ctx, it) },
                                latest.start.atZone(zone).toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("d MMM")).let { TimeFormat.digits(ctx, it) }, app)
                        }
                    }
                    showHc = night == null
                }
            }
            check?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("watch-check-result")) }
            if (showHc) Text(
                stringResource(R.string.watch_open_hc), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(AppTheme.ext.groupedBackground)
                    .clickable(role = Role.Button) { openHealthConnect(ctx) }.testTag("watch-open-hc").padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/** Health Connect's own screen, where people can see the sleep data that arrived and from which app. */
fun openHealthConnect(ctx: android.content.Context) {
    val actions = listOf("android.health.connect.action.HEALTH_HOME_SETTINGS", androidx.health.connect.client.HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
    for (a in actions) if (runCatching { ctx.startActivity(Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    openInPlay(ctx, "com.google.android.apps.healthdata")
}

private fun watchHow(w: Watch): Int = when (w) {
    Watch.WEAR_OS -> R.string.watch_how_wearos
    Watch.HUAWEI -> R.string.watch_how_huawei
    Watch.NONE -> R.string.watch_how_none
    Watch.GARMIN -> R.string.watch_how_garmin
    Watch.OTHER -> R.string.watch_how_other
    else -> R.string.watch_how_hc
}

private fun appLabel(ctx: android.content.Context, pkg: String): String = WatchSleep.appName(ctx, pkg)

@Composable
private fun Step(
    n: Int, text: String, button: String?, tag: String, done: Boolean = false, enabled: Boolean = true, onClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(if (done) Color(0xFF10B981) else AppTheme.ext.groupedBackground),
            contentAlignment = Alignment.Center,
        ) {
            if (done) androidx.compose.material3.Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
            else Text(TimeFormat.number(LocalContext.current, n), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (button != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                button, style = MaterialTheme.typography.labelLarge,
                color = if (enabled) MaterialTheme.colorScheme.primary else AppTheme.ext.textSecondary,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(AppTheme.ext.groupedBackground)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick).testTag(tag)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
