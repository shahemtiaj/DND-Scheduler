package com.emtiaj.dndscheduler.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.SleepTracker
import com.emtiaj.dndscheduler.engine.SmartAuto
import com.emtiaj.dndscheduler.engine.WatchSleep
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

private val Night = Color(0xFF6366F1)
private val Violet = Color(0xFF8B5CF6)
private val Cobalt = Color(0xFF2F6BFF)

/**
 * The sleep tracker: last night, the past week, your usual hours, the live "quiet when I fall
 * asleep" switch and the watch setup, in one place. Checks Health Connect on open and every
 * minute while open; a worker keeps checking every 30 minutes when the app is closed.
 */
@Composable
fun SleepScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = ZoneId.systemDefault()
    var nights by remember { mutableStateOf(SleepTracker.saved(ctx)) }
    var checked by remember { mutableStateOf(SleepTracker.lastChecked(ctx)) }
    var checking by remember { mutableStateOf(false) }
    var hcGranted by remember { mutableStateOf(false) }
    var bgGranted by remember { mutableStateOf(false) }
    var watch by remember { mutableStateOf(WatchSleep.watch(ctx)) }
    var watchPicker by remember { mutableStateOf(false) }
    var autoMatch by remember { mutableStateOf(WatchSleep.autoMatch(ctx)) }
    var liveSleep by remember { mutableStateOf(WatchSleep.liveEnabled(ctx)) }
    var morning by remember { mutableStateOf(SleepTracker.morningSummary(ctx)) }
    var asleep by remember { mutableStateOf(WatchSleep.asleepSince(ctx)) }
    val hcAvailable = remember { WatchSleep.available(ctx) }
    val bgSupported = remember { SleepTracker.backgroundSupported(ctx) }

    suspend fun check() {
        checking = true
        hcGranted = WatchSleep.granted(ctx)
        bgGranted = SleepTracker.backgroundGranted(ctx)
        if (hcGranted) nights = SleepTracker.refresh(ctx).nights
        checked = SleepTracker.lastChecked(ctx)
        asleep = WatchSleep.asleepSince(ctx)
        checking = false
    }
    LaunchedEffect(Unit) {
        // Keep checking while the page is open, so a night that syncs shows up by itself.
        while (true) { if (hcAvailable) check(); delay(60_000) }
    }
    val hcLauncher = rememberLauncherForActivityResult(androidx.health.connect.client.PermissionController.createRequestPermissionResultContract()) {
        scope.launch { check(); SleepTracker.schedule(ctx) }
    }
    fun setLive(on: Boolean) {
        liveSleep = on; WatchSleep.setLiveEnabled(ctx, on); WatchSleep.syncLive(ctx)
        scope.launch { FocusEngine.reconcile(ctx, "auto") }
    }
    val activity = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) setLive(true) }
    fun clock(m: Int) = TimeFormat.time(ctx, m / 60, m % 60)
    fun t(i: Instant) = TimeFormat.time(ctx, i.atZone(zone).toLocalTime())
    val last = nights.maxByOrNull { it.end }
    val usual = WatchSleep.usual(ctx) ?: WatchSleep.pattern(nights.map { it.start to it.end }, zone)
    val learned = nights.count { Duration.between(it.start, it.end).toMinutes() >= 180 }

    LargeTitleList(title = stringResource(R.string.sleep_page_title), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        // ---- Last night ----
        item(key = "last") {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(AppTheme.ext.card).padding(20.dp).testTag("sleep-last"),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.Bedtime, Night, size = 36.dp, corner = 11.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(if (last != null && last.end.isAfter(Instant.now().minus(Duration.ofHours(36)))) R.string.sleep_last_night else R.string.sleep_latest),
                        style = MaterialTheme.typography.titleSmall, color = AppTheme.ext.textSecondary)
                }
                Spacer(Modifier.height(12.dp))
                if (last != null) {
                    val mins = Duration.between(last.start, last.end).toMinutes().toInt()
                    Text(TimeFormat.duration(ctx, mins), fontSize = 40.sp, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("sleep-duration"))
                    Text(stringResource(R.string.sleep_from_to, t(last.start), t(last.end), WatchSleep.appName(ctx, last.fromApp)),
                        style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
                } else {
                    Text(stringResource(if (watch == null) R.string.sleep_empty_pick else R.string.sleep_empty_wait), style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            checking -> stringResource(R.string.sleep_checking)
                            checked != null -> stringResource(R.string.sleep_checked, TimeFormat.durationBetween(ctx, checked!!, Instant.now()))
                            else -> stringResource(R.string.sleep_not_checked)
                        },
                        style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary, modifier = Modifier.weight(1f),
                    )
                    if (hcGranted) Text(
                        stringResource(R.string.sleep_check_now), style = MaterialTheme.typography.labelLarge, color = Cobalt,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(AppTheme.ext.groupedBackground)
                            .clickable(role = Role.Button) { scope.launch { check() } }.testTag("sleep-refresh").padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                asleep?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.sleep_asleep_now, t(it)), style = MaterialTheme.typography.labelLarge, color = Night)
                }
            }
        }

        // ---- The past week ----
        if (nights.isNotEmpty()) item(key = "week") {
            SectionHeader(stringResource(R.string.sleep_week))
            GroupedCard(Modifier.testTag("sleep-week")) { WeekChart(nights.sortedByDescending { it.end }.take(7).reversed(), zone) }
        }

        // ---- Usual hours ----
        item(key = "usual") {
            SectionHeader(stringResource(R.string.sleep_usual))
            GroupedCard {
                ListRow(
                    if (usual != null) stringResource(R.string.sleep_pattern, clock(usual.startMinute), clock(usual.endMinute))
                    else stringResource(R.string.sleep_learning, TimeFormat.number(ctx, learned.coerceAtMost(SleepTracker.NIGHTS_TO_LEARN)), TimeFormat.number(ctx, SleepTracker.NIGHTS_TO_LEARN)),
                    subtitle = stringResource(if (usual != null) R.string.sleep_usual_sub else R.string.sleep_learning_sub),
                    leading = { IconTile(Icons.Rounded.Bedtime, Night) }, modifier = Modifier.testTag("sleep-usual"),
                )
                if (usual != null) {
                    RowDivider()
                    ListRow(stringResource(R.string.sleep_match_now), titleColor = Cobalt, modifier = Modifier.testTag("sleep-match"), onClick = {
                        scope.launch {
                            WatchSleep.applyPattern(ctx, usual, ctx.getString(R.string.sleep_default_name))
                            android.widget.Toast.makeText(ctx, ctx.getString(R.string.sleep_matched, clock(usual.startMinute), clock(usual.endMinute)), android.widget.Toast.LENGTH_SHORT).show()
                        }
                    })
                }
                RowDivider()
                ListRow(stringResource(R.string.sleep_auto), subtitle = stringResource(R.string.sleep_auto_sub),
                    trailing = { AppSwitch(autoMatch, { autoMatch = it; WatchSleep.setAutoMatch(ctx, it) }, tag = "sleep-auto") })
            }
        }

        // ---- Live ----
        item(key = "live") {
            SectionHeader(stringResource(R.string.sleep_live_section))
            GroupedCard {
                val fromWatch = watch == WatchSleep.Watch.WEAR_OS
                ListRow(stringResource(R.string.sleep_live),
                    subtitle = stringResource(when {
                        fromWatch -> R.string.sleep_live_sub_watch
                        usual != null -> R.string.sleep_live_sub_smart
                        else -> R.string.sleep_live_sub
                    }),
                    trailing = { AppSwitch(liveSleep, { on ->
                        if (!on || fromWatch || SmartAuto.hasActivityPermission(ctx)) setLive(on)
                        else if (Build.VERSION.SDK_INT >= 29) activity.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    }, tag = "sleep-live") })
                RowDivider()
                ListRow(stringResource(R.string.sleep_morning), subtitle = stringResource(R.string.sleep_morning_sub),
                    leading = { IconTile(Icons.Rounded.NotificationsActive, Violet) },
                    trailing = { AppSwitch(morning, { morning = it; SleepTracker.setMorningSummary(ctx, it) }, tag = "sleep-morning") })
            }
            SectionFooter(stringResource(R.string.sleep_watch_footer))
        }

        // ---- Watch ----
        item(key = "watch") {
            SectionHeader(stringResource(R.string.watch_your))
            GroupedCard(Modifier.testTag("sleep-watch")) {
                ListRow(
                    watch?.let { stringResource(watchName(it)) } ?: stringResource(R.string.watch_choose_title),
                    subtitle = watch?.let { stringResource(watchGets(it)) } ?: stringResource(R.string.watch_choose_sub),
                    titleColor = if (watch == null) Cobalt else MaterialTheme.colorScheme.onSurface,
                    leading = { IconTile(Icons.Rounded.Watch, Violet) },
                    chevron = true, modifier = Modifier.testTag("watch-pick"), onClick = { watchPicker = true },
                )
                watch?.let { w ->
                    RowDivider()
                    WatchSteps(w, hcAvailable, hcGranted, onChecked = { scope.launch { check() } }) { hcLauncher.launch(SleepTracker.permissions(ctx)) }
                    if (w.readsHealthConnect && hcGranted && bgSupported && !bgGranted) {
                        RowDivider()
                        ListRow(stringResource(R.string.sleep_bg), subtitle = stringResource(R.string.sleep_bg_sub), titleColor = Cobalt,
                            modifier = Modifier.testTag("sleep-bg"), onClick = { hcLauncher.launch(SleepTracker.permissions(ctx)) })
                    }
                }
            }
            if (watchPicker) WatchPicker(watch, { w ->
                watch = w; watchPicker = false
                WatchSleep.setWatch(ctx, w); WatchSleep.syncLive(ctx); SleepTracker.schedule(ctx)
                scope.launch { check() }
            }) { watchPicker = false }
        }
    }
}

