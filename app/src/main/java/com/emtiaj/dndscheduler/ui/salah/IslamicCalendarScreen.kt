package com.emtiaj.dndscheduler.ui.salah

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.Hijri
import com.emtiaj.dndscheduler.engine.IslamicCalendar
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

private val Gold = Color(0xFFE9B949)

/** The first Gregorian day of the Hijri month that [date] falls in. */
fun hijriMonthStart(cfg: PrayerConfig, date: LocalDate): LocalDate {
    var d = date
    while (cfg.hijri(d).day != 1) d = d.minusDays(1)
    return d
}

@Composable
fun IslamicCalendarScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cfg = settings.prayer
    val today = remember { LocalDate.now(cfg.zone) }
    var offset by remember { mutableIntStateOf(0) }
    var version by remember { mutableIntStateOf(0) }
    val cal = remember(version) { IslamicCalendar.settings(ctx) }
    val upcoming = remember(cfg.hijriOffset) { IslamicCalendar.upcoming(cfg, today, 10) }

    fun set(s: IslamicCalendar.Settings) { IslamicCalendar.setSettings(ctx, s); version++; scope.launch { FocusEngine.reconcile(ctx, "calendar") } }

    LargeTitleList(title = stringResource(R.string.cal_title), onBack = onBack, backLabel = stringResource(R.string.tab_salah)) {
        item {
            // Month card: Hijri days large, Gregorian dates small.
            val start = remember(offset, cfg.hijriOffset) {
                var s = hijriMonthStart(cfg, today)
                repeat(kotlin.math.abs(offset)) { s = if (offset > 0) hijriMonthStart(cfg, s.plusDays(32)) else hijriMonthStart(cfg, s.minusDays(2)) }
                s
            }
            val h = cfg.hijri(start)
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF06261B), Color(0xFF0F5A3F)))).padding(16.dp).testTag("cal-month"),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Arrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "cal-prev") { offset-- }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        val months = if (ctx.resources.configuration.locales[0].language == "bn") Hijri.monthsBn else Hijri.monthsEn
                        Text(months[h.month - 1] + " " + TimeFormat.number(ctx, h.year), style = MaterialTheme.typography.titleLarge, color = Color.White)
                        val end = start.plusDays(28)
                        val fmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
                        Text(
                            listOf(start.format(fmt), end.format(fmt)).distinct().joinToString(" – "),
                            style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                    Arrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "cal-next") { offset++ }
                }
                Spacer(Modifier.height(12.dp))
                AnimatedContent(start, transitionSpec = {
                    val dir = if (targetState.isAfter(initialState)) 1 else -1
                    (slideInHorizontally(tween(260)) { it / 5 * dir } + fadeIn(tween(260))) togetherWith (slideOutHorizontally(tween(200)) { -it / 5 * dir } + fadeOut(tween(160)))
                }, label = "month") { s -> MonthGrid(cfg, s, today) }
            }
        }

        item {
            SectionHeader(stringResource(R.string.cal_upcoming))
            GroupedCard(Modifier.testTag("cal-upcoming")) {
                upcoming.forEachIndexed { i, ev ->
                    if (i > 0) RowDivider()
                    // A special night is the evening before its day: show that evening.
                    val shown = if (ev.night) ev.date.minusDays(1) else ev.date
                    val days = ChronoUnit.DAYS.between(today, shown).toInt()
                    val whenText = when {
                        days == 0 && ev.night -> stringResource(R.string.cal_tonight)
                        days == 0 -> stringResource(R.string.cal_today)
                        days == 1 && ev.night -> stringResource(R.string.cal_tomorrow_night)
                        days == 1 -> stringResource(R.string.cal_tomorrow)
                        else -> stringResource(R.string.cal_in_days, TimeFormat.number(ctx, days))
                    }
                    ListRow(
                        FocusEngine.eventName(ctx, ev.kind),
                        subtitle = TimeFormat.hijri(ctx, cfg.hijri(ev.date)) + " · " + shown.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) +
                            (if (ev.night) ", " + stringResource(R.string.cal_night_word) else ""),
                        leading = { IconTile(if (ev.night) Icons.Rounded.NightsStay else if (ev.fasting) Icons.Rounded.Restaurant else Icons.Rounded.Mosque, if (ev.night) Color(0xFF6366F1) else Emerald) },
                        trailing = { Text(whenText, style = MaterialTheme.typography.labelLarge, color = if (days <= 1) Emerald else AppTheme.ext.textSecondary) },
                    )
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.cal_settings))
            GroupedCard {
                ListRow(stringResource(R.string.cal_night_quiet), subtitle = stringResource(R.string.cal_night_quiet_sub),
                    trailing = { AppSwitch(cal.nightQuiet, { set(cal.copy(nightQuiet = it)) }, tag = "cal-night") })
                RowDivider(16.dp)
                ListRow(stringResource(R.string.cal_fasting), subtitle = stringResource(R.string.cal_fasting_sub),
                    trailing = { AppSwitch(cal.fastingReminders, { set(cal.copy(fastingReminders = it)) }, tag = "cal-fast") })
                if (cal.fastingReminders) {
                    RowDivider(16.dp)
                    ListRow(stringResource(R.string.cal_white), subtitle = stringResource(R.string.cal_white_sub),
                        trailing = { AppSwitch(cal.whiteDays, { set(cal.copy(whiteDays = it)) }, tag = "cal-white") })
                }
            }
            SectionHeader(stringResource(R.string.cal_friday))
            GroupedCard {
                ListRow(stringResource(R.string.cal_kahf), subtitle = stringResource(R.string.cal_kahf_sub),
                    trailing = { AppSwitch(cal.kahf, { set(cal.copy(kahf = it)) }, tag = "cal-kahf") })
                RowDivider(16.dp)
                ListRow(stringResource(R.string.cal_jprep), subtitle = stringResource(R.string.cal_jprep_sub),
                    trailing = { AppSwitch(cal.jumuahPrep, { set(cal.copy(jumuahPrep = it)) }, tag = "cal-jprep") })
            }
            SectionFooter(stringResource(R.string.cal_footer))
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun Arrow(icon: androidx.compose.ui.graphics.vector.ImageVector, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(role = Role.Button, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White) }
}

