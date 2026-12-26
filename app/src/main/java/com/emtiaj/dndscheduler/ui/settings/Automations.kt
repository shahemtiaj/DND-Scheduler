package com.emtiaj.dndscheduler.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.ContactsContract
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.Watch
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.CalendarSource
import com.emtiaj.dndscheduler.engine.DndController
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
import com.emtiaj.dndscheduler.ui.components.StepperRow
import com.emtiaj.dndscheduler.ui.components.WheelTimePicker
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.today.VacationDialog
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import com.emtiaj.dndscheduler.ui.util.modeLabel
import java.time.Instant
import java.time.ZoneId

private val Amber = Color(0xFFE08A00)
private val Indigo2 = Color(0xFF5B5BD6)
private val Teal2 = Color(0xFF0E9FA0)
private val Violet = Color(0xFF8E4EC6)
private val Cobalt = Color(0xFF2F6BFF)

/** Everything that switches quiet on by itself, besides schedules and prayers. */
@Composable
fun AutomationsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val schedules by vm.schedules.collectAsStateWithLifecycle()
    var timeDialog by remember { mutableStateOf<Pair<Boolean, Int>?>(null) } // (isStart, minuteOfDay)
    var bedtimeDialog by remember { mutableStateOf(false) }
    var vacation by remember { mutableStateOf(false) }
    val calPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.setCalendar(s.calendar.copy(enabled = true))
    }
    fun clock(m: Int) = TimeFormat.time(ctx, m / 60, m % 60)

    // 5.0: driving and the missed summary.
    var auto by remember { mutableStateOf(com.emtiaj.dndscheduler.engine.SmartAuto.settings(ctx)) }
    var listener by remember { mutableStateOf(com.emtiaj.dndscheduler.engine.SmartAuto.listenerEnabled(ctx)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { listener = com.emtiaj.dndscheduler.engine.SmartAuto.listenerEnabled(ctx); onPauseOrDispose { } }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun setAuto(a: com.emtiaj.dndscheduler.engine.SmartAuto.Settings) {
        auto = a; com.emtiaj.dndscheduler.engine.SmartAuto.setSettings(ctx, a)
        scope.launch { com.emtiaj.dndscheduler.engine.FocusEngine.reconcile(ctx, "auto") }
    }
    // 5.0: sleep from the watch, through Health Connect.
    var hcGranted by remember { mutableStateOf(false) }
    var pattern by remember { mutableStateOf<com.emtiaj.dndscheduler.engine.WatchSleep.Pattern?>(null) }
    var patternChecked by remember { mutableStateOf(false) }
    var autoMatch by remember { mutableStateOf(com.emtiaj.dndscheduler.engine.WatchSleep.autoMatch(ctx)) }
    var liveSleep by remember { mutableStateOf(com.emtiaj.dndscheduler.engine.WatchSleep.liveEnabled(ctx)) }
    var watch by remember { mutableStateOf(com.emtiaj.dndscheduler.engine.WatchSleep.watch(ctx)) }
    var watchPicker by remember { mutableStateOf(false) }
    val hcAvailable = remember { com.emtiaj.dndscheduler.engine.WatchSleep.available(ctx) }
    suspend fun loadPattern() {
        hcGranted = com.emtiaj.dndscheduler.engine.WatchSleep.granted(ctx)
        if (hcGranted) pattern = com.emtiaj.dndscheduler.engine.WatchSleep.pattern(com.emtiaj.dndscheduler.engine.WatchSleep.nights(ctx), java.time.ZoneId.systemDefault())
        patternChecked = true
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (hcAvailable) loadPattern() }
    val hcLauncher = rememberLauncherForActivityResult(androidx.health.connect.client.PermissionController.createRequestPermissionResultContract()) {
        scope.launch { loadPattern() }
    }
    val activityPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) setAuto(auto.copy(driving = true)) }
    fun setLive(on: Boolean) {
        liveSleep = on; com.emtiaj.dndscheduler.engine.WatchSleep.setLiveEnabled(ctx, on)
        com.emtiaj.dndscheduler.engine.WatchSleep.syncLive(ctx)
        scope.launch { com.emtiaj.dndscheduler.engine.FocusEngine.reconcile(ctx, "auto") }
    }
    val sleepPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) setLive(true) }

    LargeTitleList(title = stringResource(R.string.automations), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        // ---- 5.0: Smart ----
        item {
            SectionHeader(stringResource(R.string.smart_section))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.driving_title), subtitle = stringResource(R.string.driving_sub),
                    leading = { IconTile(Icons.Rounded.DirectionsCar, Color(0xFF0EA5E9)) },
                    trailing = {
                        AppSwitch(auto.driving && com.emtiaj.dndscheduler.engine.SmartAuto.hasActivityPermission(ctx), { on ->
                            if (!on) setAuto(auto.copy(driving = false))
                            else if (com.emtiaj.dndscheduler.engine.SmartAuto.hasActivityPermission(ctx)) setAuto(auto.copy(driving = true))
                            else if (Build.VERSION.SDK_INT >= 29) activityPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                        }, tag = "auto-driving")
                    },
                )
                if (auto.driving) {
                    RowDivider()
                    Column(Modifier.padding(16.dp)) {
                        SegmentedControl(FocusMode.entries.map { modeLabel(ctx, it, true) }, auto.drivingMode.ordinal, { setAuto(auto.copy(drivingMode = FocusMode.entries[it])) })
                    }
                }
                RowDivider()
                ListRow(
                    title = stringResource(R.string.missed_switch), subtitle = stringResource(R.string.missed_sub),
                    leading = { IconTile(Icons.Rounded.MarkChatUnread, Color(0xFF6366F1)) },
                    trailing = { AppSwitch(auto.summary, { on -> setAuto(auto.copy(summary = on)); if (on && !listener) runCatching { ctx.startActivity(com.emtiaj.dndscheduler.engine.SmartAuto.listenerSettings()) } }, tag = "auto-summary") },
                )
                if (auto.summary && !listener) {
                    RowDivider()
                    ListRow(stringResource(R.string.missed_perm), titleColor = Color(0xFFE5484D), chevron = true,
                        onClick = { runCatching { ctx.startActivity(com.emtiaj.dndscheduler.engine.SmartAuto.listenerSettings()) } })
                }
            }
            SectionFooter(stringResource(R.string.driving_footer) + "\n\n" + stringResource(R.string.missed_footer))
        }

        // ---- 5.0: Sleep from your watch ----
        item {
            SectionHeader(stringResource(R.string.sleep_watch_section))
            GroupedCard(Modifier.testTag("sleep-watch")) {
                // Which watch decides how sleep gets here: live from the Wear OS app, the night
                // through Health Connect, or the phone's own detection.
                ListRow(
                    watch?.let { stringResource(watchName(it)) } ?: stringResource(R.string.watch_choose_title),
                    subtitle = watch?.let { stringResource(watchGets(it)) } ?: stringResource(R.string.watch_choose_sub),
                    titleColor = if (watch == null) Cobalt else MaterialTheme.colorScheme.onSurface,
                    leading = { IconTile(Icons.Rounded.Watch, Color(0xFF8B5CF6)) },
                    chevron = true, modifier = Modifier.testTag("watch-pick"), onClick = { watchPicker = true },
                )
                watch?.let { w ->
                    RowDivider()
                    WatchSteps(w, hcAvailable, hcGranted) { hcLauncher.launch(com.emtiaj.dndscheduler.engine.WatchSleep.PERMISSIONS) }
                    if (w.readsHealthConnect && hcGranted) {
                        val p = pattern
                        RowDivider()
                        ListRow(
                            if (p != null) stringResource(R.string.sleep_pattern, clock(p.startMinute), clock(p.endMinute)) else stringResource(R.string.sleep_no_data),
                            subtitle = if (p != null) stringResource(R.string.sleep_pattern_sub, TimeFormat.number(ctx, p.nights)) else stringResource(R.string.sleep_no_data_sub),
                            leading = { IconTile(Icons.Rounded.Bedtime, Indigo2) },
                        )
                        if (p != null) {
                            RowDivider()
                            ListRow(stringResource(R.string.sleep_match_now), titleColor = Cobalt, modifier = Modifier.testTag("sleep-match"), onClick = {
                                scope.launch {
                                    com.emtiaj.dndscheduler.engine.WatchSleep.saveUsual(ctx, p)
                                    com.emtiaj.dndscheduler.engine.WatchSleep.applyPattern(ctx, p, ctx.getString(R.string.sleep_default_name))
                                    android.widget.Toast.makeText(ctx, ctx.getString(R.string.sleep_matched, clock(p.startMinute), clock(p.endMinute)), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            })
                        }
                        RowDivider()
                        ListRow(stringResource(R.string.sleep_auto), subtitle = stringResource(R.string.sleep_auto_sub),
                            trailing = { AppSwitch(autoMatch, { autoMatch = it; com.emtiaj.dndscheduler.engine.WatchSleep.setAutoMatch(ctx, it) }, tag = "sleep-auto") })
                    }
                }
                RowDivider()
                val fromWatch = watch == com.emtiaj.dndscheduler.engine.WatchSleep.Watch.WEAR_OS
                ListRow(stringResource(R.string.sleep_live),
                    subtitle = stringResource(when {
                        fromWatch -> R.string.sleep_live_sub_watch
                        pattern != null || com.emtiaj.dndscheduler.engine.WatchSleep.usual(ctx) != null -> R.string.sleep_live_sub_smart
                        else -> R.string.sleep_live_sub
                    }),
                    trailing = { AppSwitch(liveSleep, { on ->
                        if (!on || fromWatch || com.emtiaj.dndscheduler.engine.SmartAuto.hasActivityPermission(ctx)) setLive(on)
                        else if (Build.VERSION.SDK_INT >= 29) sleepPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    }, tag = "sleep-live") })
            }
            if (watchPicker) WatchPicker(watch, { w ->
                watch = w; watchPicker = false
                com.emtiaj.dndscheduler.engine.WatchSleep.setWatch(ctx, w)
                com.emtiaj.dndscheduler.engine.WatchSleep.syncLive(ctx)
            }) { watchPicker = false }
            SectionFooter(stringResource(R.string.sleep_watch_footer))
        }

        // ---- Sleep when charging ----
        item {
            SectionHeader(stringResource(R.string.charging_sleep))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.charging_sleep),
                    subtitle = stringResource(R.string.charging_sleep_sub, clock(s.charging.startMinute), clock(s.charging.endMinute)),
                    leading = { IconTile(Icons.Rounded.Bolt, Amber) },
                    trailing = { AppSwitch(s.charging.enabled, { vm.setCharging(s.charging.copy(enabled = it)) }, tag = "auto-charging") },
                )
                if (s.charging.enabled) {
                    RowDivider()
                    ListRow(stringResource(R.string.from_time), trailing = { Text(clock(s.charging.startMinute), color = AppTheme.ext.textSecondary) },
                        chevron = true, onClick = { timeDialog = true to s.charging.startMinute })
                    RowDivider()
                    ListRow(stringResource(R.string.until_time), trailing = { Text(clock(s.charging.endMinute), color = AppTheme.ext.textSecondary) },
                        chevron = true, onClick = { timeDialog = false to s.charging.endMinute })
                    RowDivider()
                    Column(Modifier.padding(16.dp)) {
                        SegmentedControl(FocusMode.entries.map { modeLabel(ctx, it, true) }, s.charging.mode.ordinal, { vm.setCharging(s.charging.copy(mode = FocusMode.entries[it])) })
                    }
                }
            }
            SectionFooter(stringResource(R.string.charging_footer))
        }

        // ---- Meetings ----
        item {
            SectionHeader(stringResource(R.string.meetings))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.meetings_title),
                    subtitle = stringResource(R.string.meetings_sub),
                    leading = { IconTile(Icons.Rounded.Event, Cobalt) },
                    trailing = {
                        AppSwitch(s.calendar.enabled && CalendarSource.hasPermission(ctx), { on ->
                            if (!on) vm.setCalendar(s.calendar.copy(enabled = false))
                            else if (CalendarSource.hasPermission(ctx)) vm.setCalendar(s.calendar.copy(enabled = true))
                            else calPermission.launch(Manifest.permission.READ_CALENDAR)
                        }, tag = "auto-calendar")
                    },
                )
                if (s.calendar.enabled) {
                    RowDivider()
                    ListRow(stringResource(R.string.busy_only), subtitle = stringResource(R.string.busy_only_sub),
                        trailing = { AppSwitch(s.calendar.busyOnly, { vm.setCalendar(s.calendar.copy(busyOnly = it)) }) })
                    RowDivider()
                    Column(Modifier.padding(16.dp)) {
                        SegmentedControl(FocusMode.entries.map { modeLabel(ctx, it, true) }, s.calendar.mode.ordinal, { vm.setCalendar(s.calendar.copy(mode = FocusMode.entries[it])) })
                    }
                }
            }
            SectionFooter(stringResource(R.string.meetings_footer))
        }

        // ---- Wind-down ----
        item {
            SectionHeader(stringResource(R.string.winddown))
            GroupedCard {
                val bedtime = schedules.firstOrNull { it.id == s.windDown.scheduleId }
                    ?: schedules.firstOrNull { it.icon == "moon" && (it.startHour >= 19 || it.startHour <= 2) }
                ListRow(
                    title = stringResource(R.string.winddown_setting),
                    subtitle = bedtime?.let { stringResource(R.string.winddown_sub, TimeFormat.duration(ctx, s.windDown.minutes), it.name) }
                        ?: stringResource(R.string.winddown_no_schedule),
                    leading = { IconTile(Icons.Rounded.Bedtime, Indigo2) },
                    trailing = { AppSwitch(s.windDown.enabled, { vm.setWindDown(s.windDown.copy(enabled = it)) }) },
                )
                if (s.windDown.enabled) {
                    RowDivider()
                    ListRow(stringResource(R.string.bedtime_schedule),
                        trailing = { Text(bedtime?.name ?: stringResource(R.string.none), color = AppTheme.ext.textSecondary) },
                        chevron = true, onClick = { bedtimeDialog = true })
                    RowDivider()
                    StepperRow(stringResource(R.string.remind_me), s.windDown.minutes, 10, 60, 5,
                        format = { ctx.getString(R.string.x_before, TimeFormat.duration(ctx, it)) }) { vm.setWindDown(s.windDown.copy(minutes = it)) }
                }
            }
        }

        // ---- Focus timer ----
        item {
            SectionHeader(stringResource(R.string.focus_timer))
            GroupedCard {
                val d = s.timerDefaults
                ListRow(stringResource(R.string.focus_timer), subtitle = stringResource(R.string.timer_sub), leading = { IconTile(Icons.Rounded.Timer, Amber) })
                RowDivider()
                StepperRow(stringResource(R.string.timer_focus_len), d.workMinutes, 10, 90, 5, format = { TimeFormat.duration(ctx, it) }) { vm.setTimerDefaults(d.copy(workMinutes = it)) }
                RowDivider(16.dp)
                StepperRow(stringResource(R.string.timer_break_len), d.breakMinutes, 3, 30, 1, format = { TimeFormat.duration(ctx, it) }) { vm.setTimerDefaults(d.copy(breakMinutes = it)) }
                RowDivider(16.dp)
                StepperRow(stringResource(R.string.timer_rounds), d.rounds, 1, 8, 1, format = { TimeFormat.number(ctx, it) }) { vm.setTimerDefaults(d.copy(rounds = it)) }
            }
            SectionFooter(stringResource(R.string.timer_footer))
        }

        // ---- Vacation ----
        item {
            SectionHeader(stringResource(R.string.vacation))
            GroupedCard {
                val on = s.vacationUntil > System.currentTimeMillis()
                ListRow(
                    title = stringResource(R.string.vacation_pause),
                    subtitle = if (on) {
                        val day = Instant.ofEpochMilli(s.vacationUntil).atZone(ZoneId.systemDefault()).toLocalDate().minusDays(1)
                        stringResource(R.string.vacation_on_until, TimeFormat.dayShort(ctx, day.dayOfWeek) + " " + TimeFormat.number(ctx, day.dayOfMonth))
                    } else stringResource(R.string.vacation_off_sub),
                    leading = { IconTile(Icons.Rounded.BeachAccess, Teal2) },
                    chevron = true, onClick = { vacation = true },
                )
            }
        }
    }

    timeDialog?.let { (isStart, minute) ->
        var h by remember(minute) { mutableIntStateOf(minute / 60) }
        var m by remember(minute) { mutableIntStateOf(minute % 60) }
        AlertDialog(
            onDismissRequest = { timeDialog = null },
            containerColor = AppTheme.ext.card,
            title = { Text(stringResource(if (isStart) R.string.from_time else R.string.until_time)) },
            text = {
                WheelTimePicker(h, m, DateFormat.is24HourFormat(ctx), ctx.getString(R.string.am) to ctx.getString(R.string.pm),
                    { TimeFormat.digits(ctx, it) }, { nh, nm -> h = nh; m = nm })
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = h * 60 + m
                    vm.setCharging(if (isStart) s.charging.copy(startMinute = v) else s.charging.copy(endMinute = v))
                    timeDialog = null
                }) { Text(stringResource(R.string.done)) }
            },
            dismissButton = { TextButton(onClick = { timeDialog = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (bedtimeDialog) {
        val options = listOf(stringResource(R.string.auto)) + schedules.map { it.name }
        ChoiceDialog(
            title = stringResource(R.string.bedtime_schedule),
            options = options,
            selected = if (s.windDown.scheduleId == 0L) 0 else schedules.indexOfFirst { it.id == s.windDown.scheduleId } + 1,
            onDismiss = { bedtimeDialog = false },
        ) { i ->
            bedtimeDialog = false
            vm.setWindDown(s.windDown.copy(scheduleId = if (i == 0) 0 else schedules[i - 1].id))
        }
    }
    if (vacation) {
        VacationDialog(s.vacationUntil, s.vacationKeepPrayer, onDismiss = { vacation = false }) { until, keep ->
            vacation = false
            vm.setVacation(until, keep)
        }
    }
}

