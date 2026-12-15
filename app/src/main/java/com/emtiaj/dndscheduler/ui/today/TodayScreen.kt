package com.emtiaj.dndscheduler.ui.today

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.TimelineUi
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.CircleIconButton
import com.emtiaj.dndscheduler.ui.components.DialArc
import com.emtiaj.dndscheduler.ui.components.FocusDial
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.components.pressScale
import com.emtiaj.dndscheduler.ui.editor.ScheduleEditorSheet
import com.emtiaj.dndscheduler.ui.editor.ScheduleTemplates
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import com.emtiaj.dndscheduler.ui.theme.scheduleColor
import com.emtiaj.dndscheduler.ui.theme.scheduleIcon
import com.emtiaj.dndscheduler.ui.util.SystemIntents
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import com.emtiaj.dndscheduler.ui.util.modeLabel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    vm: MainViewModel,
    padding: PaddingValues,
    snackbar: SnackbarHostState,
    onOpenPrayer: () -> Unit,
) {
    val ctx = LocalContext.current
    val timeline by vm.timeline.collectAsStateWithLifecycle()
    val schedules by vm.schedules.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val perms by vm.permissions.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var editing by remember { mutableStateOf<DndSchedule?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showCustomQuick by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.purgeDeleted() }

    fun deleteWithUndo(s: DndSchedule) {
        vm.delete(s.id)
        scope.launch {
            val r = snackbar.showSnackbar(ctx.getString(R.string.deleted_x, s.name), ctx.getString(R.string.undo), duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.undoDelete(s.id) else vm.purgeDeleted()
        }
    }

    val dateText = remember(timeline.now.epochSecond / 3600) {
        val locale = ctx.resources.configuration.locales[0]
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
        TimeFormat.digits(ctx, LocalDate.now().format(DateTimeFormatter.ofPattern(pattern, locale)))
    }

    LargeTitleList(
        title = stringResource(R.string.today_title),
        subtitle = dateText,
        contentPadding = padding,
        actions = {
            CircleIconButton(Icons.Rounded.Add, stringResource(R.string.new_schedule), onClick = { editing = null; showEditor = true }, filled = true)
        },
    ) {
        item(key = "hero") {
            HeroCard(
                t = timeline,
                hasAccess = perms.dnd,
                onEndNow = vm::endNow,
                onResume = vm::resumeAfterPause,
                onExtend = { vm.extendQuick(15) },
            )
        }

        if (!perms.dnd) {
            item(key = "access") {
                Banner(
                    icon = Icons.Rounded.WarningAmber,
                    tint = AppTheme.ext.warning,
                    title = stringResource(R.string.banner_access_title),
                    text = stringResource(R.string.banner_access_text),
                    action = stringResource(R.string.allow),
                    onAction = { SystemIntents.dndAccess(ctx) },
                )
            }
        } else if (!perms.exactAlarms) {
            item(key = "exact") {
                Banner(
                    icon = Icons.Rounded.Alarm,
                    tint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.banner_exact_title),
                    text = stringResource(R.string.banner_exact_text),
                    action = stringResource(R.string.allow),
                    onAction = { SystemIntents.exactAlarms(ctx) },
                )
            }
        }

        // ---- Quick Focus ----
        item(key = "quick-h") { SectionHeader(stringResource(R.string.quick_focus)) }
        item(key = "quick") {
            val q = settings.quick
            if (q != null) {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (q.until != null) QuickTile(stringResource(R.string.action_plus_15), Icons.Rounded.Timer, Modifier.weight(1f)) { vm.extendQuick(15) }
                    QuickTile(stringResource(R.string.action_end), Icons.Rounded.NotificationsOff, Modifier.weight(1f), accent = true) { vm.endNow() }
                }
            } else {
                val alarm = remember(timeline.now.epochSecond / 60) { vm.nextAlarm() }
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(listOf(15, 30, 60, 120)) { m ->
                        QuickTile(TimeFormat.duration(ctx, m), Icons.Rounded.Timer, Modifier.width(92.dp), accent = m == 60) { vm.startQuick(m) }
                    }
                    item {
                        QuickTile(
                            alarm?.let { TimeFormat.time(ctx, Instant.ofEpochMilli(it)) } ?: stringResource(R.string.until_alarm_short),
                            Icons.Rounded.Alarm, Modifier.width(104.dp),
                            caption = stringResource(R.string.until_alarm_caption),
                        ) {
                            vm.startUntilAlarm { scope.launch { snackbar.showSnackbar(ctx.getString(R.string.no_alarm_set)) } }
                        }
                    }
                    item { QuickTile(stringResource(R.string.until_off_short), Icons.Rounded.AllInclusive, Modifier.width(104.dp)) { vm.startQuick(null) } }
                    item { QuickTile(stringResource(R.string.custom), Icons.Rounded.Tune, Modifier.width(92.dp)) { showCustomQuick = true } }
                }
            }
        }

        // ---- Salah Silence strip ----
        if (settings.prayer.enabled) {
            item(key = "prayer") {
                SectionHeader(stringResource(R.string.salah_silence))
                PrayerStrip(timeline, settings.prayer, onOpenPrayer)
            }
        }

        // ---- Schedules ----
        item(key = "sched-h") {
            SectionHeader(stringResource(R.string.schedules)) {
                if (schedules.isNotEmpty()) {
                    Text(TimeFormat.digits(ctx, schedules.size.toString()), style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary)
                }
            }
        }
        if (schedules.isEmpty()) {
            item(key = "empty") {
                EmptySchedules(onTemplate = { t -> editing = t.toSchedule(ctx); showEditor = true }, onCustom = { editing = null; showEditor = true })
            }
        } else {
            item(key = "master") {
                GroupedCard {
                    ListRow(
                        title = stringResource(R.string.auto_schedules),
                        subtitle = if (settings.masterEnabled) stringResource(R.string.auto_schedules_on) else stringResource(R.string.schedules_paused),
                        leading = { IconTile(Icons.Rounded.Bedtime, Brand.Azure) },
                        trailing = { AppSwitch(settings.masterEnabled, vm::setMaster) },
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            items(schedules.size, key = { schedules[it].id }) { i ->
                val s = schedules[i]
                ScheduleCard(
                    s = s,
                    t = timeline,
                    dimmed = !settings.masterEnabled,
                    onClick = { editing = s; showEditor = true },
                    onToggle = { vm.setEnabled(s.id, it) },
                    onSkip = { vm.skipNext(s.id) },
                    onUnskip = { vm.clearSkip(s.id) },
                    onDuplicate = { vm.duplicate(s, ctx.getString(R.string.copy_of, s.name)) },
                    onDelete = { deleteWithUndo(s) },
                )
            }
            item(key = "hint") {
                Text(
                    stringResource(R.string.schedule_hint),
                    style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textTertiary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 10.dp),
                )
            }
        }
    }

    if (showEditor) {
        ScheduleEditorSheet(
            vm = vm,
            initial = editing,
            onDismiss = { showEditor = false },
            onDelete = { s -> showEditor = false; deleteWithUndo(s) },
        )
    }
    if (showCustomQuick) {
        CustomQuickDialog(onDismiss = { showCustomQuick = false }) { minutes, mode ->
            showCustomQuick = false
            vm.startQuick(minutes, mode)
        }
    }
}

