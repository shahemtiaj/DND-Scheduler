package com.emtiaj.dndscheduler.ui.reliability

import androidx.compose.ui.graphics.graphicsLayer
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.Health
import com.emtiaj.dndscheduler.engine.HealthItem
import com.emtiaj.dndscheduler.engine.ReliabilityLog
import com.emtiaj.dndscheduler.engine.ZenModes
import com.emtiaj.dndscheduler.model.ReliabilityEvent
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.settings.StatusChip
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.OemSettings
import com.emtiaj.dndscheduler.ui.util.SystemIntents
import com.emtiaj.dndscheduler.ui.util.TimeFormat

object ReliabilityTags {
    const val PRECISE = "precise-timing"
    const val SHARE = "share-report"
    const val SEE_LOG = "see-log"
    const val AUTOSTART_DONE = "autostart-done"
    const val RECENTS_DONE = "recents-done"
}

private val Green = Color(0xFF12A150)
private val Orange = Color(0xFFE08A00)
private val Indigo = Color(0xFF5B5BD6)
private val Rose = Color(0xFFE5484D)
private val Slate = Color(0xFF5B6B84)
private val Teal = Color(0xFF0E9FA0)
private val Blue = Color(0xFF2F6BFF)

/** Brand name for the phone-maker steps ("Xiaomi"), from the brand the phone reports. */
fun brandName(): String = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }

@Composable
fun ReliabilityScreen(vm: MainViewModel, onBack: () -> Unit, onOpenLog: () -> Unit, onOpenMosques: () -> Unit = {}, onOpenAutomations: () -> Unit = {}) {
    val ctx = LocalContext.current
    val health by vm.health.collectAsStateWithLifecycle()
    val log by vm.reliabilityLog.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    val score = Health.score(health)
    val (onTime, total) = ReliabilityLog.score(log)

    LargeTitleList(title = stringResource(R.string.rel_title), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        item(key = "score") {
            ScoreCard(
                score = score,
                stepsLeft = health.count { !it.ok },
                onTime = onTime, total = total,
                days = dayStates(log),
                onClick = onOpenLog,
            )
        }

        item(key = "setup") {
            SectionHeader(stringResource(R.string.rel_setup))
            GroupedCard {
                health.forEachIndexed { i, h ->
                    if (i > 0) RowDivider()
                    HealthRow(h, vm, onNotifications = {
                        if (Build.VERSION.SDK_INT >= 33 && !h.ok) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else SystemIntents.notificationSettings(ctx)
                    })
                }
            }
            SectionFooter(stringResource(if (score == 100) R.string.rel_setup_footer_ok else R.string.rel_setup_footer))
        }

        // 5.0 features that are switched on but still miss a permission, each with the way to fix it.
        item(key = "features") { FeatureGaps(onOpenMosques, onOpenAutomations) }

        item(key = "timing") {
            SectionHeader(stringResource(R.string.rel_timing))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.rel_precise),
                    subtitle = stringResource(R.string.rel_precise_sub),
                    leading = { IconTile(Icons.Rounded.Speed, Blue) },
                    trailing = { AppSwitch(s.preciseTiming, vm::setPreciseTiming, tag = ReliabilityTags.PRECISE) },
                )
                if (ZenModes.api(ctx).supported) {
                    RowDivider()
                    ListRow(
                        title = stringResource(R.string.rel_modes),
                        subtitle = stringResource(R.string.rel_modes_sub),
                        leading = { IconTile(Icons.Rounded.Tune, Indigo) },
                        chevron = true,
                        onClick = { runCatching { ctx.startActivity(ZenModes.settingsIntent(ctx, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                    )
                }
            }
            SectionFooter(stringResource(R.string.rel_precise_footer))
        }

        item(key = "log") {
            SectionHeader(stringResource(R.string.rel_log))
            GroupedCard {
                if (log.isEmpty()) {
                    Text(
                        stringResource(R.string.rel_log_empty), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    log.take(4).forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        EventRow(e)
                    }
                }
                RowDivider(16.dp)
                ListRow(
                    title = stringResource(R.string.rel_log_all), titleColor = MaterialTheme.colorScheme.primary,
                    leading = { IconTile(Icons.AutoMirrored.Rounded.ReceiptLong, Slate) }, chevron = true,
                    onClick = onOpenLog, modifier = Modifier.testTag(ReliabilityTags.SEE_LOG),
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.rel_share), subtitle = stringResource(R.string.rel_share_sub),
                    leading = { IconTile(Icons.Rounded.Share, Green) },
                    onClick = { vm.reliabilityReport { SystemIntents.share(ctx, it) } },
                    modifier = Modifier.testTag(ReliabilityTags.SHARE),
                )
            }
            SectionFooter(stringResource(R.string.rel_log_footer))
        }
    }
}

