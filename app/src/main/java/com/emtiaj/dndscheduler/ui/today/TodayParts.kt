package com.emtiaj.dndscheduler.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.AppSettings
import com.emtiaj.dndscheduler.engine.FocusTimer
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.PillButton
import com.emtiaj.dndscheduler.ui.components.pressScale
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** "Good morning" and friends, by the clock. */
fun greetingRes(t: LocalTime): Int = when (t.hour) {
    in 4..11 -> R.string.greet_morning
    in 12..16 -> R.string.greet_afternoon
    in 17..20 -> R.string.greet_evening
    else -> R.string.greet_night
}

/**
 * Quick start: a wide Quick Focus card with durations right on it, and three
 * smaller tiles for the focus timer, "until my alarm" and a vacation pause.
 */
@Composable
fun QuickStartSection(
    modifier: Modifier = Modifier,
    alarm: Long?,
    timerLabel: String,
    onMinutes: (Int?) -> Unit,
    onCustom: () -> Unit,
    onTimer: () -> Unit,
    onAlarm: () -> Unit,
    onVacation: () -> Unit,
) {
    val ctx = LocalContext.current
    Column(Modifier.padding(horizontal = 16.dp).then(modifier)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(AppTheme.ext.card).padding(vertical = 14.dp),
        ) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Brand.Azure.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Timer, null, tint = Brand.Azure, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.quick_focus), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.quick_focus_sub), style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyRow(
                Modifier.testTag("quick-row"),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15, 30, 60, 120).forEach { m ->
                    item { DurationChip(TimeFormat.duration(ctx, m), accent = m == 60, tag = TodayTags.QUICK_PREFIX + m) { onMinutes(m) } }
                }
                item { DurationChip(null, icon = Icons.Rounded.AllInclusive, desc = stringResource(R.string.until_off_short), tag = TodayTags.QUICK_PREFIX + "open") { onMinutes(null) } }
                item { DurationChip(null, icon = Icons.Rounded.Tune, desc = stringResource(R.string.custom), tag = TodayTags.QUICK_PREFIX + "custom", onClick = onCustom) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile(Icons.Rounded.Timer, stringResource(R.string.focus_timer_short), timerLabel, Color(0xFFE08A00), Modifier.weight(1f), TodayTags.TIMER, onTimer)
            ActionTile(
                Icons.Rounded.Alarm, stringResource(R.string.until_alarm_title),
                alarm?.let { TimeFormat.time(ctx, Instant.ofEpochMilli(it)) } ?: stringResource(R.string.no_alarm_short),
                Color(0xFF5B5BD6), Modifier.weight(1f), TodayTags.QUICK_PREFIX + "alarm", onAlarm,
            )
            ActionTile(Icons.Rounded.BeachAccess, stringResource(R.string.vacation), stringResource(R.string.vacation_sub), Color(0xFF0E9FA0), Modifier.weight(1f), TodayTags.VACATION, onVacation)
        }
    }
}

