package com.emtiaj.dndscheduler.ui.salah

import com.emtiaj.dndscheduler.ui.components.aurora
import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.AsrMethod
import com.emtiaj.dndscheduler.engine.CalcMethod
import com.emtiaj.dndscheduler.engine.City
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.LocationHelper
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.RamadanMode
import com.emtiaj.dndscheduler.engine.PrayerTiming
import com.emtiaj.dndscheduler.engine.JamaatRule
import androidx.compose.runtime.mutableIntStateOf
import com.emtiaj.dndscheduler.engine.WorldCities
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.Pill
import com.emtiaj.dndscheduler.ui.components.PillButton
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SearchField
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.components.SegmentedControl
import com.emtiaj.dndscheduler.ui.components.StepperRow
import com.emtiaj.dndscheduler.ui.settings.ChoiceDialog
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import com.emtiaj.dndscheduler.ui.util.modeLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

val Emerald = Color(0xFF12A150)
private val EmeraldSoft = Color(0xFF34D399)

/** Next prayer, with the previous one, both as instants. Shared by the Salah tab and the home card. */
data class PrayerMoment(val prayer: Prayer, val at: Instant, val jumuah: Boolean, val adhan: Instant = at)

data class NextPrayerInfo(val prev: PrayerMoment, val next: PrayerMoment, val quietFrom: Instant?, val quietTo: Instant?, val jamaat: Boolean)

/**
 * With adhan timing the countdown runs to the next adhan. With jamaat timing it runs to
 * the next jamaat, since that is when people actually pray (Dhuhr adhan may be at 11:57
 * but the jamaat at 1:30).
 */
fun nextPrayerInfo(cfg: PrayerConfig, now: Instant): NextPrayerInfo {
    val zone = cfg.zone
    val today = now.atZone(zone).toLocalDate()
    val jamaat = cfg.timing == com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT
    val all = (-1L..1L).flatMap { d ->
        val date = today.plusDays(d)
        val day = PrayerSilence.times(cfg, date)
        day.times.map { (p, t) ->
            val adhan = ZonedDateTime.of(date, t, zone).toInstant()
            val at = if (jamaat) PrayerSilence.jamaatTime(cfg, date, p, day).at.toInstant() else adhan
            PrayerMoment(p, at, p == Prayer.DHUHR && date.dayOfWeek == java.time.DayOfWeek.FRIDAY, adhan)
        }
    }.sortedBy { it.at }
    val i = all.indexOfFirst { it.at.isAfter(now) }.coerceAtLeast(1)
    val next = all[i]
    val enabled = cfg.enabled && next.prayer in cfg.enabledPrayers
    val w = if (enabled) PrayerSilence.window(cfg, next.adhan.atZone(zone).toLocalDate(), next.prayer) else null
    return NextPrayerInfo(all[i - 1], next, w?.first?.toInstant(), w?.second?.toInstant(), jamaat)
}

fun placeName(ctx: Context, c: City): String = if (TimeFormat.isBangla(ctx) && c.nameBn.isNotBlank()) c.nameBn else c.name

fun methodName(ctx: Context, m: CalcMethod): String = ctx.getString(
    when (m) {
        CalcMethod.KARACHI -> R.string.method_karachi
        CalcMethod.MWL -> R.string.method_mwl
        CalcMethod.ISNA -> R.string.method_isna
        CalcMethod.EGYPT -> R.string.method_egypt
        CalcMethod.MAKKAH -> R.string.method_makkah
        CalcMethod.IFB -> R.string.method_ifb
        CalcMethod.DUBAI -> R.string.method_dubai
        CalcMethod.KUWAIT -> R.string.method_kuwait
        CalcMethod.QATAR -> R.string.method_qatar
        CalcMethod.GULF -> R.string.method_gulf
        CalcMethod.SINGAPORE -> R.string.method_singapore
        CalcMethod.MALAYSIA -> R.string.method_malaysia
        CalcMethod.INDONESIA -> R.string.method_indonesia
        CalcMethod.TURKEY -> R.string.method_turkey
        CalcMethod.TEHRAN -> R.string.method_tehran
        CalcMethod.FRANCE -> R.string.method_france
        CalcMethod.RUSSIA -> R.string.method_russia
    }
)

object SalahTags {
    const val PART = "salah-part"
    const val WIZARD = "salah-wizard"
    const val TIMETABLES = "salah-timetables"
    const val SHARE = "salah-share"
    const val MORE = "salah-more"
    const val MASTER = "salah-master"
    const val LOCATION = "salah-location"
    const val METHOD = "salah-method"
    const val USE_GPS = "salah-gps"
}

object SalahPart { const val TODAY = 0; const val SETUP = 1 }