// ------------------------------------------------------------------

@Composable
private fun HeroCard(t: TimelineUi, hasAccess: Boolean, onEndNow: () -> Unit, onResume: () -> Unit, onExtend: () -> Unit) {
    val ctx = LocalContext.current
    val on = t.state != null
    val ext = AppTheme.ext
    val zone = ZoneId.systemDefault()
    val dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant()
    val arcs = t.windows.mapNotNull { w ->
        val s = (w.start.epochSecond - dayStart.epochSecond) / 86_400f
        val e = if (w.end == Instant.MAX) 1f else (w.end.epochSecond - dayStart.epochSecond) / 86_400f
        if (e <= 0f || s >= 1f) null
        else DialArc(s.coerceAtLeast(0f), e.coerceAtMost(1f), if (w.source == QuietSource.PRAYER) PrayerArc else null)
    }
    val nowFrac = (t.now.epochSecond - dayStart.epochSecond) / 86_400f
    val fg = if (on) Color.White else MaterialTheme.colorScheme.onSurface
    val fg2 = if (on) Color.White.copy(alpha = 0.75f) else ext.textSecondary

    Box(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(if (on) ext.heroOn else ext.heroOff)
            .then(if (!on && !ext.isDark) Modifier.border(0.7.dp, ext.separator, RoundedCornerShape(28.dp)) else Modifier)
            .animateContentSize()
            .padding(18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FocusDial(arcs = arcs, nowFraction = nowFrac, size = 128.dp, stroke = 12.dp, onDark = on) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Bedtime, null, tint = if (on) Brand.Cyan else MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        val remaining = t.state?.until?.let { TimeFormat.durationBetween(ctx, t.now, it) }
                        Text(
                            remaining ?: if (on) stringResource(R.string.state_on) else stringResource(R.string.state_off_short),
                            style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    val label = when {
                        !hasAccess -> stringResource(R.string.needs_access_short)
                        on -> stringResource(R.string.state_quiet_now)
                        t.pausedByUser -> stringResource(R.string.state_paused)
                        else -> stringResource(R.string.state_off)
                    }
                    Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (on) Brand.Cyan else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    val title = when {
                        t.state == null -> t.next?.let { stringResource(R.string.next_up) } ?: stringResource(R.string.all_clear)
                        t.state.primary.source == QuietSource.QUICK -> stringResource(R.string.quick_focus)
                        else -> t.state.primary.label
                    }
                    Text(title, style = MaterialTheme.typography.headlineSmall, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    val sub = when {
                        t.state != null -> buildString {
                            append(t.state.until?.let { ctx.getString(R.string.until_x, TimeFormat.time(ctx, it)) } ?: ctx.getString(R.string.until_off))
                            append(" · ")
                            append(modeLabel(ctx, t.state.mode))
                        }
                        t.next != null -> ctx.getString(
                            R.string.next_x_at_y_in_z, t.next.label, TimeFormat.time(ctx, t.next.start),
                            TimeFormat.durationBetween(ctx, t.now, t.next.start),
                        )
                        else -> ctx.getString(R.string.nothing_planned_long)
                    }
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = fg2)
                }
            }
            if (hasAccess && (on || t.pausedByUser)) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (on) {
                        if (t.state?.primary?.source == QuietSource.QUICK && t.state.until != null) {
                            HeroButton(stringResource(R.string.action_plus_15), on, Modifier.weight(1f), onExtend)
                        }
                        HeroButton(stringResource(R.string.action_turn_off_now), on, Modifier.weight(1f), onEndNow)
                    } else {
                        HeroButton(stringResource(R.string.resume_schedule), false, Modifier.weight(1f), onResume)
                    }
                }
            }
        }
    }
}

