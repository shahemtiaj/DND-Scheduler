package com.emtiaj.dndscheduler.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.School
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.BuildConfig
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.ThemeMode
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.components.SegmentedControl
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.AppLocales
import com.emtiaj.dndscheduler.ui.util.SystemIntents
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import com.emtiaj.dndscheduler.ui.util.modeLabel

/** Where "Send feedback" goes. Change to a mailto: link if you prefer email. */
const val FEEDBACK_URL = "https://shahemtiaj.com"

private val Green = Color(0xFF12A150)
private val Orange = Color(0xFFE08A00)
private val Blue = Color(0xFF2F6BFF)
private val Indigo = Color(0xFF5B5BD6)
private val Slate = Color(0xFF5B6B84)
private val Rose = Color(0xFFE5484D)
private val Teal = Color(0xFF0E9FA0)

@Composable
fun StatusChip(ok: Boolean, okText: String, fixText: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (ok) {
            Icon(Icons.Rounded.CheckCircle, null, tint = AppTheme.ext.success, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(okText, style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.success)
        } else {
            Box(Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 5.dp)) {
                Text(fixText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    padding: PaddingValues,
    onOpenPrayer: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAutomations: () -> Unit = {},
    onOpenCalls: () -> Unit = {},
    onReplayTutorial: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val p by vm.permissions.collectAsStateWithLifecycle()
    var langDialog by remember { mutableStateOf(false) }
    var oemDialog by remember { mutableStateOf(false) }
    var tileDialog by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup { json ->
            backupMessage = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                ctx.getString(R.string.backup_saved)
            }.getOrElse { ctx.getString(R.string.backup_failed) }
        }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            if (text == null) backupMessage = ctx.getString(R.string.backup_failed)
            else vm.importBackup(text) { n ->
                backupMessage = if (n < 0) ctx.getString(R.string.restore_not_backup) else ctx.getString(R.string.restore_done, TimeFormat.number(ctx, n))
            }
        }
    }

    LargeTitleList(title = stringResource(R.string.tab_settings), contentPadding = padding) {
        item {
            SectionHeader(stringResource(R.string.reliability))
            GroupedCard {
                val okAll = p.dnd && p.exactAlarms && p.notifications
                ListRow(
                    title = stringResource(R.string.perm_dnd), subtitle = stringResource(R.string.perm_dnd_sub),
                    leading = { IconTile(Icons.Rounded.DoNotDisturbOn, Indigo) },
                    trailing = { StatusChip(p.dnd, stringResource(R.string.ok), stringResource(R.string.allow)) },
                    onClick = { SystemIntents.dndAccess(ctx) },
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.perm_exact), subtitle = stringResource(R.string.perm_exact_sub),
                    leading = { IconTile(Icons.Rounded.Alarm, Orange) },
                    trailing = { StatusChip(p.exactAlarms, stringResource(R.string.ok), stringResource(R.string.allow)) },
                    onClick = { SystemIntents.exactAlarms(ctx) },
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.perm_notif), subtitle = stringResource(R.string.perm_notif_sub),
                    leading = { IconTile(Icons.Rounded.Notifications, Rose) },
                    trailing = { StatusChip(p.notifications, stringResource(R.string.ok), stringResource(R.string.allow)) },
                    onClick = {
                        if (!p.notifications && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else SystemIntents.notificationSettings(ctx)
                    },
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.perm_battery), subtitle = stringResource(R.string.perm_battery_sub),
                    leading = { IconTile(Icons.Rounded.BatteryChargingFull, Green) },
                    trailing = { StatusChip(p.battery, stringResource(R.string.ok), stringResource(R.string.fix)) },
                    onClick = { SystemIntents.battery(ctx) },
                )
                if (SystemIntents.aggressiveOem != null) {
                    RowDivider()
                    ListRow(
                        title = stringResource(R.string.oem_title, android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }),
                        subtitle = stringResource(R.string.oem_sub),
                        leading = { IconTile(Icons.AutoMirrored.Rounded.HelpOutline, Slate) },
                        chevron = true, onClick = { oemDialog = true },
                    )
                }
                if (okAll) {
                    // nothing else to show
                }
            }
            SectionFooter(stringResource(if (p.dnd && p.exactAlarms) R.string.reliability_good else R.string.reliability_fix))
        }

        item {
            SectionHeader(stringResource(R.string.features))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.salah_silence),
                    subtitle = if (s.prayer.enabled) stringResource(R.string.on_for_city, com.emtiaj.dndscheduler.ui.salah.placeName(ctx, s.prayer.place))
                    else stringResource(R.string.salah_sub_off),
                    leading = { IconTile(Icons.Rounded.Mosque, Green) }, chevron = true, onClick = onOpenPrayer,
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.automations),
                    subtitle = stringResource(R.string.automations_sub),
                    leading = { IconTile(Icons.Rounded.AutoMode, Indigo) }, chevron = true, onClick = onOpenAutomations,
                    modifier = Modifier.testTag("open-automations"),
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.important_calls),
                    subtitle = stringResource(R.string.important_calls_sub),
                    leading = { IconTile(Icons.Rounded.Call, Green) }, chevron = true, onClick = onOpenCalls,
                    modifier = Modifier.testTag("open-calls"),
                )
                RowDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.Timer, Blue)
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(R.string.quick_focus_level), style = MaterialTheme.typography.bodyLarge)
                    }
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(FocusMode.entries.map { modeLabel(ctx, it, true) }, s.quickDefaultMode.ordinal, { vm.setQuickDefaultMode(FocusMode.entries[it]) })
                }
                RowDivider()
                ListRow(
                    title = stringResource(R.string.tile_duration), subtitle = stringResource(R.string.tile_duration_sub),
                    leading = { IconTile(Icons.Rounded.Widgets, Teal) },
                    trailing = { Text(TimeFormat.duration(ctx, s.tileMinutes), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                    chevron = true, onClick = { tileDialog = true },
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.notify_transitions), subtitle = stringResource(R.string.notify_transitions_sub),
                    leading = { IconTile(Icons.Rounded.Notifications, Rose) },
                    trailing = { AppSwitch(s.notifyTransitions, vm::setNotify) },
                )
            }
        }

        item {
            SectionHeader(stringResource(R.string.appearance))
            GroupedCard {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.DarkMode, Indigo)
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(R.string.theme), style = MaterialTheme.typography.bodyLarge)
                    }
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                        s.themeMode.ordinal, { vm.setTheme(ThemeMode.entries[it]) },
                    )
                }
                if (Build.VERSION.SDK_INT >= 31) {
                    RowDivider()
                    ListRow(
                        title = stringResource(R.string.wallpaper_colors), subtitle = stringResource(R.string.wallpaper_colors_sub),
                        leading = { IconTile(Icons.Rounded.Palette, Orange) },
                        trailing = { AppSwitch(s.dynamicColor, vm::setDynamic) },
                    )
                }
                if (AppLocales.supported) {
                    RowDivider()
                    ListRow(
                        title = stringResource(R.string.language),
                        leading = { IconTile(Icons.Rounded.Language, Blue) },
                        trailing = {
                            Text(
                                when (AppLocales.current(ctx)) { "bn" -> "বাংলা"; "en" -> "English"; else -> stringResource(R.string.lang_system) },
                                color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        chevron = true, onClick = { langDialog = true },
                    )
                }
                RowDivider()
                ListRow(
                    title = stringResource(R.string.haptics), leading = { IconTile(Icons.Rounded.Vibration, Slate) },
                    trailing = { AppSwitch(s.haptics, vm::setHaptics) },
                )
            }
        }

        item {
            SectionHeader(stringResource(R.string.backup))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.backup_save), subtitle = stringResource(R.string.backup_save_sub),
                    leading = { IconTile(Icons.Rounded.CloudUpload, Blue) }, chevron = true,
                    onClick = { saveLauncher.launch("dnd-scheduler-backup-" + java.time.LocalDate.now() + ".json") },
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.backup_restore), subtitle = stringResource(R.string.backup_restore_sub),
                    leading = { IconTile(Icons.Rounded.Restore, Teal) }, chevron = true,
                    onClick = { openLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.tutorial_again), leading = { IconTile(Icons.Rounded.School, Orange) },
                    chevron = true, onClick = onReplayTutorial,
                )
            }
            backupMessage?.let { SectionFooter(it) }
        }

        item {
            SectionHeader(stringResource(R.string.support))
            GroupedCard {
                ListRow(title = stringResource(R.string.rate_app), leading = { IconTile(Icons.Rounded.Star, Orange) }, chevron = true,
                    onClick = { SystemIntents.playStore(ctx) })
                RowDivider()
                ListRow(title = stringResource(R.string.share_app), leading = { IconTile(Icons.Rounded.Share, Green) }, chevron = true,
                    onClick = { SystemIntents.share(ctx, ctx.getString(R.string.share_text, "https://play.google.com/store/apps/details?id=${ctx.packageName}")) })
                RowDivider()
                ListRow(title = stringResource(R.string.send_feedback), leading = { IconTile(Icons.Rounded.Mail, Blue) }, chevron = true,
                    onClick = { SystemIntents.url(ctx, FEEDBACK_URL) })
                RowDivider()
                ListRow(title = stringResource(R.string.privacy_policy), leading = { IconTile(Icons.Rounded.PrivacyTip, Slate) }, chevron = true, onClick = onOpenPrivacy)
                RowDivider()
                ListRow(title = stringResource(R.string.about_developer), leading = { IconTile(Icons.Rounded.Person, Indigo) }, chevron = true, onClick = onOpenAbout, modifier = Modifier.testTag("open-about"))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                TimeFormat.digits(ctx, stringResource(R.string.version_footer, BuildConfig.VERSION_NAME)),
                style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textTertiary,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (langDialog) {
        ChoiceDialog(
            title = stringResource(R.string.language),
            options = listOf(stringResource(R.string.lang_system), "English", "বাংলা"),
            selected = when (AppLocales.current(ctx)) { "en" -> 1; "bn" -> 2; else -> 0 },
            onDismiss = { langDialog = false },
        ) { i -> langDialog = false; AppLocales.set(ctx, listOf(null, "en", "bn")[i]) }
    }
    if (tileDialog) {
        val opts = listOf(15, 30, 45, 60, 90, 120, 180)
        ChoiceDialog(
            title = stringResource(R.string.tile_duration),
            options = opts.map { TimeFormat.duration(ctx, it) },
            selected = opts.indexOf(s.tileMinutes).coerceAtLeast(0),
            onDismiss = { tileDialog = false },
        ) { i -> tileDialog = false; vm.setTileMinutes(opts[i]) }
    }
    if (oemDialog) {
        AlertDialog(
            onDismissRequest = { oemDialog = false },
            containerColor = AppTheme.ext.card,
            title = { Text(stringResource(R.string.oem_dialog_title)) },
            text = { Text(stringResource(R.string.oem_dialog_text)) },
            confirmButton = { TextButton(onClick = { oemDialog = false; SystemIntents.battery(ctx) }) { Text(stringResource(R.string.open_settings)) } },
            dismissButton = { TextButton(onClick = { oemDialog = false }) { Text(stringResource(R.string.done)) } },
        )
    }
}

@Composable
fun ChoiceDialog(title: String, options: List<String>, selected: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.ext.card,
        title = { Text(title) },
        text = {
            // Scrolls, so long lists (18 calculation methods) still fit on small phones.
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, o ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSelect(i) }.padding(vertical = 6.dp).testTag("choice-$i"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = i == selected, onClick = { onSelect(i) })
                        Text(o, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun Dot(color: Color) = Box(Modifier.size(8.dp).clip(CircleShape).background(color))
