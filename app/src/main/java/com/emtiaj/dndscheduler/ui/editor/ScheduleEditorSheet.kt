package com.emtiaj.dndscheduler.ui.editor

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.DayPicker
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.components.SegmentedControl
import com.emtiaj.dndscheduler.ui.components.WheelTimePicker
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.ScheduleColors
import com.emtiaj.dndscheduler.ui.theme.ScheduleIcons
import com.emtiaj.dndscheduler.ui.theme.scheduleColor
import com.emtiaj.dndscheduler.ui.theme.scheduleIcon
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import com.emtiaj.dndscheduler.ui.util.modeDescription
import com.emtiaj.dndscheduler.ui.util.modeLabel
import kotlinx.coroutines.launch
import java.time.DayOfWeek

object ScheduleTemplates {
    data class Template(
        val key: String, @param:StringRes val nameRes: Int, val startH: Int, val startM: Int, val endH: Int, val endM: Int,
        val days: String, val mode: FocusMode, val icon: String, val color: Int,
    ) {
        fun toSchedule(ctx: Context) = DndSchedule(
            name = ctx.getString(nameRes), startHour = startH, startMinute = startM, endHour = endH, endMinute = endM,
            days = days, mode = mode.id, icon = icon, color = color,
        )
    }

    val all = listOf(
        Template("sleep", R.string.tpl_sleep, 23, 0, 6, 30, DndSchedule.ALL_DAYS, FocusMode.PRIORITY, "moon", 1),
        Template("work", R.string.tpl_work, 9, 0, 17, 0, DndSchedule.WEEKDAYS_BD, FocusMode.PRIORITY, "work", 0),
        Template("study", R.string.tpl_study, 19, 0, 21, 0, DndSchedule.ALL_DAYS, FocusMode.ALARMS, "book", 2),
        Template("jumuah", R.string.tpl_jumuah, 12, 45, 14, 0, "5", FocusMode.SILENCE, "mosque", 5),
        Template("family", R.string.tpl_family, 20, 0, 22, 0, DndSchedule.ALL_DAYS, FocusMode.PRIORITY, "meal", 3),
        Template("gym", R.string.tpl_gym, 18, 0, 19, 0, "6,1,3", FocusMode.ALARMS, "fitness", 4),
        Template("meeting", R.string.tpl_meeting, 10, 0, 11, 0, DndSchedule.WEEKDAYS_BD, FocusMode.PRIORITY, "meeting", 6),
        Template("movie", R.string.tpl_movie, 21, 0, 23, 30, "4,5", FocusMode.SILENCE, "movie", 7),
    )
}

