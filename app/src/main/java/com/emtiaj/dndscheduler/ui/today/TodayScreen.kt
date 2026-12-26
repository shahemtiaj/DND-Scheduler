package com.emtiaj.dndscheduler.ui.today

import android.content.Context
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FlightLand
import androidx.compose.material.icons.rounded.TouchApp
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusStatus
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.CircleIconButton
import com.emtiaj.dndscheduler.ui.components.DialArc
import com.emtiaj.dndscheduler.ui.components.FocusDial
import com.emtiaj.dndscheduler.ui.components.Haptics
import com.emtiaj.dndscheduler.ui.components.RollingText
import com.emtiaj.dndscheduler.ui.components.aurora
import com.emtiaj.dndscheduler.ui.components.starfield
import com.emtiaj.dndscheduler.ui.components.rememberFloat
import com.emtiaj.dndscheduler.ui.components.rememberMotion
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import com.emtiaj.dndscheduler.ui.components.enterOnce
import com.emtiaj.dndscheduler.ui.components.rememberHapticView
import com.emtiaj.dndscheduler.ui.components.rememberSecondsLeft
import androidx.compose.animation.togetherWith
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.Pill
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.components.SegmentedControl
import com.emtiaj.dndscheduler.ui.components.WheelPicker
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
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Test tags so automated tests can find every button on this screen. */
object TodayTags {
    const val HERO_PRIMARY = "hero-primary"
    const val HERO_EXTEND = "hero-extend"
    const val QUICK_PREFIX = "quick-"
    const val QUICK_EXTEND = "quick-extend"
    const val QUICK_END = "quick-end"
    const val MASTER = "master-switch"
    const val SCHEDULE_PREFIX = "schedule-"
    const val SCHEDULE_SWITCH_PREFIX = "schedule-switch-"
    const val SCHEDULE_MORE_PREFIX = "schedule-more-"
    const val ACCESS_ALLOW = "access-allow"
    const val ADD = "add-schedule"
    const val TIMER = "action-timer"
    const val TIMER_STOP = "timer-stop"
    const val VACATION = "action-vacation"
    const val QUICK_START = "quick-start"
    const val QUICK_MORE = "quick-more"
    const val HERO_PLUS_TEN = "hero-plus-ten"
}