@Composable
fun SalahScreen(
    vm: MainViewModel,
    padding: PaddingValues,
    onOpenTimetables: () -> Unit = {},
    onOpenShare: () -> Unit = {},
    onOpenMosques: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val status by vm.timeline.collectAsStateWithLifecycle()
    val cfg = settings.prayer
    val now = status.now
    val zone = cfg.zone
    val date = now.atZone(zone).toLocalDate()
    val today = remember(cfg, date) { PrayerSilence.times(cfg, date) }
    val info = remember(cfg, now.epochSecond / 60) { nextPrayerInfo(cfg, now) }
    val ramadan = cfg.isRamadan(date)
    var part by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(SalahPart.TODAY) }
    var placeDialog by remember { mutableStateOf(false) }
    var methodDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Prayer?>(null) }
    var editingJumuah by remember { mutableStateOf(false) }
    var moreOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val jamaatMode = cfg.timing == PrayerTiming.JAMAAT
    var wizard by remember { mutableStateOf(false) }
    val season = cfg.season(date)
    val hasSeasons = cfg.seasons.summer != null || cfg.seasons.ramadan != null
    val pendingWizard by vm.pendingSalahWizard.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(pendingWizard) {
        if (pendingWizard) { vm.consumeSalahWizard(); part = SalahPart.SETUP; wizard = true }
    }
    val pendingSetup by vm.pendingSalahSetup.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(pendingSetup) {
        if (pendingSetup) { vm.consumeSalahSetup(); part = SalahPart.SETUP }
    }

    LargeTitleList(
        title = stringResource(R.string.tab_salah),
        subtitle = TimeFormat.hijri(ctx, cfg.hijri(date)),
        contentPadding = padding,
    ) {
        item(key = "part") {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SegmentedControl(
                    listOf(stringResource(R.string.salah_part_today), stringResource(R.string.salah_part_setup)),
                    part, { part = it }, modifier = Modifier.testTag(SalahTags.PART),
                )
            }
        }

        if (part == SalahPart.TODAY) {
            item(key = "next") { NextPrayerCard(cfg, info, now) }
            if (ramadan) item(key = "ramadan") { RamadanCard(cfg, today, now) }

            item(key = "master") {
                Spacer(Modifier.height(8.dp))
                GroupedCard {
                    ListRow(
                        title = stringResource(R.string.salah_silence),
                        subtitle = stringResource(if (cfg.enabled) R.string.salah_master_on else R.string.salah_intro),
                        leading = { IconTile(Icons.Rounded.NotificationsActive, Emerald) },
                        trailing = {
                            AppSwitch(cfg.enabled, {
                                vm.updatePrayer(cfg.copy(enabled = it))
                                if (it && !vm.salahTipShown()) { vm.markSalahTip(); wizard = true }
                            }, tag = SalahTags.MASTER)
                        },
                    )
                    RowDivider()
                    ListRow(
                        title = placeName(ctx, cfg.place),
                        subtitle = listOf(
                            WorldCities.countryName(cfg.place.country),
                            if (cfg.place.id == City.GPS_ID) ctx.getString(R.string.from_your_location) else null,
                        ).filterNot { it.isNullOrBlank() }.joinToString(" · "),
                        leading = { IconTile(Icons.Rounded.Place, Brand.Azure) },
                        chevron = true,
                        modifier = Modifier.testTag(SalahTags.LOCATION),
                        onClick = { placeDialog = true },
                    )
                }
            }

            item(key = "times") {
                SectionHeader(stringResource(R.string.todays_times)) {
                    if (jamaatMode && hasSeasons) Pill(seasonLabel(ctx, season, cfg).cap(), Emerald)
                }
                GroupedCard {
                    today.times.entries.forEachIndexed { i, (p, t) ->
                        if (i > 0) RowDivider(16.dp)
                        val on = p in cfg.enabledPrayers
                        val jumuah = p == Prayer.DHUHR && date.dayOfWeek == java.time.DayOfWeek.FRIDAY
                        val (ws, we) = PrayerSilence.window(cfg, date, p, today)
                        val j = if (jamaatMode) PrayerSilence.jamaatTime(cfg, date, p, today) else null
                        val isNext = p == info.next.prayer && info.next.adhan.atZone(zone).toLocalDate() == date
                        val range = TimeFormat.range(ctx, ws.toInstant(), we.toInstant(), zone)
                        PrayerRow(
                            name = FocusEngine.prayerLabel(ctx, p, jumuah),
                            time = TimeFormat.time(ctx, j?.at?.toLocalTime() ?: t),
                            quiet = when {
                                j != null -> stringResource(R.string.adhan_x, TimeFormat.time(ctx, t)) + "\n" +
                                    (if (on && cfg.enabled) stringResource(R.string.quiet_range, range) else stringResource(R.string.rings_normally))
                                on && cfg.enabled -> stringResource(R.string.quiet_range, range)
                                else -> stringResource(R.string.rings_normally)
                            },
                            highlight = isNext,
                            checked = on,
                            tag = "prayer-" + p.name.lowercase(),
                        ) { v -> vm.updatePrayer(cfg.copy(enabledPrayers = if (v) cfg.enabledPrayers + p else cfg.enabledPrayers - p)) }
                    }
                }
                SectionFooter(
                    (if (jamaatMode) stringResource(R.string.times_are_jamaat) + " " else "") +
                        stringResource(R.string.sunrise_x, TimeFormat.time(ctx, today.sunrise)) + " · " +
                        stringResource(R.string.method_used_x, methodName(ctx, cfg.effectiveMethod))
                )
            }
            if (!jamaatMode) item(key = "jamaat-nudge") {
                Spacer(Modifier.height(8.dp))
                GroupedCard {
                    ListRow(
                        title = stringResource(R.string.salah_nudge_title), subtitle = stringResource(R.string.salah_nudge_sub),
                        leading = { IconTile(Icons.Rounded.Mosque, Emerald) }, chevron = true,
                        onClick = { part = SalahPart.SETUP },
                    )
                }
            }
            // Today's times come first; the tracker and the tools follow.
            item(key = "tracker") { PrayerTrackerCard(date, now.epochSecond / 60) }
            item(key = "tools") { SalahToolsGrid(cfg, date, onOpenMosques, onOpenCalendar) }
        } else {
            // ---- Setup: the same three steps as the guided setup ----
            item(key = "guided") {
                GroupedCard(Modifier.padding(top = 4.dp)) {
                    ListRow(
                        title = stringResource(R.string.wizard_open), subtitle = stringResource(R.string.wizard_open_sub),
                        leading = { IconTile(Icons.Rounded.AutoAwesome, Emerald) }, chevron = true,
                        modifier = Modifier.testTag(SalahTags.WIZARD), onClick = { wizard = true },
                    )
                }
            }
            item(key = "step1") {
                SectionHeader(stringResource(R.string.step_x, TimeFormat.number(ctx, 1), stringResource(R.string.wizard_place_title)))
                GroupedCard {
                    ListRow(
                        title = placeName(ctx, cfg.place),
                        subtitle = listOf(
                            WorldCities.countryName(cfg.place.country),
                            if (cfg.place.id == City.GPS_ID) ctx.getString(R.string.from_your_location) else null,
                        ).filterNot { it.isNullOrBlank() }.joinToString(" · "),
                        leading = { IconTile(Icons.Rounded.Place, Brand.Azure) },
                        chevron = true,
                        modifier = Modifier.testTag(SalahTags.LOCATION + "-setup"),
                        onClick = { placeDialog = true },
                    )
                }
            }
            item(key = "step2") {
                SectionHeader(stringResource(R.string.step_x, TimeFormat.number(ctx, 2), stringResource(R.string.wizard_times_title)))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        SegmentedControl(
                            listOf(stringResource(R.string.timing_adhan), stringResource(R.string.timing_jamaat)),
                            cfg.timing.ordinal,
                            { vm.updatePrayer(cfg.copy(timing = PrayerTiming.entries[it])) },
                            modifier = Modifier.testTag("salah-timing"),
                        )
                    }
                    if (jamaatMode) {
                        val set = cfg.set(season)
                        Prayer.entries.forEach { p ->
                            RowDivider(16.dp)
                            val j = PrayerSilence.jamaatTime(cfg, date, p, today)
                            ListRow(
                                title = FocusEngine.prayerLabel(ctx, p, false),
                                subtitle = if (j.adjusted && !j.friday) stringResource(R.string.jamaat_adjusted, TimeFormat.time(ctx, j.at.toLocalTime())) else null,
                                trailing = { Text(ruleLabel(ctx, set.jamaat[p] ?: cfg.rule(p)), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                                chevron = true,
                                modifier = Modifier.testTag("jamaat-" + p.name.lowercase()),
                                onClick = { editing = p },
                            )
                        }
                        RowDivider(16.dp)
                        ListRow(
                            title = stringResource(R.string.jumuah),
                            trailing = { Text(TimeFormat.time(ctx, set.jumuahTime / 60, set.jumuahTime % 60), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                            chevron = true,
                            modifier = Modifier.testTag("jamaat-jumuah"),
                            onClick = { editingJumuah = true },
                        )
                    }
                }
                SectionFooter(
                    if (!jamaatMode) stringResource(R.string.timing_adhan_footer)
                    else if (hasSeasons) stringResource(R.string.season_editing_x, seasonLabel(ctx, season, cfg))
                    else stringResource(R.string.jamaat_footer)
                )
                if (jamaatMode) {
                    Spacer(Modifier.height(10.dp))
                    GroupedCard {
                        ListRow(
                            title = stringResource(R.string.timetables_title),
                            subtitle = if (hasSeasons) stringResource(R.string.timetables_on, seasonLabel(ctx, season, cfg)) else stringResource(R.string.timetables_sub),
                            leading = { IconTile(Icons.Rounded.CalendarMonth, Color(0xFFE08A00)) }, chevron = true,
                            modifier = Modifier.testTag(SalahTags.TIMETABLES), onClick = onOpenTimetables,
                        )
                        RowDivider()
                        ListRow(
                            title = stringResource(R.string.share_times_title), subtitle = stringResource(R.string.share_times_sub),
                            leading = { IconTile(Icons.Rounded.QrCode2, Color(0xFF5B5BD6)) }, chevron = true,
                            modifier = Modifier.testTag(SalahTags.SHARE), onClick = onOpenShare,
                        )
                    }
                }
            }
            item(key = "step3") {
                SectionHeader(stringResource(R.string.step_x, TimeFormat.number(ctx, 3), stringResource(R.string.wizard_length_title)))
                GroupedCard {
                    QuietLengthRows(cfg, ctx, onChange = vm::updatePrayer)
                    RowDivider(16.dp)
                    ListRow(
                        title = stringResource(R.string.headsup_setting),
                        subtitle = stringResource(R.string.headsup_setting_sub),
                        trailing = { AppSwitch(cfg.headsUp, { vm.updatePrayer(cfg.copy(headsUp = it)) }) },
                    )
                    RowDivider(16.dp)
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.how_quiet), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(10.dp))
                        SegmentedControl(FocusMode.entries.map { modeLabel(ctx, it, true) }, cfg.mode.ordinal, { vm.updatePrayer(cfg.copy(mode = FocusMode.entries[it])) })
                    }
                }
                if (!jamaatMode) SectionFooter(stringResource(R.string.jumuah_footer))
            }

            item(key = "tracker-settings") {
                SectionHeader(stringResource(R.string.tracker_title))
                GroupedCard { TrackerAskRow() }
            }

            item(key = "ramadan-settings") {
                SectionHeader(stringResource(R.string.ramadan))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.ramadan_mode), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(10.dp))
                        SegmentedControl(
                            listOf(stringResource(R.string.auto), stringResource(R.string.on), stringResource(R.string.off)),
                            cfg.ramadan.ordinal, { vm.updatePrayer(cfg.copy(ramadan = RamadanMode.entries[it])) },
                        )
                    }
                    RowDivider(16.dp)
                    StepperRow(stringResource(R.string.taraweeh), cfg.taraweehMinutes, 0, 150, 15,
                        format = { if (it == 0) ctx.getString(R.string.off) else TimeFormat.duration(ctx, it) },
                        subtitle = stringResource(R.string.taraweeh_sub)) { vm.updatePrayer(cfg.copy(taraweehMinutes = it)) }
                }
                SectionFooter(stringResource(R.string.ramadan_footer))
            }

            // 4.2: Tahajjud before Fajr and the two Eid prayers.
            item(key = "extra-prayers") {
                SectionHeader(stringResource(R.string.extra_prayers))
                GroupedCard {
                    ListRow(
                        stringResource(R.string.tahajjud), subtitle = stringResource(R.string.tahajjud_sub),
                        trailing = { AppSwitch(cfg.tahajjud, { vm.updatePrayer(cfg.copy(tahajjud = it)) }, tag = "tahajjud-switch") },
                    )
                    if (cfg.tahajjud) {
                        RowDivider(16.dp)
                        StepperRow(stringResource(R.string.tahajjud_length), cfg.tahajjudMinutes, 15, 120, 15,
                            format = { TimeFormat.duration(ctx, it) }) { vm.updatePrayer(cfg.copy(tahajjudMinutes = it)) }
                        RowDivider(16.dp)
                        StepperRow(stringResource(R.string.tahajjud_before_fajr), cfg.tahajjudBeforeFajr, 0, 120, 15,
                            format = { TimeFormat.duration(ctx, it) }) { vm.updatePrayer(cfg.copy(tahajjudBeforeFajr = it)) }
                    }
                    RowDivider(16.dp)
                    ListRow(
                        stringResource(R.string.eid_prayer), subtitle = stringResource(R.string.eid_prayer_sub),
                        trailing = { AppSwitch(cfg.eid, { vm.updatePrayer(cfg.copy(eid = it)) }, tag = "eid-switch") },
                    )
                    if (cfg.eid) {
                        RowDivider(16.dp)
                        StepperRow(stringResource(R.string.eid_time), cfg.eidTime, 6 * 60, 11 * 60, 15,
                            format = { TimeFormat.time(ctx, it / 60, it % 60) }) { vm.updatePrayer(cfg.copy(eidTime = it)) }
                        RowDivider(16.dp)
                        StepperRow(stringResource(R.string.eid_length), cfg.eidMinutes, 30, 150, 15,
                            format = { TimeFormat.duration(ctx, it) }) { vm.updatePrayer(cfg.copy(eidMinutes = it)) }
                    }
                }
                SectionFooter(stringResource(R.string.extra_prayers_footer))
            }

            item(key = "more") {
                SectionHeader(stringResource(R.string.calculation))
                GroupedCard {
                    ListRow(
                        title = stringResource(R.string.salah_more), subtitle = stringResource(R.string.salah_more_sub),
                        leading = { IconTile(Icons.Rounded.Tune, Color(0xFF5B6B84)) },
                        trailing = {
                            Icon(
                                if (moreOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null,
                                tint = AppTheme.ext.textTertiary,
                            )
                        },
                        modifier = Modifier.testTag(SalahTags.MORE), onClick = { moreOpen = !moreOpen },
                    )
                    if (moreOpen) {
                        RowDivider(16.dp)
                        ListRow(
                            title = stringResource(R.string.calc_method),
                            subtitle = methodName(ctx, cfg.effectiveMethod) + if (cfg.methodAuto) " · " + ctx.getString(R.string.auto_for_country) else "",
                            chevron = true, modifier = Modifier.testTag(SalahTags.METHOD), onClick = { methodDialog = true },
                        )
                        RowDivider(16.dp)
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.asr_method), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(10.dp))
                            // Shows the Asr actually in use (Hanafi for Bangladesh). Picking the
                            // country's own choice keeps it automatic, so moving countries still updates it.
                            val countryAsr = AsrMethod.forCountry(cfg.place.country)
                            SegmentedControl(
                                listOf(stringResource(R.string.asr_hanafi), stringResource(R.string.asr_standard)),
                                if (cfg.effectiveAsr == AsrMethod.HANAFI) 0 else 1,
                                { i ->
                                    val pick = if (i == 0) AsrMethod.HANAFI else AsrMethod.STANDARD
                                    vm.updatePrayer(cfg.copy(asrAuto = pick == countryAsr, asr = pick))
                                },
                                modifier = Modifier.testTag("salah-asr"),
                            )
                        }
                        RowDivider(16.dp)
                        StepperRow(stringResource(R.string.hijri_adjust), cfg.hijriOffset, -2, 2, 1,
                            format = { TimeFormat.digits(ctx, (if (it > 0) "+" else "") + it) },
                            subtitle = TimeFormat.hijri(ctx, cfg.hijri(date))) { vm.updatePrayer(cfg.copy(hijriOffset = it)) }
                    }
                }
                if (moreOpen) SectionFooter(stringResource(R.string.calc_footer_v3))
            }
        }
    }

    if (placeDialog) {
        PlaceDialog(cfg, onDismiss = { placeDialog = false }) { place ->
            placeDialog = false
            vm.updatePrayer(
                if (place.isCustom) cfg.copy(cityId = place.id, customPlace = place)
                else cfg.copy(cityId = place.id, customPlace = null)
            )
        }
    }
    editing?.let { p ->
        val set = cfg.set(season)
        JamaatDialog(
            title = FocusEngine.prayerLabel(ctx, p, false),
            rule = set.jamaat[p] ?: cfg.rule(p),
            adhan = today.times.getValue(p),
            allowAfterAdhan = true,
            onDismiss = { editing = null },
        ) { r -> editing = null; vm.updatePrayer(cfg.withSet(season, set.copy(jamaat = set.jamaat + (p to r)))) }
    }
    if (editingJumuah) {
        val set = cfg.set(season)
        JamaatDialog(
            title = stringResource(R.string.jumuah),
            rule = JamaatRule(true, set.jumuahTime),
            adhan = today.times.getValue(Prayer.DHUHR),
            allowAfterAdhan = false,
            onDismiss = { editingJumuah = false },
        ) { r -> editingJumuah = false; vm.updatePrayer(cfg.withSet(season, set.copy(jumuahTime = r.minutes))) }
    }
    if (methodDialog) {
        val auto = CalcMethod.forCountry(cfg.place.country)
        val options = listOf(ctx.getString(R.string.auto_method_x, methodName(ctx, auto))) + CalcMethod.entries.map { methodName(ctx, it) }
        ChoiceDialog(
            title = stringResource(R.string.calc_method),
            options = options,
            selected = if (cfg.methodAuto) 0 else cfg.method.ordinal + 1,
            onDismiss = { methodDialog = false },
        ) { i ->
            methodDialog = false
            vm.updatePrayer(if (i == 0) cfg.copy(methodAuto = true) else cfg.copy(methodAuto = false, method = CalcMethod.entries[i - 1]))
        }
    }
    if (wizard) {
        SalahWizard(vm, onClose = { wizard = false })
    }
}