@Composable
private fun HealthRow(h: HealthItem, vm: MainViewModel, onNotifications: () -> Unit) {
    val ctx = LocalContext.current
    val brand = brandName()
    when (h.id) {
        HealthItem.DND_ACCESS -> ListRow(
            stringResource(R.string.perm_dnd), subtitle = stringResource(R.string.perm_dnd_sub),
            leading = { IconTile(Icons.Rounded.DoNotDisturbOn, Indigo) },
            trailing = { StatusChip(h.ok, stringResource(R.string.ok), stringResource(R.string.allow)) },
            onClick = { SystemIntents.dndAccess(ctx) },
        )
        HealthItem.EXACT_ALARMS -> ListRow(
            stringResource(R.string.perm_exact), subtitle = stringResource(R.string.rel_exact_sub),
            leading = { IconTile(Icons.Rounded.Alarm, Orange) },
            trailing = { StatusChip(h.ok, stringResource(R.string.ok), stringResource(R.string.allow)) },
            onClick = { SystemIntents.exactAlarms(ctx) },
        )
        HealthItem.NOTIFICATIONS -> ListRow(
            stringResource(R.string.perm_notif), subtitle = stringResource(R.string.perm_notif_sub),
            leading = { IconTile(Icons.Rounded.Notifications, Rose) },
            trailing = { StatusChip(h.ok, stringResource(R.string.ok), stringResource(R.string.allow)) },
            onClick = onNotifications,
        )
        HealthItem.BATTERY -> ListRow(
            stringResource(R.string.rel_battery), subtitle = stringResource(R.string.rel_battery_sub),
            leading = { IconTile(Icons.Rounded.BatteryChargingFull, Green) },
            trailing = { StatusChip(h.ok, stringResource(R.string.ok), stringResource(R.string.fix)) },
            onClick = { OemSettings.open(ctx, OemSettings.batteryIntents(ctx)) },
        )
        HealthItem.BACKGROUND -> ListRow(
            stringResource(R.string.rel_background), subtitle = stringResource(if (h.ok) R.string.rel_background_ok else R.string.rel_background_bad),
            leading = { IconTile(Icons.Rounded.Bolt, Teal) },
            trailing = { StatusChip(h.ok, stringResource(R.string.ok), stringResource(R.string.fix)) },
            onClick = { OemSettings.open(ctx, OemSettings.batteryIntents(ctx)) },
        )
        HealthItem.AUTOSTART -> {
            val samsung = OemSettings.brand().neverSleep
            val title = if (samsung) stringResource(R.string.rel_never_sleep) else stringResource(R.string.rel_autostart, brand)
            val sub = stringResource(if (samsung) R.string.rel_never_sleep_sub else R.string.rel_autostart_sub)
            if (!h.manual) ListRow(
                title, subtitle = sub + "\n" + stringResource(if (h.ok) R.string.rel_read_on else R.string.rel_read_off),
                leading = { IconTile(Icons.Rounded.RestartAlt, Slate) },
                trailing = { StatusChip(h.ok, stringResource(R.string.ok), stringResource(R.string.turn_on_short)) },
                onClick = { OemSettings.open(ctx, OemSettings.autostartIntents(ctx)) },
                modifier = Modifier.testTag("rel-autostart"),
            ) else ManualRow(
                icon = Icons.Rounded.RestartAlt, color = Slate, title = title, subtitle = sub,
                item = h, tag = ReliabilityTags.AUTOSTART_DONE,
                onOpen = { OemSettings.open(ctx, OemSettings.autostartIntents(ctx)) },
                onDone = vm::setAutostartDone,
            )
        }
        HealthItem.RECENTS_LOCK -> ManualRow(
            icon = Icons.Rounded.Lock, color = Blue,
            title = stringResource(R.string.rel_recents),
            subtitle = stringResource(
                when (OemSettings.brand()) {
                    OemSettings.Brand.XIAOMI -> R.string.rel_recents_xiaomi
                    else -> R.string.rel_recents_generic
                }
            ),
            item = h, tag = ReliabilityTags.RECENTS_DONE,
            onOpen = null,
            onDone = vm::setRecentsLockDone,
        )
        HealthItem.MODES -> ListRow(
            stringResource(R.string.rel_mode_off, vm.modeDisabledLabel()),
            subtitle = stringResource(R.string.rel_mode_off_sub),
            leading = { IconTile(Icons.Rounded.WarningAmber, Rose) },
            trailing = { StatusChip(false, "", stringResource(R.string.fix)) },
            onClick = {
                runCatching { ctx.startActivity(ZenModes.settingsIntent(ctx, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                vm.clearModeWarning()
            },
        )
    }
}

/**
 * A step the phone can't report. It ticks itself once changes run on time ([HealthItem.Proof.RESULTS]);
 * until then the person can open the page and tick it.
 */
@Composable
private fun ManualRow(
    icon: ImageVector, color: Color, title: String, subtitle: String, item: HealthItem, tag: String,
    onOpen: (() -> Unit)?, onDone: (Boolean) -> Unit,
) {
    val done = item.ok
    Column {
        ListRow(
            title, subtitle = subtitle,
            leading = { IconTile(icon, color) },
            trailing = if (onOpen != null && !done) ({ StatusChip(false, "", stringResource(R.string.open_settings_short)) }) else null,
            onClick = onOpen,
        )
        if (item.proof == HealthItem.Proof.RESULTS) {
            Text(
                stringResource(R.string.rel_proven),
                style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.success,
                modifier = Modifier.fillMaxWidth().padding(start = 60.dp, end = 16.dp, bottom = 12.dp).testTag("$tag-proven"),
            )
        } else Row(
            Modifier.fillMaxWidth().padding(start = 60.dp, end = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(if (done) R.string.rel_marked_done else R.string.rel_auto_wait),
                style = MaterialTheme.typography.labelMedium,
                color = if (done) AppTheme.ext.success else AppTheme.ext.textSecondary,
                modifier = Modifier.weight(1f),
            )
            AppSwitch(done, onDone, tag = tag, label = title)
        }
    }
}

@Composable
private fun ScoreCard(score: Int, stepsLeft: Int, onTime: Int, total: Int, days: List<DayState>, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val ext = AppTheme.ext
    val color = when {
        score >= 100 -> ext.success
        score >= 60 -> ext.warning
        else -> ext.danger
    }
    GroupedCard(Modifier.padding(top = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScoreRing(score, color, 78.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (stepsLeft == 0) stringResource(R.string.rel_all_set)
                    else ctx.resources.getQuantityString(R.plurals.rel_steps_left, stepsLeft, TimeFormat.number(ctx, stepsLeft)),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (total == 0) stringResource(R.string.rel_no_changes_yet)
                    else stringResource(R.string.rel_on_time_x_of_y, TimeFormat.number(ctx, onTime), TimeFormat.number(ctx, total)),
                    style = MaterialTheme.typography.bodySmall, color = ext.textSecondary,
                )
            }
        }
        if (total > 0) DayStrip(days)
    }
}

/** How one day of the last 14 went: nothing happened, all on time, something late, or a change failed. */
enum class DayState { EMPTY, ON_TIME, LATE, FAILED }

/** Oldest first, today last. */
fun dayStates(
    log: List<com.emtiaj.dndscheduler.model.ReliabilityEvent>,
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    today: java.time.LocalDate = java.time.LocalDate.now(zone),
): List<DayState> {
    val byDay = log.groupBy { java.time.Instant.ofEpochMilli(it.ranAt).atZone(zone).toLocalDate() }
    return (13 downTo 0).map { back ->
        val events = byDay[today.minusDays(back.toLong())].orEmpty()
        val timed = events.filter { it.type in com.emtiaj.dndscheduler.model.ReliabilityEvent.TIMED }
        when {
            events.any { it.type in com.emtiaj.dndscheduler.model.ReliabilityEvent.PROBLEMS } -> DayState.FAILED
            timed.any { it.isProblem } -> DayState.LATE
            timed.isNotEmpty() -> DayState.ON_TIME
            else -> DayState.EMPTY
        }
    }
}

@Composable
private fun DayStrip(days: List<DayState>) {
    val ext = AppTheme.ext
    val g = com.emtiaj.dndscheduler.ui.components.rememberGrow(1_000, 250)
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 16.dp).testTag("rel-days")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEachIndexed { i, d ->
                // The days pop in one by one, oldest first.
                val k = com.emtiaj.dndscheduler.ui.components.stagger(g, i, days.size)
                val c = when (d) {
                    DayState.ON_TIME -> ext.success
                    DayState.LATE -> ext.warning
                    DayState.FAILED -> ext.danger
                    DayState.EMPTY -> ext.separator
                }
                Box(Modifier.size(14.dp).graphicsLayer { scaleX = k; scaleY = k; alpha = k }.clip(RoundedCornerShape(4.dp)).background(c))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.rel_days_ago), style = MaterialTheme.typography.labelSmall, color = ext.textSecondary, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.day_today), style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
        }
    }
}