@Composable
fun TodayScreen(
    vm: MainViewModel,
    padding: PaddingValues,
    snackbar: SnackbarHostState,
    onOpenPrayer: () -> Unit,
    onOpenAutomations: () -> Unit = {},
    onOpenReliability: () -> Unit = {},
    targets: TutorialTargets = remember { TutorialTargets() },
    update: com.emtiaj.dndscheduler.ui.update.UpdateUi? = null,
) {
    val ctx = LocalContext.current
    val status by vm.timeline.collectAsStateWithLifecycle()
    val schedules by vm.schedules.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val perms by vm.permissions.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var editing by remember { mutableStateOf<DndSchedule?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showCustomQuick by remember { mutableStateOf(false) }
    var showAccess by remember { mutableStateOf(false) }
    var showWhatsNew by remember { mutableStateOf(settings.onboardingDone && settings.seenVersion < MainViewModel.WHATS_NEW_VERSION) }
    var showVacation by remember { mutableStateOf(false) }
    var showQuickSheet by remember { mutableStateOf(false) }
    val health by vm.health.collectAsStateWithLifecycle()
    val relLog by vm.reliabilityLog.collectAsStateWithLifecycle()
    com.emtiaj.dndscheduler.ui.update.ReviewPromptEffect(relLog)
    var lateDismissed by remember { mutableStateOf(com.emtiaj.dndscheduler.data.Prefs.get(ctx).lateNudgeDismissed) }
    // 4.2: a new time zone, and a schedule the user keeps making by hand.
    var travelCity by remember { mutableStateOf<com.emtiaj.dndscheduler.engine.City?>(null) }
    var suggestion by remember { mutableStateOf<com.emtiaj.dndscheduler.engine.Suggestions.Suggestion?>(null) }
    LaunchedEffect(settings.prayer.cityId, settings.prayer.enabled) {
        travelCity = runCatching { com.emtiaj.dndscheduler.engine.Travel.suggestion(ctx) }.getOrNull()
    }
    LaunchedEffect(Unit) {
        suggestion = runCatching { com.emtiaj.dndscheduler.engine.Suggestions.find(ctx) }.getOrNull()
    }
    var setupDismissed by remember { mutableStateOf(com.emtiaj.dndscheduler.data.Prefs.get(ctx).setupNudgeDismissed) }

    LaunchedEffect(Unit) { vm.purgeDeleted() }

    fun say(message: String, action: String? = null, onAction: (() -> Unit)? = null) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(message, action, duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    /** Every action that changes DND first checks that Android lets us do it. */
    fun withAccess(block: () -> Unit) {
        if (perms.dnd) block() else showAccess = true
    }

    fun onQuickStarted(minutes: Int?, until: Instant?) {
        when {
            until == null -> say(ctx.getString(R.string.snack_quiet_until_off), ctx.getString(R.string.undo)) { vm.endNow() }
            minutes == null -> say(ctx.getString(R.string.snack_quiet_until_alarm, TimeFormat.time(ctx, until)), ctx.getString(R.string.undo)) { vm.endNow() }
            else -> say(ctx.getString(R.string.snack_quiet_for, TimeFormat.duration(ctx, minutes), TimeFormat.time(ctx, until)), ctx.getString(R.string.undo)) { vm.endNow() }
        }
    }

    fun startQuick(minutes: Int?, mode: FocusMode? = null) = withAccess {
        vm.startQuick(minutes, mode) { until -> onQuickStarted(minutes, until) }
    }

    fun startMosque() = withAccess {
        vm.startAtMosque { until -> if (until != null) say(ctx.getString(R.string.mosque_done, TimeFormat.time(ctx, until))) }
    }

    fun turnOff() = withAccess {
        vm.endNow { pausedUntil ->
            if (pausedUntil != null) {
                say(ctx.getString(R.string.paused_until_x, TimeFormat.time(ctx, pausedUntil)), ctx.getString(R.string.undo)) { vm.resumeAfterPause() }
            } else {
                say(ctx.getString(R.string.snack_dnd_off))
            }
        }
    }

    fun extend(minutes: Int) = vm.extendQuick(minutes) { until ->
        if (until != null) say(ctx.getString(R.string.snack_extended, TimeFormat.time(ctx, until)))
    }

    /** "+10 min" on a running prayer or schedule. */
    fun plusTen() = vm.extendCurrent(10) { until ->
        say(if (until != null) ctx.getString(R.string.snack_plus_ten, TimeFormat.time(ctx, until)) else ctx.getString(R.string.snack_plus_ten_max))
    }

    fun deleteWithUndo(s: DndSchedule) {
        vm.delete(s.id)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(ctx.getString(R.string.deleted_x, s.name), ctx.getString(R.string.undo), duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) vm.undoDelete(s.id) else vm.purgeDeleted()
        }
    }

    fun skip(s: DndSchedule) {
        when {
            !settings.masterEnabled -> say(ctx.getString(R.string.skip_needs_master))
            !s.isEnabled -> say(ctx.getString(R.string.skip_needs_enabled))
            else -> vm.skipNext(s.id) { w ->
                if (w == null) say(ctx.getString(R.string.snack_nothing_to_skip))
                else say(ctx.getString(R.string.snack_skipping, s.name, windowText(ctx, w, status.now)), ctx.getString(R.string.undo)) { vm.clearSkip(s.id) }
            }
        }
    }

    val dateText = remember(status.now.epochSecond / 3600, settings.prayer.hijriOffset) {
        val locale = ctx.resources.configuration.locales[0]
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
        val today = LocalDate.now()
        TimeFormat.digits(ctx, today.format(DateTimeFormatter.ofPattern(pattern, locale))) + "  ·  " + TimeFormat.hijri(ctx, settings.prayer.hijri(today))
    }
    val greeting = stringResource(greetingRes(LocalTime.now()))

    LargeTitleList(
        title = greeting,
        subtitle = dateText,
        contentPadding = padding,
        actions = {
            Box(Modifier.tutorialTarget(targets, "add")) {
                CircleIconButton(Icons.Rounded.Add, stringResource(R.string.new_schedule), onClick = { editing = null; showEditor = true }, filled = true, tag = TodayTags.ADD)
            }
        },
    ) {
        if (update != null && update.available) {
            item(key = "update") { UpdateCard(update.downloaded, update.onClick) }
        }
        item(key = "hero") { Box(Modifier.enterOnce("home-hero", 0)) {
            HeroCard(
                modifier = Modifier.tutorialTarget(targets, "hero"),
                s = status,
                hasAccess = perms.dnd,
                onAllow = { SystemIntents.dndAccess(ctx) },
                onTurnOff = ::turnOff,
                onResume = { vm.resumeAfterPause(); say(ctx.getString(R.string.snack_resumed)) },
                onExtend = { extend(15) },
                onPlusTen = ::plusTen,
                quickMinutes = settings.tileMinutes,
                onQuick = { m -> startQuick(m) },
                onMore = { showQuickSheet = true },
                showMosque = settings.prayer.enabled,
                onMosque = ::startMosque,
            )
        } }
        settings.timer?.let { t ->
            if (t.endsAt.isAfter(status.now)) item(key = "timer") { Box(Modifier.enterOnce("home-timer", 1)) { TimerCard(t, status.now) { vm.stopTimer(); say(ctx.getString(R.string.snack_timer_stopped)) } } }
        }

        attentionFor(perms, health, setupDismissed, lateTimes = lateCount(relLog, lateDismissed))?.let { kind ->
            item(key = "attention") { Box(Modifier.enterOnce("home-attention", 1)) {
                AttentionCard(
                    kind = kind,
                    modeLabel = vm.modeDisabledLabel(),
                    onFix = {
                        when (kind) {
                            Attention.EXACT -> SystemIntents.exactAlarms(ctx)
                            Attention.MODE_OFF -> {
                                runCatching { ctx.startActivity(com.emtiaj.dndscheduler.engine.ZenModes.settingsIntent(ctx, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                vm.clearModeWarning()
                            }
                            Attention.BACKGROUND -> com.emtiaj.dndscheduler.ui.util.OemSettings.open(ctx, com.emtiaj.dndscheduler.ui.util.OemSettings.batteryIntents(ctx))
                            Attention.SETUP, Attention.LATE -> onOpenReliability()
                        }
                    },
                    onLater = {
                        val now = System.currentTimeMillis()
                        if (kind == Attention.LATE) {
                            com.emtiaj.dndscheduler.data.Prefs.get(ctx).lateNudgeDismissed = now
                            lateDismissed = now
                        } else {
                            com.emtiaj.dndscheduler.data.Prefs.get(ctx).setupNudgeDismissed = now
                            setupDismissed = now
                        }
                    },
                )
            } }
        }

        // ---- 4.2: offers ----
        travelCity?.let { city ->
            item(key = "travel") { Box(Modifier.enterOnce("home-travel", 1)) {
                val name = com.emtiaj.dndscheduler.ui.salah.placeName(ctx, city)
                SuggestCard(
                    Icons.Rounded.FlightLand, com.emtiaj.dndscheduler.ui.salah.Emerald, stringResource(R.string.travel_title), stringResource(R.string.travel_text, name),
                    stringResource(R.string.travel_switch_short, name), "travel-card",
                    onAction = {
                        scope.launch { com.emtiaj.dndscheduler.engine.Travel.switchTo(ctx, city) }
                        travelCity = null
                        say(ctx.getString(R.string.travel_switched, name))
                    },
                    onLater = { com.emtiaj.dndscheduler.engine.Travel.dismiss(ctx); travelCity = null },
                    laterLabel = stringResource(R.string.travel_keep),
                )
            } }
        }
        suggestion?.let { sg ->
            item(key = "suggest") { Box(Modifier.enterOnce("home-suggest", 1)) {
                val from = TimeFormat.time(ctx, sg.startMinute / 60, sg.startMinute % 60)
                val to = TimeFormat.time(ctx, sg.endMinute / 60 % 24, sg.endMinute % 60)
                SuggestCard(
                    Icons.Rounded.AutoAwesome, Brand.Azure, stringResource(R.string.suggest_title),
                    stringResource(R.string.suggest_text, from, TimeFormat.number(ctx, sg.days), to),
                    stringResource(R.string.suggest_make), "suggest-card",
                    onAction = {
                        scope.launch {
                            val id = com.emtiaj.dndscheduler.engine.Suggestions.accept(ctx, sg, ctx.getString(R.string.suggest_name))
                            suggestion = null
                            say(ctx.getString(R.string.suggest_done, from, to), ctx.getString(R.string.undo)) {
                                scope.launch { com.emtiaj.dndscheduler.engine.Suggestions.undo(ctx, id) }
                            }
                        }
                    },
                    onLater = { com.emtiaj.dndscheduler.engine.Suggestions.dismiss(ctx, sg); suggestion = null },
                    laterLabel = stringResource(R.string.suggest_no),
                )
            } }
        }

        // ---- Quick start ----
        // The top card has the one-tap lengths only when nothing is running and access is given.
        // Otherwise (a schedule or prayer running, DND from elsewhere, no access) Quick Focus stays here.
        val heroHasQuick = perms.dnd && status.state == null && !status.systemDndOn
        if (!heroHasQuick) item(key = "quick-h") {
            Box(Modifier.enterOnce("home-quick-h", 2)) { SectionHeader(stringResource(if (status.isQuick) R.string.add_time else R.string.quick_start)) }
        }
        item(key = "quick") { Box(Modifier.enterOnce("home-quick", 2)) {
            val target = Modifier.tutorialTarget(targets, "quick")
            Box {
                if (status.isQuick) {
                    // While Quick Focus runs, the card above has End; here you can add time.
                    val until = status.state?.until
                    Row(Modifier.padding(horizontal = 16.dp).then(target), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (until != null) {
                            QuickTile(stringResource(R.string.action_plus_15), Icons.Rounded.Timer, Modifier.weight(1f), tag = TodayTags.QUICK_EXTEND) { extend(15) }
                            QuickTile(stringResource(R.string.action_plus_30), Icons.Rounded.Timer, Modifier.weight(1f), tag = TodayTags.QUICK_EXTEND + "-30") { extend(30) }
                            QuickTile(stringResource(R.string.action_plus_1h), Icons.Rounded.Timer, Modifier.weight(1f), tag = TodayTags.QUICK_EXTEND + "-60") { extend(60) }
                        } else {
                            QuickTile(stringResource(R.string.action_end), Icons.Rounded.NotificationsOff, Modifier.weight(1f), accent = true, tag = TodayTags.QUICK_END) { turnOff() }
                        }
                    }
                } else if (!heroHasQuick) {
                    QuickFocusCard(
                        minutes = settings.tileMinutes,
                        modifier = target,
                        onStart = { startQuick(settings.tileMinutes) },
                        onMore = { showQuickSheet = true },
                    )
                }
                // Off with access: the one-tap lengths live on the card at the top.
            }
        } }

        // ---- Coming up: the day's plan, schedules and prayers together ----
        val upcoming = status.windows
            .filter { it.source != QuietSource.QUICK && it.end.isAfter(status.now) && it.start.isBefore(status.now.plusSeconds(86_400)) }
            .filter { w -> !(status.isPaused && status.now in w) }
            .take(6)
        if (schedules.isNotEmpty() || settings.prayer.enabled) {
            item(key = "coming-h") { Box(Modifier.enterOnce("home-coming-h", 3)) { SectionHeader(stringResource(R.string.coming_up)) } }
            item(key = "coming") { Box(Modifier.enterOnce("home-coming", 3)) { ComingUp(upcoming, status.now, settings.masterEnabled, onOpenPrayer) } }
        }

        // ---- Salah: Ramadan times, or an invitation to turn it on ----
        if (settings.prayer.enabled) {
            if (settings.prayer.isRamadan(LocalDate.now(settings.prayer.zone))) item(key = "ramadan") { Box(Modifier.enterOnce("home-ramadan", 4)) {
                val today = remember(settings.prayer, status.now.epochSecond / 3600) { PrayerSilence.times(settings.prayer, LocalDate.now(settings.prayer.zone)) }
                Spacer(Modifier.height(8.dp))
                com.emtiaj.dndscheduler.ui.salah.RamadanCard(settings.prayer, today, status.now)
            } }
        } else {
            item(key = "prayer") { Box(Modifier.enterOnce("home-prayer", 4)) {
                SectionHeader(stringResource(R.string.tab_salah))
                com.emtiaj.dndscheduler.ui.salah.SalahPromo(onOpenPrayer)
            } }
        }

        // ---- Schedules ----
        item(key = "sched-h") { Box(Modifier.enterOnce("home-sched-h", 5)) {
            SectionHeader(stringResource(R.string.schedules)) {
                if (schedules.isNotEmpty()) {
                    Text(TimeFormat.digits(ctx, schedules.size.toString()), style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary)
                }
            }
        } }
        if (schedules.isEmpty()) {
            item(key = "empty") { Box(Modifier.enterOnce("home-empty", 5)) {
                EmptySchedules(onTemplate = { t -> editing = t.toSchedule(ctx); showEditor = true }, onCustom = { editing = null; showEditor = true })
            } }
        } else {
            item(key = "master") { Box(Modifier.enterOnce("home-master", 5)) {
                GroupedCard {
                    ListRow(
                        title = stringResource(R.string.auto_schedules),
                        subtitle = when {
                            !settings.masterEnabled -> stringResource(R.string.schedules_paused)
                            settings.vacationUntil > status.now.toEpochMilli() -> {
                                val day = Instant.ofEpochMilli(settings.vacationUntil).atZone(ZoneId.systemDefault()).toLocalDate().minusDays(1)
                                stringResource(R.string.chip_vacation, TimeFormat.dayShort(ctx, day.dayOfWeek) + " " + TimeFormat.number(ctx, day.dayOfMonth))
                            }
                            else -> stringResource(R.string.auto_schedules_on)
                        },
                        onClick = if (settings.vacationUntil > status.now.toEpochMilli()) ({ showVacation = true }) else null,
                        leading = { IconTile(Icons.Rounded.Bedtime, Brand.Azure) },
                        trailing = { AppSwitch(settings.masterEnabled, vm::setMaster, tag = TodayTags.MASTER) },
                    )
                }
                Spacer(Modifier.height(12.dp))
            } }
            items(schedules.size, key = { schedules[it].id }) { i ->
                val s = schedules[i]
                // Cards slide into their new place when one is added, removed or moved.
                Box(Modifier.animateItem().enterOnce("sched-${s.id}", 6 + i)) {
                ScheduleCard(
                    s = s,
                    t = status,
                    dimmed = !settings.masterEnabled,
                    canSkip = settings.masterEnabled && s.isEnabled,
                    onClick = { editing = s; showEditor = true },
                    onToggle = { vm.setEnabled(s.id, it) },
                    onSkip = { skip(s) },
                    onUnskip = { vm.clearSkip(s.id) },
                    onDuplicate = { vm.duplicate(s, ctx.getString(R.string.copy_of, s.name)) },
                    onDelete = { deleteWithUndo(s) },
                )
                }
            }
            item(key = "hint") { Box(Modifier.enterOnce("home-hint", 6)) {
                Text(
                    stringResource(R.string.schedule_hint),
                    style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textTertiary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 10.dp),
                )
            } }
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
    if (showQuickSheet) {
        QuickStartSheet(onDismiss = { showQuickSheet = false }) {
            val alarm = remember { vm.nextAlarm() }
            val d = settings.timerDefaults
            QuickStartSection(
                alarm = alarm,
                timerLabel = if (settings.timer != null) stringResource(R.string.running) else
                    TimeFormat.digits(ctx, ctx.getString(R.string.timer_short, d.workMinutes, d.rounds)),
                onMinutes = { m -> showQuickSheet = false; startQuick(m) },
                onCustom = { showQuickSheet = false; withAccess { showCustomQuick = true } },
                onTimer = {
                    showQuickSheet = false
                    withAccess {
                        if (settings.timer != null) say(ctx.getString(R.string.timer_already))
                        else vm.startTimer { ok -> if (ok) say(ctx.getString(R.string.snack_timer_started, TimeFormat.number(ctx, d.workMinutes)), ctx.getString(R.string.action_stop)) { vm.stopTimer() } }
                    }
                },
                onAlarm = {
                    showQuickSheet = false
                    withAccess {
                        vm.startUntilAlarm { until ->
                            if (until == null) say(ctx.getString(R.string.no_alarm_set)) else onQuickStarted(null, until)
                        }
                    }
                },
                onVacation = { showQuickSheet = false; showVacation = true },
            )
        }
    }
    if (showCustomQuick) {
        CustomQuickDialog(defaultMode = settings.quickDefaultMode, onDismiss = { showCustomQuick = false }) { minutes, mode ->
            showCustomQuick = false
            startQuick(minutes, mode)
        }
    }
    if (showAccess) {
        AccessDialog(
            onDismiss = { showAccess = false },
            onAllow = { showAccess = false; SystemIntents.dndAccess(ctx) },
        )
    }
    if (showVacation) {
        VacationDialog(settings.vacationUntil, settings.vacationKeepPrayer, onDismiss = { showVacation = false }) { until, keep ->
            showVacation = false
            vm.setVacation(until, keep)
            if (until == 0L) say(ctx.getString(R.string.snack_schedules_back))
            else {
                val day = Instant.ofEpochMilli(until).atZone(ZoneId.systemDefault()).toLocalDate().minusDays(1)
                say(ctx.getString(R.string.snack_vacation, TimeFormat.dayShort(ctx, day.dayOfWeek) + " " + TimeFormat.number(ctx, day.dayOfMonth)), ctx.getString(R.string.undo)) { vm.setVacation(0, keep) }
            }
        }
    }
    if (showWhatsNew && !showEditor) {
        WhatsNewDialog(onDismiss = { showWhatsNew = false; vm.markWhatsNewSeen() })
    }
    // After a crash: offer to send what happened, once. It goes by the person's own email.
    var crash by remember { mutableStateOf(com.emtiaj.dndscheduler.engine.CrashLog.pending(ctx)) }
    val crashText = crash
    if (crashText != null && !showWhatsNew && !showEditor) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { com.emtiaj.dndscheduler.engine.CrashLog.clear(ctx); crash = null },
            containerColor = AppTheme.ext.card,
            modifier = Modifier.testTag("crash-dialog"),
            title = { Text(stringResource(R.string.crash_title)) },
            text = { Text(stringResource(R.string.crash_text), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        com.emtiaj.dndscheduler.ui.util.SystemIntents.emailWithBody(ctx, "shahemtiajahmed@gmail.com",
                            "DND Scheduler " + com.emtiaj.dndscheduler.BuildConfig.VERSION_NAME + " crash", crashText)
                        com.emtiaj.dndscheduler.engine.CrashLog.clear(ctx); crash = null
                    },
                    modifier = Modifier.testTag("crash-send"),
                ) { Text(stringResource(R.string.crash_send)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { com.emtiaj.dndscheduler.engine.CrashLog.clear(ctx); crash = null }) {
                    Text(stringResource(R.string.not_now))
                }
            },
        )
    }
}

/** "Tonight 11:00 PM - 6:30 AM" style text for a window. */
private fun windowText(ctx: Context, w: QuietWindow, now: Instant): String {
    val zone = ZoneId.systemDefault()
    val day = w.start.atZone(zone).toLocalDate()
    val today = now.atZone(zone).toLocalDate()
    val dayLabel = when (day) {
        today -> ctx.getString(R.string.day_today)
        today.plusDays(1) -> ctx.getString(R.string.day_tomorrow)
        else -> TimeFormat.dayShort(ctx, day.dayOfWeek)
    }
    return "$dayLabel ${TimeFormat.range(ctx, w.start, w.end)}"
}

// ------------------------------------------------------------------

@Composable
private fun HeroCard(
    modifier: Modifier = Modifier,
    s: FocusStatus,
    hasAccess: Boolean,
    onAllow: () -> Unit,
    onTurnOff: () -> Unit,
    onResume: () -> Unit,
    onExtend: () -> Unit,
    onPlusTen: () -> Unit = {},
    quickMinutes: Int = 60,
    onQuick: (Int?) -> Unit = {},
    onMore: () -> Unit = {},
    showMosque: Boolean = false,
    onMosque: () -> Unit = {},
) {
    val ctx = LocalContext.current
    // "On" follows what the phone is really doing, plus what the app is about to do.
    val on = hasAccess && (s.state != null || s.systemDndOn)
    val ext = AppTheme.ext
    val zone = ZoneId.systemDefault()
    val dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant()
    val arcs = s.windows.mapNotNull { w ->
        val st = (w.start.epochSecond - dayStart.epochSecond) / 86_400f
        val e = if (w.end == Instant.MAX) 1f else (w.end.epochSecond - dayStart.epochSecond) / 86_400f
        if (e <= 0f || st >= 1f) null
        else DialArc(st.coerceAtLeast(0f), e.coerceAtMost(1f), if (w.source == QuietSource.PRAYER) PrayerArc else null)
    }
    val nowFrac = (s.now.epochSecond - dayStart.epochSecond) / 86_400f
    val fg by androidx.compose.animation.animateColorAsState(if (on) Color.White else MaterialTheme.colorScheme.onSurface, label = "hero-fg")
    val fg2 by androidx.compose.animation.animateColorAsState(if (on) Color.White.copy(alpha = 0.78f) else ext.textSecondary, label = "hero-fg2")

    // Going quiet: the night colour spreads out from the dial like ink, and back.
    val motion = rememberMotion()
    val reveal by androidx.compose.animation.core.animateFloatAsState(
        if (on) 1f else 0f,
        if (motion) androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing) else androidx.compose.animation.core.snap(),
        label = "hero-reveal",
    )
    val heroOn = ext.heroOn
    val heroOff = ext.heroOff
    Box(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).then(modifier).fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .drawBehind {
                if (reveal < 1f) drawRect(heroOff)
                if (reveal > 0f) {
                    val c = androidx.compose.ui.geometry.Offset(78.dp.toPx(), 78.dp.toPx())
                    val far = kotlin.math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat()
                    val path = androidx.compose.ui.graphics.Path().apply {
                        addOval(androidx.compose.ui.geometry.Rect(c, far * reveal))
                    }
                    clipPath(path) { drawRect(heroOn) }
                }
            }
            // A light keeps drifting behind the card: bright cyan while quiet, a soft blue glow when not.
            .aurora(true, if (on) Brand.Cyan else Brand.Azure, if (on) 0.32f else if (ext.isDark) 0.20f else 0.10f)
            .starfield(on)
            .then(if (!on && !ext.isDark) Modifier.border(0.7.dp, ext.separator, RoundedCornerShape(28.dp)) else Modifier)
            .animateContentSize()
            .padding(18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FocusDial(arcs = arcs, nowFraction = nowFrac, size = 120.dp, stroke = 11.dp, onDark = on) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val bob = rememberFloat(on)
                        Icon(Icons.Rounded.Bedtime, null, tint = if (on) Brand.Cyan else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp).graphicsLayer { translationY = bob * 2.5f * density; rotationZ = bob * 8f })
                        // Under a day left: a clock that ticks every second.
                        val until = if (hasAccess) s.state?.until?.takeIf { it.isBefore(s.now.plusSeconds(86_400)) } else null
                        val seconds = rememberSecondsLeft(until)
                        if (seconds != null) {
                            RollingText(seconds, MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), fg)
                        } else {
                            Text(
                                if (on) stringResource(R.string.focus_on) else stringResource(R.string.state_off_short),
                                style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 2, textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 74.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    val label = when {
                        !hasAccess -> stringResource(R.string.needs_access_short)
                        s.state != null -> stringResource(R.string.state_quiet_now)
                        s.systemDndOn -> stringResource(R.string.state_dnd_other)
                        s.isPaused -> stringResource(R.string.state_paused)
                        s.next != null -> stringResource(R.string.next_up)
                        else -> stringResource(R.string.focus_off)
                    }
                    Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (on) Brand.Cyan else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    val st = s.state
                    val title = when {
                        !hasAccess -> stringResource(R.string.banner_access_title)
                        st != null && st.primary.source == QuietSource.QUICK && st.primary.icon == "mosque" -> stringResource(R.string.at_mosque)
                        st != null && st.primary.source == QuietSource.QUICK -> stringResource(R.string.quick_focus)
                        st != null && st.primary.source == QuietSource.TIMER -> stringResource(R.string.focus_timer)
                        st != null -> st.primary.label
                        s.systemDndOn -> stringResource(R.string.dnd_on_title)
                        s.isPaused && s.pausedLabel != null -> stringResource(R.string.x_paused, s.pausedLabel)
                        s.next != null -> s.next.label
                        else -> stringResource(R.string.all_clear)
                    }
                    androidx.compose.animation.AnimatedContent(
                        targetState = title,
                        transitionSpec = {
                            (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(280)) +
                                androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(280)) { it / 3 }) togetherWith
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160))
                        },
                        label = "hero-title",
                    ) { t ->
                        Text(t, style = MaterialTheme.typography.headlineSmall, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(4.dp))
                    val next = s.next
                    val sub = when {
                        !hasAccess -> ctx.getString(R.string.needs_access_hero)
                        st != null -> buildString {
                            append(st.until?.let { ctx.getString(R.string.until_x, TimeFormat.time(ctx, it)) } ?: com.emtiaj.dndscheduler.engine.FocusEngine.noEndText(ctx, st.primary.source))
                            append(" · ")
                            append(modeLabel(ctx, st.mode))
                        }
                        s.systemDndOn -> ctx.getString(R.string.dnd_on_outside)
                        s.isPaused && s.pausedUntil != null -> ctx.getString(R.string.paused_until_x, TimeFormat.time(ctx, s.pausedUntil))
                        next != null -> ctx.getString(
                            R.string.next_quiet_at_in, TimeFormat.time(ctx, next.start),
                            TimeFormat.durationBetween(ctx, s.now, next.start),
                        )
                        else -> ctx.getString(R.string.nothing_planned_long)
                    }
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = fg2)
                }
            }
            val buttons: List<Triple<String, String, () -> Unit>> = when {
                !hasAccess -> listOf(Triple(stringResource(R.string.allow_access), TodayTags.ACCESS_ALLOW, onAllow))
                s.state != null -> buildList {
                    if (s.isQuick && s.state.until != null) add(Triple(stringResource(R.string.action_plus_15), TodayTags.HERO_EXTEND, onExtend))
                    val src = s.state.primary.source
                    if (!s.isQuick && src != QuietSource.TIMER && s.state.until != null) add(Triple(stringResource(R.string.action_plus_10), TodayTags.HERO_PLUS_TEN, onPlusTen))
                    add(Triple(stringResource(if (s.isQuick) R.string.action_end else R.string.action_turn_off_now), TodayTags.HERO_PRIMARY, onTurnOff))
                }
                s.systemDndOn -> listOf(Triple(stringResource(R.string.action_turn_off), TodayTags.HERO_PRIMARY, onTurnOff))
                s.isPaused -> listOf(Triple(stringResource(R.string.resume_schedule), TodayTags.HERO_PRIMARY, onResume))
                else -> emptyList()
            }
            if (buttons.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    buttons.forEach { (text, tag, click) -> HeroButton(text, on, Modifier.weight(1f), tag, click) }
                }
            } else if (hasAccess && !on) {
                // Off: going quiet is one tap, right here. The usual length is the filled one.
                val lengths = (listOf(30, 60, 120) + quickMinutes).distinct().sorted().let { if (it.size > 3) it.filter { m -> m == quickMinutes || m != 120 }.take(3) else it }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.testTag("hero-quick"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    lengths.forEach { m ->
                        HeroChip(TimeFormat.duration(ctx, m), primary = m == quickMinutes, Modifier.weight(1f),
                            tag = if (m == quickMinutes) TodayTags.QUICK_START else TodayTags.QUICK_PREFIX + "hero-" + m) { onQuick(m) }
                    }
                    HeroChip(stringResource(R.string.quick_options), primary = false, Modifier.weight(1.15f), tag = TodayTags.QUICK_MORE, icon = Icons.Rounded.Tune, onClick = onMore)
                }
                if (showMosque) {
                    // 4.2: one tap at the mosque door, for Janazah or a jamaat the timetable doesn't know.
                    Spacer(Modifier.height(8.dp))
                    HeroChip(stringResource(R.string.at_mosque), primary = false, Modifier.fillMaxWidth(), tag = "hero-mosque",
                        icon = Icons.Rounded.Mosque, onClick = onMosque)
                }
            }
        }
    }
}