/** Each night as a bar from bedtime to wake-up on an 8 pm to noon axis, with its length. */
@Composable
private fun WeekChart(nights: List<WatchSleep.Night>, zone: ZoneId) {
    val ctx = LocalContext.current
    val bar = Night
    val track = AppTheme.ext.groupedBackground
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        nights.forEach { n ->
            val s = n.start.atZone(zone); val e = n.end.atZone(zone)
            // Minutes since 8 pm of the evening the night began, so the axis runs 8 pm to noon (960 min).
            fun pos(h: Int, m: Int) = (((h * 60 + m) - 20 * 60 + 1440) % 1440).coerceIn(0, 960) / 960f
            val from = pos(s.hour, s.minute); val to = pos(e.hour, e.minute).coerceAtLeast(from + 0.02f)
            val mins = Duration.between(n.start, n.end).toMinutes().toInt()
            val day = TimeFormat.digits(ctx, e.toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("EEE", TimeFormat.locale(ctx))))
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics { contentDescription = "$day ${TimeFormat.duration(ctx, mins)}" }) {
                Text(day, style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary, modifier = Modifier.width(40.dp))
                Canvas(Modifier.weight(1f).height(14.dp)) {
                    drawRoundRect(track, size = size, cornerRadius = CornerRadius(size.height / 2))
                    drawRoundRect(bar, topLeft = Offset(size.width * from, 0f), size = Size(size.width * (to - from), size.height), cornerRadius = CornerRadius(size.height / 2))
                }
                Text(short(ctx, mins), style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.width(64.dp).padding(start = 8.dp))
            }
        }
        // Three ticks under the bars: 8 pm at the start, 4 am in the middle, noon at the end.
        Row {
            Spacer(Modifier.width(40.dp))
            androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                listOf(20 to Alignment.CenterStart, 4 to Alignment.Center, 12 to Alignment.CenterEnd).forEach { (h, a) ->
                    Text(TimeFormat.time(ctx, h, 0), style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textSecondary,
                        maxLines = 1, modifier = Modifier.align(a))
                }
            }
            Spacer(Modifier.width(64.dp))
        }
    }
}

/** A night's length short enough for the chart column: "7h 40m", "৭ঘ ৪০মি" in Bangla, or "7时40分" in Chinese. */
private fun short(ctx: android.content.Context, mins: Int): String {
    val h = mins / 60; val m = mins % 60
    if (TimeFormat.isBangla(ctx)) return TimeFormat.digits(ctx, if (m == 0) "${h}ঘ" else "${h}ঘ ${m}মি")
    if (TimeFormat.isChinese(ctx)) return when {
        h > 0 && m > 0 -> "${h}时${m}分"
        h > 0 -> "${h}小时"
        else -> "${m}分"
    }
    return TimeFormat.duration(ctx, mins)
}