@Composable
fun ScoreRing(score: Int, color: Color, size: Dp) {
    val ctx = LocalContext.current
    val track = AppTheme.ext.separator
    val g = com.emtiaj.dndscheduler.ui.components.rememberGrow(1_100)
    val shown = (score * g).toInt()
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = size.toPx() * 0.11f
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * score / 100f * g, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(TimeFormat.digits(ctx, "$shown%"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** One line of the log: what happened, when, and how late. */
@Composable
fun EventRow(e: ReliabilityEvent) {
    val ctx = LocalContext.current
    val ext = AppTheme.ext
    val (icon, color) = when (e.type) {
        ReliabilityEvent.STARTED -> Icons.Rounded.NotificationsOff to Blue
        ReliabilityEvent.ENDED -> Icons.Rounded.Notifications to Green
        ReliabilityEvent.FIXED -> Icons.Rounded.Build to Orange
        ReliabilityEvent.TURNED_OFF_BY_YOU -> Icons.Rounded.PanTool to Slate
        ReliabilityEvent.ALREADY_ON, ReliabilityEvent.EXTENDED -> Icons.Rounded.CheckCircle to Teal
        ReliabilityEvent.FALLBACK -> Icons.Rounded.Tune to Indigo
        else -> Icons.Rounded.WarningAmber to Rose
    }
    val time = TimeFormat.time(ctx, java.time.Instant.ofEpochMilli(e.ranAt))
    val late = e.type in ReliabilityEvent.TIMED && e.plannedAt > 0 && e.delaySeconds > ReliabilityEvent.LATE_SECONDS
    val timing = when {
        e.type !in ReliabilityEvent.TIMED -> time
        e.plannedAt <= 0 -> stringResource(R.string.rel_by_you, time)
        late -> stringResource(R.string.rel_late, time, TimeFormat.duration(ctx, ((e.delaySeconds + 59) / 60).toInt()))
        else -> stringResource(R.string.rel_on_time, time)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, color)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                listOf(ReliabilityLog.displayLabel(ctx, e.label), ReliabilityLog.typeLabel(ctx, e.type)).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(TimeFormat.digits(ctx, timing), style = MaterialTheme.typography.bodySmall, color = if (late || e.isProblem) ext.danger else ext.textSecondary)
        }
        if (late) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(ext.danger.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(stringResource(R.string.rel_late_tag), style = MaterialTheme.typography.labelSmall, color = ext.danger)
            }
        }
    }
}