@Composable
private fun MonthGrid(cfg: PrayerConfig, start: LocalDate, today: LocalDate) {
    val ctx = LocalContext.current
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val lead = ((start.dayOfWeek.value - first.value) + 7) % 7
    var len = 29
    while (len < 30 && cfg.hijri(start.plusDays(len.toLong())).day != 1) len++
    Column {
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                val dow = first.plus(i.toLong())
                Text(
                    dow.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()),
                    Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.55f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        val cells = lead + len
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val idx = r * 7 + c - lead
                    Box(Modifier.weight(1f).aspectRatio(0.95f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (idx in 0 until len) {
                            val d = start.plusDays(idx.toLong())
                            val evs = IslamicCalendar.on(cfg, d)
                            val major = evs.firstOrNull { it.isMajor }
                            val isToday = d == today
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isToday -> Color.White
                                            major != null -> Gold.copy(alpha = 0.22f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(if (evs.any { it.kind == IslamicCalendar.Kind.WHITE_DAY } && !isToday) Modifier.border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp)) else Modifier)
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    TimeFormat.number(ctx, idx + 1), fontSize = 16.sp, fontWeight = if (isToday || major != null) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isToday) Color(0xFF06261B) else if (major != null) Gold else Color.White,
                                )
                                Text(
                                    TimeFormat.number(ctx, d.dayOfMonth), fontSize = 10.sp,
                                    color = if (isToday) Color(0xFF0F5A3F) else Color.White.copy(alpha = 0.55f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 5.0: entry card on the Salah tab, with the next big day. */
@Composable
fun IslamicCalendarCard(cfg: PrayerConfig, today: LocalDate, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val next = remember(today, cfg.hijriOffset) { IslamicCalendar.upcoming(cfg, today, 1).firstOrNull() }
    Spacer(Modifier.height(8.dp))
    GroupedCard {
        ListRow(
            stringResource(R.string.cal_title), modifier = Modifier.testTag("cal-card"),
            subtitle = next?.let {
                val days = ChronoUnit.DAYS.between(today, if (it.night) it.date.minusDays(1) else it.date).toInt()
                val name = FocusEngine.eventName(ctx, it.kind)
                when (days) {
                    0 -> stringResource(R.string.cal_next_today, name)
                    1 -> stringResource(R.string.cal_next_tomorrow, name)
                    else -> stringResource(R.string.cal_next_in, name, TimeFormat.number(ctx, days))
                }
            } ?: TimeFormat.hijri(ctx, cfg.hijri(today)),
            leading = { IconTile(Icons.Rounded.CalendarMonth, Color(0xFF6366F1)) },
            chevron = true, onClick = onOpen,
        )
    }
}