/** How long the phone stays quiet, for adhan or jamaat timing. Shared by Setup and the guided setup. */
@Composable
fun QuietLengthRows(cfg: PrayerConfig, ctx: Context, onChange: (PrayerConfig) -> Unit) {
    if (cfg.timing == PrayerTiming.JAMAAT) {
        StepperRow(stringResource(R.string.before_jamaat), cfg.beforeMinutes, 0, 45, 5, format = { TimeFormat.duration(ctx, it) }, tag = "before-jamaat") {
            onChange(cfg.copy(beforeMinutes = it))
        }
        RowDivider(16.dp)
        StepperRow(stringResource(R.string.after_jamaat), cfg.afterMinutes, 5, 60, 5, format = { TimeFormat.duration(ctx, it) }) {
            onChange(cfg.copy(afterMinutes = it))
        }
        RowDivider(16.dp)
        StepperRow(stringResource(R.string.jumuah_before), cfg.jumuahBeforeMinutes, 0, 90, 15, format = { TimeFormat.duration(ctx, it) },
            subtitle = stringResource(R.string.jumuah_before_sub)) {
            onChange(cfg.copy(jumuahBeforeMinutes = it))
        }
    } else {
        StepperRow(
            stringResource(R.string.start_label), cfg.delayMinutes, 0, 30, 5,
            format = { if (it == 0) ctx.getString(R.string.at_adhan) else ctx.getString(R.string.x_after_adhan, TimeFormat.duration(ctx, it)) },
        ) { onChange(cfg.copy(delayMinutes = it)) }
        RowDivider(16.dp)
        StepperRow(stringResource(R.string.stay_quiet_for), cfg.durationMinutes, 10, 90, 5, format = { TimeFormat.duration(ctx, it) }) {
            onChange(cfg.copy(durationMinutes = it))
        }
        RowDivider(16.dp)
        StepperRow(stringResource(R.string.jumuah_duration), cfg.jumuahMinutes, 30, 150, 15, format = { TimeFormat.duration(ctx, it) }) {
            onChange(cfg.copy(jumuahMinutes = it))
        }
    }
}