@Composable
private fun DurationChip(label: String?, accent: Boolean = false, icon: ImageVector? = null, desc: String? = null, tag: String, onClick: () -> Unit) {
    val i = remember { MutableInteractionSource() }
    val view = com.emtiaj.dndscheduler.ui.components.rememberHapticView()
    Box(
        Modifier.pressScale(i).heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp))
            .background(if (accent) AppTheme.ext.accentFill else AppTheme.ext.groupedBackground)
            .clickable(interactionSource = i, indication = null, role = Role.Button, onClick = { com.emtiaj.dndscheduler.ui.components.Haptics.tick(view); onClick() })
            .testTag(tag)
            .then(if (desc != null) Modifier.semantics { contentDescription = desc } else Modifier)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        else Text(label.orEmpty(), style = MaterialTheme.typography.labelLarge, color = if (accent) Color.White else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ActionTile(icon: ImageVector, title: String, sub: String, color: Color, modifier: Modifier, tag: String, onClick: () -> Unit) {
    val i = remember { MutableInteractionSource() }
    val view = com.emtiaj.dndscheduler.ui.components.rememberHapticView()
    Column(
        modifier.pressScale(i).clip(RoundedCornerShape(20.dp)).background(AppTheme.ext.card)
            .clickable(interactionSource = i, indication = null, role = Role.Button, onClick = { com.emtiaj.dndscheduler.ui.components.Haptics.tick(view); onClick() })
            .testTag(tag)
            .padding(12.dp),
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Small reminders of what is set up to happen on its own. */
@Composable
fun StatusChips(s: AppSettings, now: Instant, onVacation: () -> Unit, onOpenAutomations: () -> Unit) {
    val ctx = LocalContext.current
    val chips = buildList {
        if (s.vacationUntil > now.toEpochMilli()) {
            val day = Instant.ofEpochMilli(s.vacationUntil).atZone(ZoneId.systemDefault()).toLocalDate()
            add(Triple(Icons.Rounded.BeachAccess, ctx.getString(R.string.chip_vacation, TimeFormat.dayShort(ctx, day.dayOfWeek) + " " + TimeFormat.number(ctx, day.dayOfMonth)), onVacation))
        }
        if (s.charging.enabled) add(Triple(Icons.Rounded.Bolt, ctx.getString(R.string.chip_charging, TimeFormat.time(ctx, s.charging.startMinute / 60, s.charging.startMinute % 60)), onOpenAutomations))
        if (s.calendar.enabled) add(Triple(Icons.Rounded.Event, ctx.getString(R.string.chip_meetings), onOpenAutomations))
    }
    if (chips.isEmpty()) return
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)) {
        chips.forEach { (icon, text, click) ->
            item {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(AppTheme.ext.card).clickable(role = Role.Button, onClick = click)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(text, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/** Live card while the focus timer runs. */
@Composable
fun TimerCard(timer: FocusTimer, now: Instant, onStop: () -> Unit) {
    val ctx = LocalContext.current
    val phase = timer.phaseAt(now) ?: return
    val left = (phase.endsAt.epochSecond - now.epochSecond).coerceAtLeast(0)
    val frac = 1f - left.toFloat() / phase.lengthSeconds.coerceAtLeast(1)
    val color = if (phase.working) Color(0xFFE08A00) else Color(0xFF12A150)
    GroupedCard(Modifier.padding(top = 4.dp).testTag("timer-card")) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 6.dp.toPx()
                    val r = Size(size.width - sw, size.height - sw)
                    drawArc(color.copy(alpha = 0.16f), -90f, 360f, false, Offset(sw / 2, sw / 2), r, style = Stroke(sw))
                    drawArc(color, -90f, 360f * frac, false, Offset(sw / 2, sw / 2), r, style = Stroke(sw, cap = StrokeCap.Round))
                }
                Text(TimeFormat.countdown(ctx, now, phase.endsAt), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (phase.working) R.string.timer_focus_round else R.string.timer_break_round,
                        TimeFormat.number(ctx, phase.round), TimeFormat.number(ctx, timer.rounds)),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(if (phase.working) R.string.timer_focus_text else R.string.timer_break_text, TimeFormat.time(ctx, phase.endsAt)),
                    style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(timer.rounds) { i ->
                        val done = i + 1 < phase.round || (i + 1 == phase.round && !phase.working)
                        val current = i + 1 == phase.round && phase.working
                        Box(
                            Modifier.width(22.dp).height(5.dp).clip(RoundedCornerShape(3.dp))
                                .background(if (done || current) color.copy(alpha = if (current) 0.55f else 1f) else AppTheme.ext.separator)
                        )
                    }
                }
            }
            PillButton(stringResource(R.string.action_stop), onStop, color = AppTheme.ext.danger, tag = TodayTags.TIMER_STOP)
        }
    }
}

/** Google Play has a newer version (in-app update, flexible flow). */
@Composable
fun UpdateCard(downloaded: Boolean, onUpdate: () -> Unit) {
    GroupedCard(Modifier.padding(top = 4.dp, bottom = 4.dp).border(1.dp, Brand.Azure.copy(alpha = 0.35f), RoundedCornerShape(22.dp)).testTag("update-card")) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Brand.Azure.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = Brand.Azure)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (downloaded) R.string.update_ready_title else R.string.update_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(if (downloaded) R.string.update_ready_text else R.string.update_text), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            PillButton(stringResource(if (downloaded) R.string.restart else R.string.update), onUpdate)
        }
    }
}

/** Pick the day schedules come back. Prayers can keep running. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VacationDialog(current: Long, keepPrayer: Boolean, onDismiss: () -> Unit, onSet: (Long, Boolean) -> Unit) {
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val initial = if (current > 0) Instant.ofEpochMilli(current).atZone(zone).toLocalDate().minusDays(1) else today.plusDays(6)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(today)
        },
    )
    var keep by remember { mutableStateOf(keepPrayer) }
    // Own dialog rather than DatePickerDialog, so the "keep Salah" switch sits cleanly under the calendar.
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 24.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(AppTheme.ext.card)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(top = 20.dp, bottom = 8.dp),
        ) {
            Text(stringResource(R.string.vacation_until), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
            Text(stringResource(R.string.vacation_off_sub), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            DatePicker(
                state = state, title = null, headline = null, showModeToggle = false,
                colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = AppTheme.ext.card),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.keep_salah), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.keep_salah_sub), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                }
                AppSwitch(keep, { keep = it }, label = stringResource(R.string.keep_salah))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                if (current > 0) TextButton(onClick = { onSet(0, keep) }) { Text(stringResource(R.string.resume_now)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                TextButton(onClick = {
                    val picked = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() } ?: return@TextButton
                    // Paused through the whole of the last day; schedules return the next morning.
                    onSet(picked.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), keep)
                }, modifier = Modifier.testTag("vacation-confirm")) { Text(stringResource(R.string.pause_schedules)) }
            }
        }
    }
}
