package com.emtiaj.dndscheduler.ui.insights

import com.emtiaj.dndscheduler.ui.components.enterOnce
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import com.emtiaj.dndscheduler.ui.theme.ScheduleColors
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayTotal(val date: LocalDate, val minutes: Int)

/** Splits sessions across midnight so each day gets its own share. */
fun dailyTotals(usage: List<DndUsage>, days: Int, zone: ZoneId = ZoneId.systemDefault()): List<DayTotal> {
    val today = LocalDate.now(zone)
    return (days - 1 downTo 0).map { back ->
        val d = today.minusDays(back.toLong())
        val s = d.atStartOfDay(zone).toInstant().toEpochMilli()
        val e = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val ms = usage.sumOf { u -> (minOf(u.endTimeMillis, e) - maxOf(u.startTimeMillis, s)).coerceAtLeast(0) }
        DayTotal(d, (ms / 60_000).toInt())
    }
}

@Composable
fun InsightsScreen(vm: MainViewModel, padding: PaddingValues) {
    val ctx = LocalContext.current
    val usage by vm.usage.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }

    val week = remember(usage) { dailyTotals(usage, 7) }
    val prevWeek = remember(usage) { dailyTotals(usage, 14).take(7) }
    val weekMin = week.sumOf { it.minutes }
    val prevMin = prevWeek.sumOf { it.minutes }
    val weekStart = week.first().date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val weekUsage = usage.filter { it.endTimeMillis >= weekStart }
    val longest = weekUsage.maxOfOrNull { it.durationMillis }?.let { (it / 60_000).toInt() } ?: 0
    val streak = remember(usage) { dailyTotals(usage, 35).reversed().let { l ->
        // today may still be empty; count from yesterday in that case
        val list = if (l.first().minutes == 0) l.drop(1) else l
        list.takeWhile { it.minutes >= 30 }.size
    } }

    LargeTitleList(title = stringResource(R.string.insights_title), subtitle = stringResource(R.string.last_7_days), contentPadding = padding) {
        if (usage.isEmpty()) item(key = "empty") {
            // A friendly start instead of a page of zeros.
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(AppTheme.ext.card).padding(20.dp).testTag("insights-empty"),
            ) {
                com.emtiaj.dndscheduler.ui.components.IconTile(Icons.Rounded.Bedtime, MaterialTheme.colorScheme.primary, size = 40.dp, corner = 12.dp)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.ux_insights_empty_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.ux_insights_empty_text), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
            }
        }
        item {
            // The numbers count up and the tiles lift in one after another.
            val g = com.emtiaj.dndscheduler.ui.components.rememberGrow(900)
            fun up(v: Int) = (v * g).toInt()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Icons.Rounded.Bedtime, stringResource(R.string.stat_quiet_time), TimeFormat.duration(ctx, up(weekMin)), trendText(ctx, weekMin, prevMin),
                        Modifier.weight(1f).enterOnce("ins-1", 0))
                    StatTile(Icons.Rounded.Schedule, stringResource(R.string.stat_daily_avg), TimeFormat.duration(ctx, up(weekMin / 7)), null,
                        Modifier.weight(1f).enterOnce("ins-2", 1))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Icons.Rounded.Timer, stringResource(R.string.stat_longest), TimeFormat.duration(ctx, up(longest)), null,
                        Modifier.weight(1f).enterOnce("ins-3", 2))
                    StatTile(Icons.Rounded.LocalFireDepartment, stringResource(R.string.stat_streak),
                        TimeFormat.digits(ctx, ctx.resources.getQuantityString(R.plurals.days_count, up(streak), up(streak))), stringResource(R.string.streak_hint),
                        Modifier.weight(1f).enterOnce("ins-4", 3))
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.this_week))
            GroupedCard {
                WeekChart(week, Modifier.padding(16.dp))
            }
        }

        item {
            val bySource = weekUsage.groupBy { it.kind }.mapValues { (_, v) -> (v.sumOf { it.durationMillis } / 60_000).toInt() }
            SectionHeader(stringResource(R.string.where_it_came_from))
            GroupedCard {
                val rows = listOf(
                    Triple(DndUsage.KIND_SCHEDULE, R.string.src_schedules, Icons.Rounded.Schedule),
                    Triple(DndUsage.KIND_QUICK, R.string.quick_focus, Icons.Rounded.Timer),
                    Triple(DndUsage.KIND_PRAYER, R.string.salah_silence, Icons.Rounded.Mosque),
                    Triple(DndUsage.KIND_TIMER, R.string.focus_timer, Icons.Rounded.HourglassBottom),
                    Triple(DndUsage.KIND_CALENDAR, R.string.meetings, Icons.Rounded.Event),
                    Triple(DndUsage.KIND_CHARGING, R.string.charging_sleep, Icons.Rounded.Bolt),
                    Triple(DndUsage.KIND_PLACE, R.string.mosque_auto_switch, Icons.Rounded.Mosque),
                    Triple(DndUsage.KIND_DRIVING, R.string.driving_label, Icons.Rounded.DirectionsCar),
                    Triple(DndUsage.KIND_SLEEP_WATCH, R.string.sleep_watch_section, Icons.Rounded.Bedtime),
                ).filterIndexed { i, (kind, _, _) -> i < 3 || (bySource[kind] ?: 0) > 0 } // newer sources show once used
                val total = bySource.values.sum().coerceAtLeast(1)
                rows.forEachIndexed { i, (kind, label, icon) ->
                    if (i > 0) RowDivider(16.dp)
                    val m = bySource[kind] ?: 0
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(TimeFormat.duration(ctx, m), style = MaterialTheme.typography.labelLarge, color = AppTheme.ext.textSecondary)
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(AppTheme.ext.groupedBackground)) {
                            Box(Modifier.fillMaxWidth(m / total.toFloat()).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Brand.gradient))
                        }
                    }
                }
            }
        }

        val top = weekUsage.filter { it.label.isNotBlank() }.groupBy { it.label }
            .mapValues { (_, v) -> (v.sumOf { it.durationMillis } / 60_000).toInt() }
            .entries.sortedByDescending { it.value }.take(5)
        if (top.isNotEmpty()) {
            item {
                SectionHeader(stringResource(R.string.top_focus))
                GroupedCard {
                    top.forEachIndexed { i, (label, m) ->
                        if (i > 0) RowDivider(16.dp)
                        val shown = if (label == "Quick Focus") stringResource(R.string.quick_focus) else label
                        ListRow(title = shown, leading = {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(ScheduleColors[i % ScheduleColors.size]))
                        }, trailing = { Text(TimeFormat.duration(ctx, m), style = MaterialTheme.typography.labelLarge, color = AppTheme.ext.textSecondary) })
                    }
                }
            }
        }

        item {
            SectionFooter(stringResource(R.string.insights_footer))
            Spacer(Modifier.height(16.dp))
            GroupedCard {
                ListRow(title = stringResource(R.string.reset_history), titleColor = AppTheme.ext.danger, onClick = { confirmReset = true })
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = AppTheme.ext.card,
            title = { Text(stringResource(R.string.reset_history_q)) },
            text = { Text(stringResource(R.string.reset_history_text)) },
            confirmButton = { TextButton(onClick = { vm.clearHistory(); confirmReset = false }) { Text(stringResource(R.string.reset), color = AppTheme.ext.danger) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun trendText(ctx: android.content.Context, now: Int, before: Int): String? {
    if (before <= 0 || now <= 0) return null
    val pct = ((now - before) * 100f / before).toInt()
    return TimeFormat.digits(ctx, if (pct >= 0) ctx.getString(R.string.trend_up, pct) else ctx.getString(R.string.trend_down, -pct))
}

@Composable
private fun StatTile(icon: ImageVector, label: String, value: String, foot: String?, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(AppTheme.ext.card).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary, maxLines = 1)
        }
        Spacer(Modifier.height(10.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        if (foot != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(foot, style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textTertiary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun WeekChart(week: List<DayTotal>, modifier: Modifier) {
    val ctx = LocalContext.current
    val max = (week.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(60)
    val track = AppTheme.ext.groupedBackground
    val todayColor = MaterialTheme.colorScheme.primary
    val grow = com.emtiaj.dndscheduler.ui.components.rememberGrow(1_000)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val n = week.size
            val gap = size.width * 0.06f
            val bw = (size.width - gap * (n - 1)) / n
            week.forEachIndexed { i, d ->
                val x = i * (bw + gap)
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), CornerRadius(bw / 2.6f))
                val h = size.height * (d.minutes / max.toFloat()) * com.emtiaj.dndscheduler.ui.components.stagger(grow, i, n)
                if (h > 0) {
                    val brush = if (i == n - 1) Brush.verticalGradient(listOf(Brand.Cyan, todayColor), startY = size.height - h, endY = size.height)
                    else Brush.verticalGradient(listOf(Brand.Sky, Brand.Cobalt), startY = size.height - h, endY = size.height)
                    drawRoundRect(brush, Offset(x, size.height - h), Size(bw, h.coerceAtLeast(bw / 1.3f)), CornerRadius(bw / 2.6f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            week.forEachIndexed { i, d ->
                Text(
                    TimeFormat.dayShort(ctx, d.date.dayOfWeek),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == week.lastIndex) MaterialTheme.colorScheme.primary else AppTheme.ext.textSecondary,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            ctx.getString(R.string.chart_scale, TimeFormat.duration(ctx, max)),
            style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textTertiary,
        )
    }
}

@Suppress("unused")
private fun Instant.toLocalDate(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()