/** First letter upper case, for labels that stand alone. */
fun String.cap(): String = replaceFirstChar { it.titlecase() }

/** "summer times", "Ramadan times", or "winter times" when a summer timetable exists. */
fun seasonLabel(ctx: Context, s: com.emtiaj.dndscheduler.engine.Season, cfg: PrayerConfig): String = ctx.getString(
    when (s) {
        com.emtiaj.dndscheduler.engine.Season.SUMMER -> R.string.season_summer
        com.emtiaj.dndscheduler.engine.Season.RAMADAN -> R.string.season_ramadan
        com.emtiaj.dndscheduler.engine.Season.MAIN -> if (cfg.seasons.summer != null) R.string.season_winter else R.string.season_main
    }
)

fun ruleLabel(ctx: Context, r: JamaatRule): String =
    if (r.fixed) TimeFormat.time(ctx, r.minutes / 60, r.minutes % 60)
    else if (r.minutes == 0) ctx.getString(R.string.at_adhan)
    else ctx.getString(R.string.x_after_adhan, TimeFormat.duration(ctx, r.minutes))

/** Pick a fixed jamaat time, or "N minutes after adhan" for prayers that move with the sun. */
@Composable
internal fun JamaatDialog(title: String, rule: JamaatRule, adhan: java.time.LocalTime, allowAfterAdhan: Boolean, onDismiss: () -> Unit, onSave: (JamaatRule) -> Unit) {
    val ctx = LocalContext.current
    var fixed by remember { mutableStateOf(rule.fixed || !allowAfterAdhan) }
    val start = if (rule.fixed) rule.minutes else (adhan.hour * 60 + adhan.minute + rule.minutes) % 1440
    var h by remember { mutableIntStateOf(start / 60) }
    var m by remember { mutableIntStateOf(start % 60) }
    var after by remember { mutableIntStateOf(if (rule.fixed) 10 else rule.minutes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.ext.card,
        title = { Text(title) },
        text = {
            Column {
                Text(stringResource(R.string.adhan_today_x, TimeFormat.time(ctx, adhan)), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                Spacer(Modifier.height(12.dp))
                if (allowAfterAdhan) {
                    SegmentedControl(
                        listOf(stringResource(R.string.fixed_time), stringResource(R.string.after_adhan)),
                        if (fixed) 0 else 1, { fixed = it == 0 }, modifier = Modifier.testTag("jamaat-kind"),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                if (fixed) {
                    com.emtiaj.dndscheduler.ui.components.WheelTimePicker(
                        h, m, android.text.format.DateFormat.is24HourFormat(ctx), ctx.getString(R.string.am) to ctx.getString(R.string.pm),
                        { TimeFormat.digits(ctx, it) }, { nh, nm -> h = nh; m = nm },
                    )
                    Text(stringResource(R.string.fixed_time_hint), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                } else {
                    StepperRow(stringResource(R.string.after_adhan), after, 0, 90, 5, format = { TimeFormat.duration(ctx, it) }) { after = it }
                    Text(stringResource(R.string.after_adhan_hint), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(if (fixed) JamaatRule(true, h * 60 + m) else JamaatRule(false, after)) }, modifier = Modifier.testTag("jamaat-save")) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PrayerRow(name: String, time: String, quiet: String, highlight: Boolean, checked: Boolean, tag: String, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp)
            .clickable(role = Role.Switch, onClickLabel = name) { onToggle(!checked) }
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(34.dp).clip(RoundedCornerShape(2.dp)).background(if (highlight) Emerald else Color.Transparent))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                if (highlight) { Spacer(Modifier.width(8.dp)); Pill(stringResource(R.string.next_label), Emerald) }
            }
            Text(quiet, style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Text(time, style = MaterialTheme.typography.titleMedium, color = if (checked) MaterialTheme.colorScheme.onSurface else AppTheme.ext.textTertiary)
        Spacer(Modifier.width(12.dp))
        AppSwitch(checked, onToggle, label = name)
    }
}

/** The big card: next prayer, a progress arc from the previous one, and when the phone goes quiet. */
@Composable
fun NextPrayerCard(cfg: PrayerConfig, info: NextPrayerInfo, now: Instant, compact: Boolean = false, onClick: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val total = (info.next.at.epochSecond - info.prev.at.epochSecond).coerceAtLeast(1)
    val target = ((now.epochSecond - info.prev.at.epochSecond).toFloat() / total).coerceIn(0f, 1f)
    // The ring fills up to "now" when the card appears, and its tip breathes.
    val motion = com.emtiaj.dndscheduler.ui.components.rememberMotion()
    val fill = remember { androidx.compose.animation.core.Animatable(if (motion) 0f else target) }
    LaunchedEffect(target) { fill.animateTo(target, androidx.compose.animation.core.tween(1_000, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    val done = fill.value
    val pulse = com.emtiaj.dndscheduler.ui.components.rememberPulse(2_000)
    // In the last hour the countdown ticks every second.
    val seconds = com.emtiaj.dndscheduler.ui.components.rememberSecondsLeft(info.next.at.takeIf { it.isBefore(now.plusSeconds(3_600)) })
    val name = FocusEngine.prayerLabel(ctx, info.next.prayer, info.next.jumuah)
    Box(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF06261B), Color(0xFF0B3B2B), Color(0xFF0F5A3F))))
            .aurora(true, EmeraldSoft)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .testTag("next-prayer-card")
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(if (compact) 76.dp else 104.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = size.minDimension * 0.09f
                    val r = Size(size.width - sw, size.height - sw)
                    val o = Offset(sw / 2, sw / 2)
                    drawArc(Color.White.copy(alpha = 0.14f), -90f, 360f, false, o, r, style = Stroke(sw, cap = StrokeCap.Round))
                    drawArc(EmeraldSoft, -90f, 360f * done, false, o, r, style = Stroke(sw, cap = StrokeCap.Round))
                    if (pulse > 0f && done > 0f) {
                        val a = Math.toRadians(360.0 * done - 90)
                        val tip = Offset(center.x + r.width / 2 * kotlin.math.cos(a).toFloat(), center.y + r.height / 2 * kotlin.math.sin(a).toFloat())
                        drawCircle(EmeraldSoft.copy(alpha = 0.5f * (1f - pulse)), sw * (0.5f + 0.9f * pulse), tip)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val cdStyle = (if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
                        .copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                    if (seconds != null) com.emtiaj.dndscheduler.ui.components.RollingText(seconds, cdStyle, Color.White)
                    else Text(TimeFormat.countdown(ctx, now, info.next.at), style = cdStyle, color = Color.White)
                    if (!compact) Text(stringResource(R.string.left_label), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (info.jamaat) R.string.next_jamaat else R.string.next_prayer).uppercase(), style = MaterialTheme.typography.labelSmall, color = EmeraldSoft, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(name, style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium, color = Color.White,
                        maxLines = 1, softWrap = false)
                    Spacer(Modifier.width(8.dp))
                    Text(TimeFormat.time(ctx, info.next.at.atZone(cfg.zone).toLocalTime()), style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(bottom = 3.dp))
                }
                Spacer(Modifier.height(4.dp))
                val sub = when {
                    !cfg.enabled -> ctx.getString(R.string.salah_off_hint)
                    info.quietFrom == null -> ctx.getString(R.string.prayer_rings_x, name)
                    else -> ctx.getString(R.string.quiet_range, TimeFormat.range(ctx, info.quietFrom, info.quietTo!!, cfg.zone))
                }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                if (!compact) {
                    Spacer(Modifier.height(2.dp))
                    Text(placeName(ctx, cfg.place), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f))
                }
            }
        }
    }
}

/** Sehri and Iftar, shown through Ramadan. */
@Composable
fun RamadanCard(cfg: PrayerConfig, today: com.emtiaj.dndscheduler.engine.DayPrayerTimes, now: Instant) {
    val ctx = LocalContext.current
    val zone = cfg.zone
    val date = now.atZone(zone).toLocalDate()
    val sehri = ZonedDateTime.of(date, today.sehriEnd, zone).toInstant()
    val iftar = ZonedDateTime.of(date, today.iftar, zone).toInstant()
    val tomorrowSehri = remember(cfg, date) { ZonedDateTime.of(date.plusDays(1), PrayerSilence.times(cfg, date.plusDays(1)).sehriEnd, zone).toInstant() }
    val (label, target) = when {
        now.isBefore(sehri) -> R.string.sehri_ends_in to sehri
        now.isBefore(iftar) -> R.string.iftar_in to iftar
        else -> R.string.sehri_ends_in to tomorrowSehri
    }
    GroupedCard(Modifier.padding(top = 4.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ramadan_day_x, TimeFormat.number(ctx, cfg.hijri(date).day)), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Pill(stringResource(label, TimeFormat.durationBetween(ctx, now, target)), Emerald)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeTile(Icons.Rounded.DarkMode, stringResource(R.string.sehri_ends), TimeFormat.time(ctx, today.sehriEnd), Modifier.weight(1f))
                TimeTile(Icons.Rounded.LightMode, stringResource(R.string.iftar), TimeFormat.time(ctx, today.iftar), Modifier.weight(1f))
            }
        }
        RowDivider(16.dp)
        var alarm by remember { mutableStateOf(false) }
        ListRow(
            title = stringResource(R.string.sehri_alarm), subtitle = stringResource(R.string.sehri_alarm_sub),
            leading = { IconTile(Icons.Rounded.Alarm, Emerald) }, chevron = true,
            modifier = Modifier.testTag("sehri-alarm"), onClick = { alarm = true },
        )
        if (alarm) SehriAlarmDialog(cfg, date) { alarm = false }
    }
}

/** Pick how long before Sehri ends; the Clock app opens with the alarm filled in. */
@Composable
private fun SehriAlarmDialog(cfg: PrayerConfig, date: java.time.LocalDate, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var before by remember { mutableStateOf(45) }
    val at = remember(before, cfg, date) { com.emtiaj.dndscheduler.engine.SehriAlarm.time(cfg, date, before) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sehri_alarm)) },
        text = {
            Column {
                Text(stringResource(R.string.sehri_alarm_how), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.emtiaj.dndscheduler.engine.SehriAlarm.CHOICES.forEach { m ->
                        val on = m == before
                        Text(
                            TimeFormat.duration(ctx, m),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Emerald else AppTheme.ext.groupedBackground)
                                .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { before = m }
                                .testTag("sehri-$m").padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.sehri_alarm_at, TimeFormat.time(ctx, at)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("sehri-at"))
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                if (!com.emtiaj.dndscheduler.engine.SehriAlarm.open(ctx, at, ctx.getString(R.string.sehri_alarm_label)))
                    android.widget.Toast.makeText(ctx, ctx.getString(R.string.sehri_alarm_no_clock), android.widget.Toast.LENGTH_LONG).show()
                onDismiss()
            }, modifier = Modifier.testTag("sehri-set")) { Text(stringResource(R.string.sehri_alarm_set)) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun TimeTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, time: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(AppTheme.ext.groupedBackground).padding(12.dp)) {
        Icon(icon, null, tint = Emerald, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary)
        Text(time, style = MaterialTheme.typography.titleMedium)
    }
}

/** Search any city, or use the phone's location once. */
@Composable
fun PlaceDialog(cfg: PrayerConfig, onDismiss: () -> Unit, onSelect: (City) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var locating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var askGps by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(com.emtiaj.dndscheduler.engine.Cities.all) }
    androidx.compose.runtime.LaunchedEffect(q) {
        results = withContext(Dispatchers.Default) { WorldCities.search(ctx, q) }
    }

    fun locate() {
        locating = true; error = null
        scope.launch {
            val loc = withContext(Dispatchers.IO) { LocationHelper.currentLocation(ctx) }
            locating = false
            if (loc == null) error = ctx.getString(R.string.location_failed)
            else onSelect(withContext(Dispatchers.Default) { LocationHelper.placeFor(ctx, loc) })
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locate() else error = ctx.getString(R.string.location_denied)
    }

    if (askGps) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askGps = false },
        icon = { Icon(Icons.Rounded.MyLocation, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(stringResource(R.string.salah_location_disclosure_title)) },
        text = {
            Column(Modifier.testTag("salah-gps-disclosure")) {
                Text(stringResource(R.string.salah_location_disclosure_text))
                PrivacyLink()
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { askGps = false; permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }, modifier = Modifier.testTag("salah-gps-agree")) {
                Text(stringResource(R.string.mosque_disclosure_ok))
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { askGps = false }) { Text(stringResource(R.string.mosque_disclosure_no)) } },
    )

    // A plain Dialog, not AlertDialog: AlertDialog measures its content twice (intrinsics),
    // and a text field inside that can keep the layout busy on some screen sizes.
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 24.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(AppTheme.ext.card).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
            ) {
                Text(stringResource(R.string.choose_place), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Azure.copy(alpha = 0.10f))
                        .clickable(role = Role.Button) {
                            // Prominent disclosure first, then Android's permission screen.
                            if (LocationHelper.hasPermission(ctx)) locate() else askGps = true
                        }
                        .testTag(SalahTags.USE_GPS)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (locating) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.MyLocation, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(stringResource(R.string.use_my_location), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.use_my_location_sub), style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textSecondary)
                    }
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.danger, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(10.dp))
                SearchField(q, { q = it }, stringResource(R.string.search_city))
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(results, key = { it.id }) { c ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onSelect(c) }.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(placeName(ctx, c), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    listOf(WorldCities.region(c), WorldCities.countryName(c.country)).filter { it.isNotBlank() }.joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textSecondary,
                                )
                            }
                            if (c.id == cfg.cityId) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                }
            }
    }
}

/** A friendly nudge on the home screen when Salah Silence is off. */
@Composable
fun SalahPromo(onOpen: () -> Unit) {
    GroupedCard(Modifier.padding(top = 4.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Emerald.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.NotificationsActive, null, tint = Emerald)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.salah_promo_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.salah_promo_text), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            PillButton(stringResource(R.string.set_up), onOpen, color = Emerald)
        }
    }
}
