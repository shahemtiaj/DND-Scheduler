package com.emtiaj.dndscheduler.ui.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.School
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.emtiaj.dndscheduler.BuildConfig
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.ThemeMode
import com.emtiaj.dndscheduler.engine.Health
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
import com.emtiaj.dndscheduler.ui.reliability.ScoreRing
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

object SettingsTags {
    const val RELIABILITY = "open-reliability"
    const val MORE = "open-more"
    const val WEEKLY = "weekly-summary"
}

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

/**
 * 4.0 settings: reliability first, then four plain groups. Rarely used things
 * (backup, haptics, wallpaper colours, the tour) live one tap away in "More settings".
 */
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
    onOpenReliability: () -> Unit = {},
    onOpenMore: () -> Unit = {},
    onOpenMosques: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenSleep: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val health by vm.health.collectAsStateWithLifecycle()
    var langDialog by remember { mutableStateOf(false) }
    var tileDialog by remember { mutableStateOf(false) }
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val results = remember(query) { SettingsSearch.find(query) { ctx.getString(it) } }
    fun go(t: SettingsSearch.Target) {
        focus.clearFocus(); query = ""
        when (t) {
            SettingsSearch.Target.SALAH -> onOpenPrayer()
            SettingsSearch.Target.SALAH_SETUP -> { vm.requestSalahSetup(); onOpenPrayer() }
            SettingsSearch.Target.MOSQUES -> onOpenMosques()
            SettingsSearch.Target.CALENDAR -> onOpenCalendar()
            SettingsSearch.Target.CALLS -> onOpenCalls()
            SettingsSearch.Target.AUTOMATIONS -> onOpenAutomations()
            SettingsSearch.Target.SLEEP -> onOpenSleep()
            SettingsSearch.Target.RELIABILITY -> onOpenReliability()
            SettingsSearch.Target.MORE -> onOpenMore()
            SettingsSearch.Target.ABOUT -> onOpenAbout()
            SettingsSearch.Target.PRIVACY -> onOpenPrivacy()
            SettingsSearch.Target.TOUR -> onReplayTutorial()
            // Items on this screen: list order is title, search, reliability, prayer, automations, app.
            SettingsSearch.Target.HERE_QUIET -> scope.launch { listState.animateScrollToItem(4) }
            SettingsSearch.Target.HERE_APP -> scope.launch { listState.animateScrollToItem(5) }
        }
    }

    LargeTitleList(title = stringResource(R.string.tab_settings), contentPadding = padding, state = listState) {
        item(key = "search") {
            Box(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(AppTheme.ext.card).padding(4.dp).testTag("settings-search")) {
                com.emtiaj.dndscheduler.ui.components.SearchField(query, { query = it }, stringResource(R.string.ux_search_hint))
            }
        }
        if (query.isNotBlank()) {
            item(key = "results") {
                if (results.isEmpty()) {
                    SectionFooter(stringResource(R.string.ux_search_none))
                } else {
                    GroupedCard(Modifier.padding(top = 12.dp)) {
                        results.forEachIndexed { i, e ->
                            if (i > 0) RowDivider(16.dp)
                            ListRow(
                                title = stringResource(e.title), subtitle = stringResource(e.where), chevron = true,
                                modifier = Modifier.testTag("search-result-$i"), onClick = { go(e.target) },
                            )
                        }
                    }
                }
            }
            return@LargeTitleList
        }
        item(key = "reliability") {
            val score = Health.score(health)
            val left = health.count { !it.ok }
            val ext = AppTheme.ext
            GroupedCard(Modifier.padding(top = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenReliability)
                        .testTag(SettingsTags.RELIABILITY).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScoreRing(score, if (score >= 100) ext.success else if (score >= 60) ext.warning else ext.danger, 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.rel_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (left == 0) stringResource(R.string.rel_settings_ok)
                            else ctx.resources.getQuantityString(R.plurals.rel_steps_left, left, TimeFormat.number(ctx, left)),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (left == 0) ext.textSecondary else ext.warning,
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = ext.textTertiary)
                }
            }
        }

        item(key = "prayer") {
            SectionHeader(stringResource(R.string.settings_group_quiet))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.salah_silence),
                    subtitle = if (s.prayer.enabled) stringResource(R.string.on_for_city, com.emtiaj.dndscheduler.ui.salah.placeName(ctx, s.prayer.place))
                    else stringResource(R.string.salah_sub_off),
                    leading = { IconTile(Icons.Rounded.Mosque, Green) }, chevron = true, onClick = onOpenPrayer,
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.mosque_auto_title),
                    subtitle = stringResource(R.string.mosque_auto_card_sub),
                    leading = { IconTile(Icons.Rounded.Place, Green) }, chevron = true, onClick = onOpenMosques,
                    modifier = Modifier.testTag("open-mosques"),
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.cal_title),
                    subtitle = stringResource(R.string.ux_calendar_sub),
                    leading = { IconTile(Icons.Rounded.CalendarMonth, Indigo) }, chevron = true, onClick = onOpenCalendar,
                    modifier = Modifier.testTag("open-calendar"),
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.quiet_modes_title),
                    subtitle = stringResource(R.string.quiet_modes_sub),
                    leading = { IconTile(Icons.Rounded.People, Teal) }, chevron = true, onClick = onOpenCalls,
                    modifier = Modifier.testTag("open-calls"),
                )
            }
        }

        item(key = "automations") {
            SectionHeader(stringResource(R.string.automations))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.automations),
                    subtitle = stringResource(R.string.automations_sub),
                    leading = { IconTile(Icons.Rounded.AutoMode, Indigo) }, chevron = true, onClick = onOpenAutomations,
                    modifier = Modifier.testTag("open-automations"),
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.sleep_page_title),
                    subtitle = stringResource(R.string.sleep_page_sub),
                    leading = { IconTile(Icons.Rounded.Bedtime, Color(0xFF6366F1)) }, chevron = true, onClick = onOpenSleep,
                    modifier = Modifier.testTag("open-sleep-settings"),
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
                RowDivider()
                ListRow(
                    title = stringResource(R.string.weekly_title), subtitle = stringResource(R.string.weekly_sub),
                    leading = { IconTile(Icons.Rounded.CalendarMonth, Orange) },
                    trailing = { AppSwitch(s.weeklySummary, vm::setWeeklySummary, tag = SettingsTags.WEEKLY) },
                )
            }
        }

        item(key = "app") {
            SectionHeader(stringResource(R.string.settings_group_app))
            GroupedCard {
                if (AppLocales.supported) {
                    ListRow(
                        title = stringResource(R.string.language),
                        leading = { IconTile(Icons.Rounded.Language, Blue) },
                        trailing = {
                            Text(
                                when (AppLocales.current(ctx)) { "bn" -> "বাংলা"; "en" -> "English"; "zh-CN" -> "简体中文"; else -> stringResource(R.string.lang_system) },
                                color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        chevron = true, onClick = { langDialog = true },
                    )
                    RowDivider()
                }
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
                RowDivider()
                ListRow(
                    title = stringResource(R.string.more_settings), subtitle = stringResource(R.string.more_settings_sub),
                    leading = { IconTile(Icons.Rounded.MoreHoriz, Slate) }, chevron = true, onClick = onOpenMore,
                    modifier = Modifier.testTag(SettingsTags.MORE),
                )
            }
        }

        item(key = "about") {
            SectionHeader(stringResource(R.string.support))
            GroupedCard {
                ListRow(title = stringResource(R.string.rate_app), leading = { IconTile(Icons.Rounded.Star, Orange) }, chevron = true,
                    onClick = { SystemIntents.playStore(ctx) })
                RowDivider()
                ListRow(title = stringResource(R.string.share_app), leading = { IconTile(Icons.Rounded.Share, Green) }, chevron = true,
                    onClick = { SystemIntents.share(ctx, ctx.getString(R.string.share_text, "https://play.google.com/store/apps/details?id=${ctx.packageName.removeSuffix(".preview")}")) })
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
            options = listOf(stringResource(R.string.lang_system), "English", "বাংলা", "简体中文"),
            selected = when (AppLocales.current(ctx)) { "en" -> 1; "bn" -> 2; "zh-CN" -> 3; else -> 0 },
            onDismiss = { langDialog = false },
        ) { i -> langDialog = false; AppLocales.set(ctx, listOf(null, "en", "bn", "zh-CN")[i]) }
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
}

/** The rarely used settings: wallpaper colours, haptics, backup, the tour. */
@Composable
fun MoreSettingsScreen(vm: MainViewModel, onBack: () -> Unit, onReplayTutorial: () -> Unit) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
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
    LargeTitleList(title = stringResource(R.string.more_settings), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        item {
            SectionHeader(stringResource(R.string.appearance))
            GroupedCard {
                if (Build.VERSION.SDK_INT >= 31) {
                    ListRow(
                        title = stringResource(R.string.wallpaper_colors), subtitle = stringResource(R.string.wallpaper_colors_sub),
                        leading = { IconTile(Icons.Rounded.Palette, Orange) },
                        trailing = { AppSwitch(s.dynamicColor, vm::setDynamic) },
                    )
                    RowDivider()
                }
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
            }
            backupMessage?.let { SectionFooter(it) }
        }
        item {
            SectionHeader(stringResource(R.string.help))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.tutorial_again), leading = { IconTile(Icons.Rounded.School, Orange) },
                    chevron = true, onClick = onReplayTutorial,
                )
            }
        }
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
