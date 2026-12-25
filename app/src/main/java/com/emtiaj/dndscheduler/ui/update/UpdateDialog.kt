package com.emtiaj.dndscheduler.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.emtiaj.dndscheduler.R

object UpdateTags {
    const val DIALOG = "update-dialog"
    const val NOW = "update-now"
    const val LATER = "update-later"
}

/**
 * A popup when Google Play has a newer version. "Update" opens Play's own update
 * screen (it downloads in the background); once downloaded, the popup offers a restart.
 * "Later" always works and the popup comes back at most every 3 days.
 */
@Composable
fun UpdatePopup(update: UpdateUi?, allowed: Boolean) {
    val ctx = LocalContext.current
    var closedVersion by rememberSaveable { mutableStateOf(-1) }
    var closedReady by rememberSaveable { mutableStateOf(false) }
    val u = update ?: return
    if (!allowed || !u.available) return
    val ready = u.downloaded
    val open = if (ready) !closedReady
        else closedVersion != u.versionCode && remember(u.versionCode) { UpdatePrompt.shouldShow(ctx, u.versionCode) }
    if (!open) return
    LaunchedEffect(u.versionCode, ready) { if (!ready) UpdatePrompt.markShown(ctx, u.versionCode) }
    fun close() { if (ready) closedReady = true else closedVersion = u.versionCode }
    AlertDialog(
        onDismissRequest = { close() },
        modifier = Modifier.testTag(UpdateTags.DIALOG),
        icon = { Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary) },
        title = { Text(stringResource(if (ready) R.string.update_popup_ready_title else R.string.update_popup_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (ready) R.string.update_popup_ready_text else R.string.update_popup_text))
            }
        },
        confirmButton = {
            TextButton(onClick = { close(); u.onClick() }, modifier = Modifier.testTag(UpdateTags.NOW)) {
                Text(stringResource(if (ready) R.string.update_popup_restart else R.string.update_popup_now))
            }
        },
        dismissButton = {
            TextButton(onClick = { close() }, modifier = Modifier.testTag(UpdateTags.LATER)) {
                Text(stringResource(R.string.update_popup_later))
            }
        },
    )
}
