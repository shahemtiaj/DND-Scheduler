package com.emtiaj.dndscheduler.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.ui.Permissions
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.SystemIntents

/** True when something the app needs to work is missing. */
fun Permissions.missingRequired(): Boolean =
    !dnd || (Build.VERSION.SDK_INT >= 33 && !notifications)

/** True when a recommended permission is missing (on time starts, not being put to sleep). */
fun Permissions.missingRecommended(): Boolean =
    (Build.VERSION.SDK_INT >= 31 && !exactAlarms) || !battery

/**
 * Shown when the app opens and a permission is missing: one card per permission with
 * an Allow button that goes straight to the right system screen (or the system prompt
 * for notifications). It updates as soon as you come back.
 */
@Composable
fun PermissionSheet(p: Permissions, onRefresh: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefresh() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 24.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(AppTheme.ext.card).verticalScroll(rememberScrollState()).padding(20.dp)
                .testTag("permission-sheet"),
        ) {
            Text(stringResource(R.string.perm_sheet_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.perm_sheet_text), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermRow(Icons.Rounded.DoNotDisturbOn, Color(0xFF5B5BD6), stringResource(R.string.perm_dnd), stringResource(R.string.perm_sheet_dnd), p.dnd, required = true, tag = "perm-dnd") {
                    SystemIntents.dndAccess(ctx)
                }
                if (Build.VERSION.SDK_INT >= 33) {
                    PermRow(Icons.Rounded.Notifications, Color(0xFFE5484D), stringResource(R.string.perm_notif), stringResource(R.string.perm_sheet_notif), p.notifications, required = true, tag = "perm-notif") {
                        notif.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (Build.VERSION.SDK_INT >= 31) {
                    PermRow(Icons.Rounded.Alarm, Color(0xFFE08A00), stringResource(R.string.perm_exact), stringResource(R.string.perm_sheet_exact), p.exactAlarms, required = false, tag = "perm-exact") {
                        SystemIntents.exactAlarms(ctx)
                    }
                }
                PermRow(Icons.Rounded.BatteryChargingFull, Color(0xFF12A150), stringResource(R.string.perm_battery), stringResource(R.string.perm_sheet_battery), p.battery, required = false, tag = "perm-battery") {
                    SystemIntents.battery(ctx)
                }
            }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (p.missingRequired()) AppTheme.ext.groupedBackground else AppTheme.ext.accentFill)
                    .clickable(role = Role.Button, onClick = onDismiss).testTag("perm-continue"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(if (p.missingRequired()) R.string.not_now else R.string.continue_label),
                    color = if (p.missingRequired()) MaterialTheme.colorScheme.onSurface else Color.White,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun PermRow(icon: ImageVector, color: Color, title: String, why: String, granted: Boolean, required: Boolean, tag: String, onAllow: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppTheme.ext.groupedBackground)
            .clickable(enabled = !granted, role = Role.Button, onClick = onAllow).testTag(tag)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (!required) {
                Text(stringResource(R.string.recommended), style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textTertiary)
            }
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(why, style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
        }
        Spacer(Modifier.width(10.dp))
        if (granted) {
            Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF12A150), modifier = Modifier.size(24.dp))
        } else {
            Box(Modifier.clip(CircleShape).background(AppTheme.ext.accentFill).padding(horizontal = 14.dp, vertical = 7.dp)) {
                Text(stringResource(R.string.perm_sheet_allow), color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}