private val WeekOrderBd = listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
private val WeekOrderMon = DayOfWeek.entries

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditorSheet(
    vm: MainViewModel,
    initial: DndSchedule?,
    onDismiss: () -> Unit,
    onDelete: (DndSchedule) -> Unit,
) {
    val ctx = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val isNew = initial == null || initial.id == 0L
    val seed = initial ?: ScheduleTemplates.all[0].toSchedule(ctx).copy(name = "")

    var name by remember { mutableStateOf(seed.name) }
    var startH by remember { mutableIntStateOf(seed.startHour) }
    var startM by remember { mutableIntStateOf(seed.startMinute) }
    var endH by remember { mutableIntStateOf(seed.endHour) }
    var endM by remember { mutableIntStateOf(seed.endMinute) }
    var days by remember { mutableStateOf(seed.dayOfWeekSet) }
    var mode by remember { mutableStateOf(seed.focusMode) }
    var icon by remember { mutableStateOf(seed.icon) }
    var color by remember { mutableIntStateOf(seed.color) }
    var expanded by remember { mutableStateOf<Int?>(null) } // 0 = start, 1 = end
    var templateKey by remember { mutableStateOf<String?>(null) }

    val is24 = DateFormat.is24HourFormat(ctx)
    val bangla = TimeFormat.isBangla(ctx)
    val weekOrder = if (bangla || java.util.Locale.getDefault().country == "BD") WeekOrderBd else WeekOrderMon

    fun current() = (initial ?: DndSchedule(name = "", startHour = 0, startMinute = 0, endHour = 0, endMinute = 0)).copy(
        name = name.trim().ifEmpty { ctx.getString(R.string.untitled_schedule) },
        startHour = startH, startMinute = startM, endHour = endH, endMinute = endM,
        days = DndSchedule.formatDays(days), mode = mode.id, icon = icon, color = color,
        isEnabled = initial?.isEnabled ?: true,
    )
    val conflicts = remember(startH, startM, endH, endM, days) { vm.conflicts(current()) }

    fun close() = scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = AppTheme.ext.groupedBackground,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            // iOS-style sheet bar
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { close() }) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.bodyLarge) }
                Text(
                    stringResource(if (isNew) R.string.new_schedule else R.string.edit_schedule),
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                TextButton(onClick = { vm.saveSchedule(current()); close() }, enabled = days.isNotEmpty()) {
                    Text(stringResource(R.string.save), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                if (isNew) {
                    SectionHeader(stringResource(R.string.start_from_template))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ScheduleTemplates.all) { t ->
                            val sel = templateKey == t.key
                            Row(
                                Modifier.clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else AppTheme.ext.card)
                                    .then(if (sel) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                                    .clickable {
                                        templateKey = t.key
                                        name = ctx.getString(t.nameRes); startH = t.startH; startM = t.startM; endH = t.endH; endM = t.endM
                                        days = DndSchedule.parseDays(t.days); mode = t.mode; icon = t.icon; color = t.color
                                    }
                                    .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconTile(scheduleIcon(t.icon), scheduleColor(t.color), size = 26.dp, corner = 7.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(t.nameRes), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Name + preview
                SectionHeader(stringResource(R.string.name))
                GroupedCard {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(scheduleIcon(icon), scheduleColor(color), size = 36.dp, corner = 10.dp)
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.weight(1f)) {
                            if (name.isEmpty()) Text(stringResource(R.string.name_hint), style = MaterialTheme.typography.bodyLarge, color = AppTheme.ext.textTertiary)
                            BasicTextField(
                                value = name, onValueChange = { name = it.take(40) }, singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Time
                SectionHeader(stringResource(R.string.time))
                GroupedCard {
                    TimeRow(stringResource(R.string.starts), TimeFormat.time(ctx, startH, startM), expanded == 0) { expanded = if (expanded == 0) null else 0 }
                    AnimatedVisibility(expanded == 0) {
                        WheelTimePicker(startH, startM, is24, ctx.getString(R.string.am) to ctx.getString(R.string.pm), { TimeFormat.digits(ctx, it) },
                            onChange = { h, m -> startH = h; startM = m }, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    RowDivider(16.dp)
                    TimeRow(stringResource(R.string.ends), TimeFormat.time(ctx, endH, endM), expanded == 1) { expanded = if (expanded == 1) null else 1 }
                    AnimatedVisibility(expanded == 1) {
                        WheelTimePicker(endH, endM, is24, ctx.getString(R.string.am) to ctx.getString(R.string.pm), { TimeFormat.digits(ctx, it) },
                            onChange = { h, m -> endH = h; endM = m }, modifier = Modifier.padding(bottom = 8.dp))
                    }
                }
                val dur = current().durationMinutes
                SectionFooter(
                    TimeFormat.duration(ctx, dur) + if (current().crossesMidnight && dur < 24 * 60) " · " + ctx.getString(R.string.ends_next_day) else ""
                )

                // Repeat
                SectionHeader(stringResource(R.string.repeat))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        DayPicker(
                            days = weekOrder,
                            label = { TimeFormat.dayLetter(ctx, it) },
                            isSelected = { it in days },
                            onToggle = { d -> days = if (d in days) days - d else days + d },
                        )
                        Spacer(Modifier.height(14.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PresetChip(stringResource(R.string.days_every_day), days.size == 7) { days = DayOfWeek.entries.toSet() }
                            PresetChip(stringResource(R.string.days_sun_thu), days == DndSchedule.parseDays(DndSchedule.WEEKDAYS_BD)) { days = DndSchedule.parseDays(DndSchedule.WEEKDAYS_BD) }
                            PresetChip(stringResource(R.string.days_weekdays), days == DndSchedule.parseDays(DndSchedule.WEEKDAYS_INTL)) { days = DndSchedule.parseDays(DndSchedule.WEEKDAYS_INTL) }
                            PresetChip(stringResource(R.string.days_fri_sat), days == setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)) { days = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY) }
                        }
                    }
                }
                if (days.isEmpty()) SectionFooter(stringResource(R.string.pick_a_day))

                // Mode
                SectionHeader(stringResource(R.string.how_quiet))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        SegmentedControl(FocusMode.entries.map { modeLabel(ctx, it, short = true) }, mode.ordinal, { mode = FocusMode.entries[it] })
                        Spacer(Modifier.height(10.dp))
                        Text(modeDescription(ctx, mode), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                    }
                }

                // Look
                SectionHeader(stringResource(R.string.icon_and_color))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            ScheduleColors.forEachIndexed { i, c ->
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape).background(c).clickable { color = i },
                                    contentAlignment = Alignment.Center,
                                ) { if (i == color) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 5) {
                            ScheduleIcons.forEach { (key, vec) ->
                                val sel = key == icon
                                val bg by animateColorAsState(if (sel) scheduleColor(color) else AppTheme.ext.groupedBackground, label = "ic")
                                Box(
                                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(bg).clickable { icon = key },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(vec, null, tint = if (sel) Color.White else AppTheme.ext.textSecondary) }
                            }
                        }
                    }
                }

                if (conflicts.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    GroupedCard {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = AppTheme.ext.warning)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                ctx.getString(R.string.overlaps_with, conflicts.joinToString(", ") { it.name }),
                                style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary,
                            )
                        }
                    }
                }

                if (!isNew) {
                    Spacer(Modifier.height(24.dp))
                    GroupedCard {
                        ListRow(title = stringResource(R.string.delete_schedule), titleColor = AppTheme.ext.danger, onClick = { onDelete(initial!!) })
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun TimeRow(label: String, value: String, expanded: Boolean, onClick: () -> Unit) {
    ListRow(
        title = label,
        trailing = {
            Box(
                Modifier.clip(RoundedCornerShape(10.dp))
                    .background(if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else AppTheme.ext.groupedBackground)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(value, style = MaterialTheme.typography.titleMedium, color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun PresetChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) MaterialTheme.colorScheme.primary else AppTheme.ext.groupedBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
    }
}
