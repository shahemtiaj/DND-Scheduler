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

    LargeTitleList(title = stringResource(R.string.automations), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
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

/**
 * Who can still reach you in "Priority only". The app already has DND access,
 * so it can set these directly instead of sending people into system settings.
 */
@Composable
fun ImportantCallsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val nm = remember { ctx.getSystemService(NotificationManager::class.java) }
    val hasAccess = DndController(ctx).hasAccess
    var policy by remember { mutableStateOf(runCatching { nm.notificationPolicy }.getOrNull() ?: if (hasAccess) NotificationManager.Policy(0, 0, 0) else null) }

    fun apply(categories: Int, calls: Int = policy?.priorityCallSenders ?: 0, messages: Int = policy?.priorityMessageSenders ?: 0) {
        val old = policy ?: return
        val p = if (Build.VERSION.SDK_INT >= 28) NotificationManager.Policy(categories, calls, messages, old.suppressedVisualEffects)
        else @Suppress("DEPRECATION") NotificationManager.Policy(categories, calls, messages)
        runCatching { nm.notificationPolicy = p }
        policy = runCatching { nm.notificationPolicy }.getOrNull()
    }
    fun has(c: Int) = (policy?.priorityCategories ?: 0) and c != 0
    fun toggle(c: Int, on: Boolean) = apply(if (on) (policy?.priorityCategories ?: 0) or c else (policy?.priorityCategories ?: 0) and c.inv())

    val senders = listOf(
        NotificationManager.Policy.PRIORITY_SENDERS_ANY,
        NotificationManager.Policy.PRIORITY_SENDERS_CONTACTS,
        NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
    )
    val senderLabels = listOf(stringResource(R.string.senders_anyone), stringResource(R.string.senders_contacts), stringResource(R.string.senders_starred), stringResource(R.string.none))
    fun senderIndex(category: Int, sender: Int) = if (!has(category)) 3 else senders.indexOf(sender).coerceAtLeast(0)

    LargeTitleList(title = stringResource(R.string.important_calls), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        item {
            SectionFooter(stringResource(R.string.calls_intro))
            Spacer(Modifier.height(8.dp))
        }
        if (!hasAccess || policy == null) {
            item { SectionFooter(stringResource(R.string.calls_need_access)) }
        } else {
            val p = policy!!
            item {
                SectionHeader(stringResource(R.string.calls))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.calls_from), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(10.dp))
                        SegmentedControl(senderLabels, senderIndex(NotificationManager.Policy.PRIORITY_CATEGORY_CALLS, p.priorityCallSenders), { i ->
                            if (i == 3) toggle(NotificationManager.Policy.PRIORITY_CATEGORY_CALLS, false)
                            else apply(p.priorityCategories or NotificationManager.Policy.PRIORITY_CATEGORY_CALLS, calls = senders[i])
                        }, modifier = Modifier.testTag("calls-from"))
                    }
                    RowDivider(16.dp)
                    ListRow(stringResource(R.string.repeat_callers), subtitle = stringResource(R.string.repeat_callers_sub),
                        trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS, it) }, tag = "repeat-callers") })
                    RowDivider(16.dp)
                    ListRow(stringResource(R.string.starred_contacts), subtitle = stringResource(R.string.starred_contacts_sub),
                        leading = { IconTile(Icons.Rounded.Contacts, Violet) }, chevron = true,
                        onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } })
                }
            }
            item {
                SectionHeader(stringResource(R.string.messages))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.messages_from), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(10.dp))
                        SegmentedControl(senderLabels, senderIndex(NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES, p.priorityMessageSenders), { i ->
                            if (i == 3) toggle(NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES, false)
                            else apply(p.priorityCategories or NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES, messages = senders[i])
                        })
                    }
                }
            }
            item {
                SectionHeader(stringResource(R.string.also_allow))
                GroupedCard {
                    if (Build.VERSION.SDK_INT >= 28) {
                        ListRow(stringResource(R.string.allow_alarms), trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS, it) }) })
                        RowDivider(16.dp)
                        ListRow(stringResource(R.string.allow_media), trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA, it) }) })
                        RowDivider(16.dp)
                    }
                    ListRow(stringResource(R.string.allow_reminders), trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_REMINDERS), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_REMINDERS, it) }) })
                    RowDivider(16.dp)
                    ListRow(stringResource(R.string.allow_events), trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS, it) }) })
                }
                SectionFooter(stringResource(R.string.calls_footer))
            }
        }
    }
}