private val PrayerArc = Color(0xFF34D399)

@Composable
private fun HeroButton(text: String, onDark: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val i = remember { MutableInteractionSource() }
    Box(
        modifier.pressScale(i).height(44.dp).clip(RoundedCornerShape(14.dp))
            .background(if (onDark) Color.White.copy(alpha = 0.16f) else AppTheme.ext.accentFill)
            .clickable(interactionSource = i, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    caption: String? = null,
    onClick: () -> Unit,
) {
    val i = remember { MutableInteractionSource() }
    Column(
        modifier.pressScale(i).clip(RoundedCornerShape(20.dp))
            .background(if (accent) AppTheme.ext.accentFill else AppTheme.ext.card)
            .clickable(interactionSource = i, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Icon(icon, null, tint = if (accent) Color.White else MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(12.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = if (accent) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 1)
        if (caption != null) {
            Text(caption, style = MaterialTheme.typography.labelSmall, color = if (accent) Color.White.copy(0.8f) else AppTheme.ext.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun Banner(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, text: String, action: String, onAction: () -> Unit) {
    GroupedCard(Modifier.padding(top = 8.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(AppTheme.ext.accentFill).clickable(onClick = onAction)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text(action, color = Color.White, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScheduleCard(
    s: DndSchedule,
    t: TimelineUi,
    dimmed: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onUnskip: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val dismiss = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismiss.currentValue) {
        if (dismiss.currentValue == SwipeToDismissBoxValue.EndToStart) onDelete()
    }
    val active = t.state?.primary?.scheduleId == s.id ||
        (t.state != null && t.windows.any { it.scheduleId == s.id && t.now in it })
    val skipped = s.skipUntil > System.currentTimeMillis()

    SwipeToDismissBox(
        state = dismiss,
        enableDismissFromStartToEnd = false,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
        backgroundContent = {
            Box(
                Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(22.dp)).background(AppTheme.ext.danger),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = Color.White, modifier = Modifier.padding(end = 24.dp)) }
        },
    ) {
        Box {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AppTheme.ext.card)
                    .then(if (active) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp)) else Modifier)
                    .combinedClickableCompat(onClick = onClick, onLongClick = { menu = true })
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(scheduleIcon(s.icon), scheduleColor(s.color).copy(alpha = if (s.isEnabled && !dimmed) 1f else 0.45f), size = 42.dp, corner = 12.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (active) {
                                Spacer(Modifier.width(8.dp))
                                Pill(stringResource(R.string.state_on), MaterialTheme.colorScheme.primary)
                            }
                        }
                        Text(
                            "${TimeFormat.time(ctx, s.startHour, s.startMinute)} – ${TimeFormat.time(ctx, s.endHour, s.endMinute)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (s.isEnabled) MaterialTheme.colorScheme.onSurface else AppTheme.ext.textSecondary,
                        )
                        Text(
                            TimeFormat.daysSummary(ctx, s.dayOfWeekSet) + " · " + modeLabel(ctx, s.focusMode),
                            style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AppSwitch(s.isEnabled, onToggle)
                }
                AnimatedVisibility(skipped) {
                    Row(
                        Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(AppTheme.ext.groupedBackground)
                            .clickable(onClick = onUnskip).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.SkipNext, null, tint = AppTheme.ext.warning, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.skipping_next_tap_undo), style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary)
                    }
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (skipped) DropdownMenuItem(text = { Text(stringResource(R.string.dont_skip)) }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, null) }, onClick = { menu = false; onUnskip() })
                else DropdownMenuItem(text = { Text(stringResource(R.string.skip_next)) }, leadingIcon = { Icon(Icons.Rounded.SkipNext, null) }, enabled = s.isEnabled, onClick = { menu = false; onSkip() })
                DropdownMenuItem(text = { Text(stringResource(R.string.duplicate)) }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menu = false; onDuplicate() })
                DropdownMenuItem(text = { Text(stringResource(R.string.delete), color = AppTheme.ext.danger) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = AppTheme.ext.danger) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit, onLongClick: () -> Unit) =
    this.then(Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick))

@Composable
private fun Pill(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PrayerStrip(t: TimelineUi, cfg: com.emtiaj.dndscheduler.engine.PrayerConfig, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val today = remember(t.now.epochSecond / 3600, cfg) { PrayerSilence.times(cfg, LocalDate.now()) }
    val nowLocal = java.time.LocalTime.now()
    val nextPrayer = today.times.entries.firstOrNull { it.value.isAfter(nowLocal) }?.key
    GroupedCard(Modifier.clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            today.times.forEach { (p, time) ->
                val isNext = p == nextPrayer
                val enabled = p in cfg.enabledPrayers
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.Mosque, null, modifier = Modifier.size(16.dp),
                        tint = if (enabled) (if (isNext) MaterialTheme.colorScheme.primary else AppTheme.ext.textSecondary) else AppTheme.ext.textTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(com.emtiaj.dndscheduler.engine.FocusEngine.prayerLabel(ctx, p, false), style = MaterialTheme.typography.labelSmall,
                        color = if (isNext) MaterialTheme.colorScheme.primary else AppTheme.ext.textSecondary, maxLines = 1)
                    Text(TimeFormat.compactTime(ctx, time), style = MaterialTheme.typography.labelLarge,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else AppTheme.ext.textTertiary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EmptySchedules(onTemplate: (ScheduleTemplates.Template) -> Unit, onCustom: () -> Unit) {
    val ctx = LocalContext.current
    GroupedCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(Brand.gradient), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Bedtime, null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.empty_text), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        ScheduleTemplates.all.take(4).forEachIndexed { i, t ->
            if (i > 0) RowDivider()
            ListRow(
                title = stringResource(t.nameRes),
                subtitle = "${TimeFormat.time(ctx, t.startH, t.startM)} – ${TimeFormat.time(ctx, t.endH, t.endM)} · " +
                    TimeFormat.daysSummary(ctx, DndSchedule.parseDays(t.days)),
                leading = { IconTile(scheduleIcon(t.icon), scheduleColor(t.color)) },
                trailing = { Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary) },
                onClick = { onTemplate(t) },
            )
        }
        RowDivider()
        ListRow(title = stringResource(R.string.custom_schedule), titleColor = MaterialTheme.colorScheme.primary,
            leading = { IconTile(Icons.Rounded.Tune, Brand.Azure) }, onClick = onCustom)
    }
}

@Composable
private fun CustomQuickDialog(onDismiss: () -> Unit, onStart: (Int, FocusMode) -> Unit) {
    val ctx = LocalContext.current
    var hours by remember { mutableStateOf(0) }
    var minutes by remember { mutableStateOf(45) }
    var mode by remember { mutableStateOf(FocusMode.PRIORITY) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.ext.card,
        title = { Text(stringResource(R.string.custom_quick_title)) },
        text = {
            Column {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(AppTheme.ext.groupedBackground))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        com.emtiaj.dndscheduler.ui.components.WheelPicker((0..12).map { TimeFormat.digits(ctx, it.toString()) }, hours, { hours = it }, cyclic = false)
                        Text(stringResource(R.string.unit_h), style = MaterialTheme.typography.titleMedium)
                        com.emtiaj.dndscheduler.ui.components.WheelPicker((0..55 step 5).map { TimeFormat.digits(ctx, "%02d".format(it)) }, minutes / 5, { minutes = it * 5 })
                        Text(stringResource(R.string.unit_m), style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(14.dp))
                com.emtiaj.dndscheduler.ui.components.SegmentedControl(
                    options = FocusMode.entries.map { modeLabel(ctx, it, short = true) },
                    selected = mode.ordinal, onSelect = { mode = FocusMode.entries[it] },
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = { onStart((hours * 60 + minutes).coerceAtLeast(5), mode) },
            ) { Text(stringResource(R.string.start)) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