@Composable
fun ReliabilityLogScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val log by vm.reliabilityLog.collectAsStateWithLifecycle()
    val zone = java.time.ZoneId.systemDefault()
    val days = log.groupBy { java.time.Instant.ofEpochMilli(it.ranAt).atZone(zone).toLocalDate() }
    LargeTitleList(
        title = stringResource(R.string.rel_log), onBack = onBack, backLabel = stringResource(R.string.rel_title),
        actions = {
            com.emtiaj.dndscheduler.ui.components.CircleIconButton(
                Icons.Rounded.Share, stringResource(R.string.rel_share),
                onClick = { vm.reliabilityReport { SystemIntents.share(ctx, it) } }, tag = ReliabilityTags.SHARE,
            )
        },
    ) {
        if (log.isEmpty()) {
            item { SectionFooter(stringResource(R.string.rel_log_empty)) }
        }
        days.forEach { (day, events) ->
            item(key = day.toString()) {
                SectionHeader(TimeFormat.dayLabel(ctx, day))
                GroupedCard {
                    events.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        EventRow(e)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)); SectionFooter(stringResource(R.string.rel_log_footer)) }
    }
}


/** One place that lists every switched-on feature that can't work yet, and why. */
@Composable
private fun FeatureGaps(onOpenMosques: () -> Unit, onOpenAutomations: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val watchMissing by androidx.compose.runtime.produceState(false, tick) {
        value = com.emtiaj.dndscheduler.engine.WatchSleep.autoMatch(ctx) && com.emtiaj.dndscheduler.engine.WatchSleep.available(ctx) &&
            !com.emtiaj.dndscheduler.engine.WatchSleep.granted(ctx)
    }
    val gaps = remember(tick, watchMissing) {
        val P = com.emtiaj.dndscheduler.engine.MosquePlaces
        val A = com.emtiaj.dndscheduler.engine.SmartAuto
        val auto = A.settings(ctx)
        buildList {
            if (P.settings(ctx).enabled && !(P.hasFine(ctx) && P.hasBackground(ctx)))
                add(Triple(R.string.mosque_auto_title, R.string.ux_gap_location, onOpenMosques))
            if (auto.driving && !A.hasActivityPermission(ctx))
                add(Triple(R.string.driving_title, R.string.ux_gap_activity, onOpenAutomations))
            if (auto.summary && !A.listenerEnabled(ctx))
                add(Triple(R.string.missed_title, R.string.ux_gap_listener, onOpenAutomations))
            if (watchMissing) add(Triple(R.string.sleep_watch_section, R.string.ux_gap_health, onOpenAutomations))
        }
    }
    if (gaps.isEmpty()) return
    SectionHeader(stringResource(R.string.ux_gap_title))
    GroupedCard(Modifier.testTag("feature-gaps")) {
        gaps.forEachIndexed { i, (title, why, open) ->
            if (i > 0) RowDivider(16.dp)
            ListRow(
                title = stringResource(title), subtitle = stringResource(why),
                trailing = { StatusChip(false, "", stringResource(R.string.fix)) },
                onClick = open,
            )
        }
    }
    SectionFooter(stringResource(R.string.ux_gap_footer))
}