private val PrayerArc = Color(0xFF34D399)

private fun sourceIcon(w: QuietWindow): ImageVector = when (w.source) {
    QuietSource.CALENDAR -> Icons.Rounded.Event
    QuietSource.CHARGING -> Icons.Rounded.Bolt
    QuietSource.PLACE -> Icons.Rounded.Mosque
    QuietSource.DRIVING -> Icons.Rounded.DirectionsCar
    QuietSource.SLEEP_TRACK -> Icons.Rounded.Bedtime
    QuietSource.TIMER -> Icons.Rounded.Timer
    else -> scheduleIcon(w.icon)
}

@Composable
private fun HeroChip(text: String, primary: Boolean, modifier: Modifier, tag: String, icon: ImageVector? = null, onClick: () -> Unit) {
    val i = remember { MutableInteractionSource() }
    val haptic = rememberHapticView()
    val ext = AppTheme.ext
    Row(
        modifier.pressScale(i).height(46.dp).clip(RoundedCornerShape(23.dp))
            .background(if (primary) ext.accentFill else MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.16f else 0.08f))
            .clickable(interactionSource = i, indication = null, role = Role.Button, onClick = { Haptics.confirm(haptic); onClick() })
            .testTag(tag),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1,
            color = if (primary) Color.White else MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun HeroButton(text: String, onDark: Boolean, modifier: Modifier, tag: String, onClick: () -> Unit) {
    val i = remember { MutableInteractionSource() }
    val view = rememberHapticView()
    Box(
        modifier.pressScale(i).height(46.dp).clip(RoundedCornerShape(14.dp))
            .background(if (onDark) Color.White.copy(alpha = 0.18f) else AppTheme.ext.accentFill)
            .clickable(interactionSource = i, indication = null, role = Role.Button, onClick = { Haptics.confirm(view); onClick() })
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    caption: String? = null,
    tag: String? = null,
    onClick: () -> Unit,
) {
    val i = remember { MutableInteractionSource() }
    Column(
        modifier.pressScale(i).clip(RoundedCornerShape(20.dp))
            .background(if (accent) AppTheme.ext.accentFill else AppTheme.ext.card)
            .clickable(interactionSource = i, indication = null, role = Role.Button, onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .semantics { contentDescription = listOfNotNull(caption, label).joinToString(" ") }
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
private fun Banner(icon: ImageVector, tint: Color, title: String, text: String, action: String, onAction: () -> Unit) {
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
                    Modifier.clip(RoundedCornerShape(12.dp)).background(AppTheme.ext.accentFill).clickable(role = Role.Button, onClick = onAction)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text(action, color = Color.White, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun ComingUp(items: List<QuietWindow>, now: Instant, masterEnabled: Boolean, onOpenPrayer: () -> Unit = {}) {
    val ctx = LocalContext.current
    // The next three at a glance; the rest one tap away, so the home screen stays short.
    var all by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // The next prayer always stays in the short list.
    val shown = if (all) items else {
        val firstPrayer = items.firstOrNull { it.source == QuietSource.PRAYER }
        val top = items.take(3)
        if (firstPrayer == null || firstPrayer in top) top else items.filter { it in top || it == firstPrayer }
    }
    GroupedCard {
        if (items.isEmpty()) {
            Text(
                stringResource(if (masterEnabled) R.string.coming_up_empty else R.string.schedules_paused),
                style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
        shown.forEachIndexed { i, w ->
            if (i > 0) RowDivider(60.dp)
            val active = now in w
            val firstPrayer = w.source == QuietSource.PRAYER && shown.indexOfFirst { it.source == QuietSource.PRAYER } == i
            Row(
                Modifier.fillMaxWidth()
                    .then(if (w.source == QuietSource.PRAYER) Modifier.clickable(role = Role.Button, onClick = onOpenPrayer) else Modifier)
                    .then(if (firstPrayer) Modifier.testTag("coming-prayer") else Modifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(sourceIcon(w), if (w.source == QuietSource.PRAYER) PrayerArc else scheduleColor(w.color), size = 30.dp, corner = 9.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(w.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(windowText(ctx, w, now), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary, maxLines = 1)
                }
                if (active) Pill(stringResource(R.string.now_label), MaterialTheme.colorScheme.primary)
                else Text(TimeFormat.durationBetween(ctx, now, w.start), style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary)
            }
        }
        if (items.size > shown.size || all && items.size > 3) {
            RowDivider(16.dp)
            Text(
                if (all) stringResource(R.string.ux_less) else stringResource(R.string.ux_show_all, TimeFormat.number(ctx, items.size)),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { all = !all }.testTag("coming-more")
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScheduleCard(
    s: DndSchedule,
    t: FocusStatus,
    dimmed: Boolean,
    canSkip: Boolean,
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
    val active = t.state != null && (t.state.primary.scheduleId == s.id || t.windows.any { it.scheduleId == s.id && t.now in it })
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
                    .then(if (active) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f + 0.45f * (1f - com.emtiaj.dndscheduler.ui.components.rememberPulse(2_400))), RoundedCornerShape(22.dp)) else Modifier)
                    .combinedClickable(onClick = onClick, onLongClick = { menu = true })
                    .testTag(TodayTags.SCHEDULE_PREFIX + s.id)
                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Switching a schedule on or off fades its colour instead of jumping.
                    val tileAlpha by androidx.compose.animation.core.animateFloatAsState(if (s.isEnabled && !dimmed) 1f else 0.45f, label = "tile-alpha")
                    val timeColor by androidx.compose.animation.animateColorAsState(
                        if (s.isEnabled) MaterialTheme.colorScheme.onSurface else AppTheme.ext.textSecondary, label = "time-color")
                    IconTile(scheduleIcon(s.icon), scheduleColor(s.color).copy(alpha = tileAlpha), size = 42.dp, corner = 12.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (active) {
                                Spacer(Modifier.width(8.dp))
                                Pill(stringResource(R.string.focus_on), MaterialTheme.colorScheme.primary)
                            }
                        }
                        Text(
                            "${TimeFormat.time(ctx, s.startHour, s.startMinute)} - ${TimeFormat.time(ctx, s.endHour, s.endMinute)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = timeColor,
                        )
                        Text(
                            TimeFormat.daysSummary(ctx, s.dayOfWeekSet) + " · " + modeLabel(ctx, s.focusMode),
                            style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AppSwitch(s.isEnabled, onToggle, tag = TodayTags.SCHEDULE_SWITCH_PREFIX + s.id, label = s.name)
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .clickable(role = Role.Button, onClick = { menu = true })
                            .testTag(TodayTags.SCHEDULE_MORE_PREFIX + s.id),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, stringResource(R.string.more_options), tint = AppTheme.ext.textSecondary)
                    }
                }
                AnimatedVisibility(skipped) {
                    Row(
                        Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(AppTheme.ext.groupedBackground)
                            .clickable(role = Role.Button, onClick = onUnskip).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.SkipNext, null, tint = AppTheme.ext.warning, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.skipping_next_tap_undo), style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary)
                    }
                }
            }
            Box(Modifier.align(Alignment.TopEnd)) {
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = AppTheme.ext.card) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.edit)) }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onClick() })
                    if (skipped) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.dont_skip)) }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, null) }, onClick = { menu = false; onUnskip() })
                    } else {
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(stringResource(R.string.skip_next))
                                    if (!canSkip) Text(
                                        stringResource(if (!s.isEnabled) R.string.skip_needs_enabled else R.string.skip_needs_master),
                                        style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textSecondary,
                                    )
                                }
                            },
                            leadingIcon = { Icon(Icons.Rounded.SkipNext, null) },
                            onClick = { menu = false; onSkip() },
                        )
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.duplicate)) }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete), color = AppTheme.ext.danger) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = AppTheme.ext.danger) }, onClick = { menu = false; onDelete() })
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
            Text(stringResource(R.string.empty_text), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary, textAlign = TextAlign.Center)
        }
        ScheduleTemplates.all.take(4).forEachIndexed { i, t ->
            if (i > 0) RowDivider()
            ListRow(
                title = stringResource(t.nameRes),
                subtitle = "${TimeFormat.time(ctx, t.startH, t.startM)} - ${TimeFormat.time(ctx, t.endH, t.endM)} · " +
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
private fun CustomQuickDialog(defaultMode: FocusMode, onDismiss: () -> Unit, onStart: (Int, FocusMode) -> Unit) {
    val ctx = LocalContext.current
    var hours by remember { mutableStateOf(0) }
    var minutes by remember { mutableStateOf(45) }
    var mode by remember { mutableStateOf(defaultMode) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.ext.card,
        title = { Text(stringResource(R.string.custom_quick_title)) },
        text = {
            Column {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(AppTheme.ext.groupedBackground))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        WheelPicker((0..12).map { TimeFormat.digits(ctx, it.toString()) }, hours, { hours = it }, cyclic = false)
                        Text(stringResource(R.string.unit_h), style = MaterialTheme.typography.titleMedium)
                        WheelPicker((0..55 step 5).map { TimeFormat.digits(ctx, "%02d".format(it)) }, minutes / 5, { minutes = it * 5 })
                        Text(stringResource(R.string.unit_m), style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(14.dp))
                SegmentedControl(
                    options = FocusMode.entries.map { modeLabel(ctx, it, short = true) },
                    selected = mode.ordinal, onSelect = { mode = FocusMode.entries[it] },
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onStart((hours * 60 + minutes).coerceAtLeast(5), mode) }) {
                Text(stringResource(R.string.start))
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AccessDialog(onDismiss: () -> Unit, onAllow: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.ext.card,
        icon = { Icon(Icons.Rounded.WarningAmber, null, tint = AppTheme.ext.warning) },
        title = { Text(stringResource(R.string.banner_access_title), textAlign = TextAlign.Center) },
        text = { Text(stringResource(R.string.access_dialog_text)) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onAllow, modifier = Modifier.testTag(TodayTags.ACCESS_ALLOW + "-dialog")) {
                Text(stringResource(R.string.allow_access))
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun WhatsNewDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val items = listOf(
        Triple(Icons.Rounded.Mosque, R.string.wn50_1_title, R.string.wn50_1_text),
        Triple(Icons.Rounded.CalendarMonth, R.string.wn50_2_title, R.string.wn50_2_text),
        Triple(Icons.Rounded.Bedtime, R.string.wn50_3_title, R.string.wn50_3_text),
        Triple(Icons.Rounded.CheckCircle, R.string.wn50_4_title, R.string.wn50_4_text),
        Triple(Icons.Rounded.DirectionsCar, R.string.wn50_5_title, R.string.wn50_5_text),
        Triple(Icons.Rounded.Widgets, R.string.wn50_6_title, R.string.wn50_6_text),
        Triple(Icons.Rounded.Search, R.string.wn50_7_title, R.string.wn50_7_text),
        Triple(Icons.Rounded.Explore, R.string.wn42_7_title, R.string.wn42_7_text),
    )
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(AppTheme.ext.card).testTag("whats-new"),
        ) {
            Box(Modifier.fillMaxWidth().background(AppTheme.ext.heroOn).padding(22.dp)) {
                Column {
                    Text(stringResource(R.string.app_name).uppercase(), style = MaterialTheme.typography.labelMedium, color = Brand.Cyan, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.whats_new_title), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(stringResource(R.string.whats_new_sub), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                }
            }
            androidx.compose.foundation.lazy.LazyColumn(
                Modifier.weight(1f, fill = false).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 18.dp),
            ) {
                items(items) { (icon, title, text) ->
                    Row(verticalAlignment = Alignment.Top) {
                        IconTile(icon, Brand.Azure, size = 32.dp, corner = 9.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                        }
                    }
                }
            }
            Box(
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(AppTheme.ext.accentFill).clickable(role = Role.Button, onClick = onDismiss).testTag("whats-new-ok"),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.got_it), color = Color.White, style = MaterialTheme.typography.labelLarge) }
        }
    }
}
