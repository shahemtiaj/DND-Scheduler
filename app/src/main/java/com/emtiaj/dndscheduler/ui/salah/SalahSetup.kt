package com.emtiaj.dndscheduler.ui.salah

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.JamaatRule
import com.emtiaj.dndscheduler.engine.MosqueCode
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.PrayerTiming
import com.emtiaj.dndscheduler.engine.Season
import com.emtiaj.dndscheduler.engine.SeasonSet
import com.emtiaj.dndscheduler.engine.WorldCities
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
import com.emtiaj.dndscheduler.ui.components.WheelPicker
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import com.emtiaj.dndscheduler.ui.util.SystemIntents
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import com.emtiaj.dndscheduler.ui.util.modeLabel
import java.time.LocalDate
import java.time.format.TextStyle

object SetupTags {
    const val NEXT = "wizard-next"
    const val BACK = "wizard-back"
    const val CLOSE = "wizard-close"
    const val SUMMER = "timetable-summer"
    const val RAMADAN = "timetable-ramadan"
    const val SCAN = "mosque-scan"
    const val PASTE = "mosque-paste"
    const val USE = "mosque-use"
    const val QR = "mosque-qr"
}

// ---------------------------------------------------------------------------------
// Guided setup: place, mosque times, how long
// ---------------------------------------------------------------------------------

/** Three short steps that set up Salah Silence the way the person's mosque prays. */
@Composable
fun SalahWizard(vm: MainViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cfg = settings.prayer
    var step by remember { mutableIntStateOf(0) }
    var placeDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Prayer?>(null) }
    var editingJumuah by remember { mutableStateOf(false) }
    val importer = rememberMosqueImporter(vm)
    val date = LocalDate.now(cfg.zone)
    val today = remember(cfg, date) { PrayerSilence.times(cfg, date) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(AppTheme.ext.groupedBackground).statusBarsPadding().navigationBarsPadding().testTag("salah-wizard-dialog")) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i ->
                        Box(
                            Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp))
                                .background(if (i <= step) Emerald else AppTheme.ext.separator)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(AppTheme.ext.card).clickable(role = Role.Button, onClick = onClose).testTag(SetupTags.CLOSE),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = AppTheme.ext.textSecondary, modifier = Modifier.size(20.dp)) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(
                    TimeFormat.digits(ctx, stringResource(R.string.wizard_step_of, step + 1, 3)),
                    style = MaterialTheme.typography.labelMedium, color = Emerald, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
                Text(
                    stringResource(listOf(R.string.wizard_place_title, R.string.wizard_times_title, R.string.wizard_length_title)[step]),
                    style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(listOf(R.string.wizard_place_text, R.string.wizard_times_text, R.string.wizard_length_text)[step]),
                    style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary, modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(16.dp))
                when (step) {
                    0 -> {
                        GroupedCard {
                            ListRow(
                                title = placeName(ctx, cfg.place),
                                subtitle = WorldCities.countryName(cfg.place.country),
                                leading = { IconTile(Icons.Rounded.Place, Brand.Azure) },
                                trailing = { Text(stringResource(R.string.change), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) },
                                onClick = { placeDialog = true },
                                modifier = Modifier.testTag("wizard-place"),
                            )
                        }
                        SectionFooter(
                            stringResource(R.string.method_used_x, methodName(ctx, cfg.effectiveMethod)) + " · " +
                                stringResource(R.string.wizard_today_fajr, TimeFormat.time(ctx, today.times.getValue(Prayer.FAJR)))
                        )
                    }
                    1 -> {
                        GroupedCard {
                            Column(Modifier.padding(16.dp)) {
                                SegmentedControl(
                                    listOf(stringResource(R.string.timing_adhan), stringResource(R.string.timing_jamaat)),
                                    cfg.timing.ordinal, { vm.updatePrayer(cfg.copy(timing = PrayerTiming.entries[it])) },
                                    modifier = Modifier.testTag("wizard-timing"),
                                )
                            }
                            if (cfg.timing == PrayerTiming.JAMAAT) {
                                Prayer.entries.forEach { p ->
                                    RowDivider(16.dp)
                                    ListRow(
                                        title = FocusEngine.prayerLabel(ctx, p, false),
                                        trailing = { Text(ruleLabel(ctx, cfg.rule(p)), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                                        chevron = true, onClick = { editing = p },
                                        modifier = Modifier.testTag("wizard-jamaat-" + p.name.lowercase()),
                                    )
                                }
                                RowDivider(16.dp)
                                ListRow(
                                    title = stringResource(R.string.jumuah),
                                    trailing = { Text(TimeFormat.time(ctx, cfg.jumuahTime / 60, cfg.jumuahTime % 60), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                                    chevron = true, onClick = { editingJumuah = true },
                                )
                            }
                        }
                        SectionFooter(stringResource(if (cfg.timing == PrayerTiming.JAMAAT) R.string.timing_jamaat_footer else R.string.timing_adhan_footer))
                        if (cfg.timing == PrayerTiming.JAMAAT) {
                            Spacer(Modifier.height(10.dp))
                            GroupedCard {
                                ListRow(
                                    title = stringResource(R.string.wizard_have_code), subtitle = stringResource(R.string.wizard_have_code_sub),
                                    leading = { IconTile(Icons.Rounded.QrCodeScanner, Color(0xFF5B5BD6)) }, chevron = true,
                                    onClick = importer.scan, modifier = Modifier.testTag(SetupTags.SCAN),
                                )
                            }
                        }
                    }
                    else -> {
                        GroupedCard {
                            QuietLengthRows(cfg, ctx, onChange = vm::updatePrayer)
                            RowDivider(16.dp)
                            Column(Modifier.padding(16.dp)) {
                                Text(stringResource(R.string.how_quiet), style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(10.dp))
                                SegmentedControl(FocusMode.entries.map { modeLabel(ctx, it, true) }, cfg.mode.ordinal, { vm.updatePrayer(cfg.copy(mode = FocusMode.entries[it])) })
                            }
                        }
                        val day = date
                        val examples = Prayer.entries.take(2).map { p ->
                            val (a, b) = PrayerSilence.window(cfg, day, p, today)
                            FocusEngine.prayerLabel(ctx, p, false) + " " + TimeFormat.range(ctx, a.toInstant(), b.toInstant(), cfg.zone)
                        }
                        SectionFooter(stringResource(R.string.wizard_length_example, examples.joinToString(" · ")))
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > 0) {
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(16.dp)).background(AppTheme.ext.card)
                            .clickable(role = Role.Button) { step-- }.testTag(SetupTags.BACK),
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(R.string.back), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
                }
                Box(
                    Modifier.weight(2f).height(52.dp).clip(RoundedCornerShape(16.dp)).background(Emerald)
                        .clickable(role = Role.Button) {
                            if (step < 2) step++ else { vm.updatePrayer(cfg.copy(enabled = true)); onClose() }
                        }.testTag(SetupTags.NEXT),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(if (step < 2) R.string.next else R.string.wizard_done), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (placeDialog) {
            PlaceDialog(cfg, onDismiss = { placeDialog = false }) { place ->
                placeDialog = false
                vm.updatePrayer(if (place.isCustom) cfg.copy(cityId = place.id, customPlace = place) else cfg.copy(cityId = place.id, customPlace = null))
            }
        }
        editing?.let { p ->
            JamaatDialog(FocusEngine.prayerLabel(ctx, p, false), cfg.rule(p), today.times.getValue(p), true, { editing = null }) { r ->
                editing = null; vm.updatePrayer(cfg.copy(jamaat = Prayer.entries.associateWith { cfg.rule(it) } + (p to r)))
            }
        }
        if (editingJumuah) {
            JamaatDialog(stringResource(R.string.jumuah), JamaatRule(true, cfg.jumuahTime), today.times.getValue(Prayer.DHUHR), false, { editingJumuah = false }) { r ->
                editingJumuah = false; vm.updatePrayer(cfg.copy(jumuahTime = r.minutes))
            }
        }
        importer.Dialogs()
    }
}

// ---------------------------------------------------------------------------------
// Seasonal timetables
// ---------------------------------------------------------------------------------

@Composable
fun MosqueTimetablesScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cfg = settings.prayer
    val date = LocalDate.now(cfg.zone)
    val today = remember(cfg, date) { PrayerSilence.times(cfg, date) }
    val inUse = cfg.season(date)
    val sets = buildList {
        add(Season.MAIN)
        if (cfg.seasons.summer != null) add(Season.SUMMER)
        if (cfg.seasons.ramadan != null) add(Season.RAMADAN)
    }
    var selected by remember { mutableStateOf(inUse) }
    if (selected !in sets) selected = Season.MAIN
    var editing by remember { mutableStateOf<Prayer?>(null) }
    var editingJumuah by remember { mutableStateOf(false) }
    var dateDialog by remember { mutableStateOf<Boolean?>(null) } // true = summer start, false = winter start

    LargeTitleList(title = stringResource(R.string.timetables_title), onBack = onBack, backLabel = stringResource(R.string.tab_salah)) {
        item {
            SectionFooter(stringResource(R.string.timetables_intro))
            Spacer(Modifier.height(8.dp))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.timetable_summer), subtitle = stringResource(R.string.timetable_summer_sub),
                    leading = { IconTile(Icons.Rounded.WbSunny, Color(0xFFE08A00)) },
                    trailing = {
                        AppSwitch(cfg.seasons.summer != null, { on ->
                            val summer = if (!on) null else if (cfg.place.country.equals("BD", true)) SeasonSet.BANGLADESH_SUMMER else cfg.set(Season.MAIN)
                            vm.updatePrayer(cfg.copy(seasons = cfg.seasons.copy(summer = summer)))
                            if (on) selected = Season.SUMMER
                        }, tag = SetupTags.SUMMER)
                    },
                )
                if (cfg.seasons.summer != null) {
                    RowDivider()
                    ListRow(
                        title = stringResource(R.string.timetable_summer_from),
                        trailing = { Text(monthDay(ctx, cfg.seasons.summerStart), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                        chevron = true, onClick = { dateDialog = true },
                    )
                    RowDivider()
                    ListRow(
                        title = stringResource(R.string.timetable_winter_from),
                        trailing = { Text(monthDay(ctx, cfg.seasons.winterStart), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                        chevron = true, onClick = { dateDialog = false },
                    )
                }
                RowDivider()
                ListRow(
                    title = stringResource(R.string.timetable_ramadan), subtitle = stringResource(R.string.timetable_ramadan_sub),
                    leading = { IconTile(Icons.Rounded.NightsStay, Emerald) },
                    trailing = {
                        AppSwitch(cfg.seasons.ramadan != null, { on ->
                            vm.updatePrayer(cfg.copy(seasons = cfg.seasons.copy(ramadan = if (on) cfg.set(Season.MAIN) else null)))
                            if (on) selected = Season.RAMADAN
                        }, tag = SetupTags.RAMADAN)
                    },
                )
            }
        }
        item {
            SectionHeader(stringResource(R.string.timetable_edit))
            if (sets.size > 1) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    SegmentedControl(sets.map { seasonLabel(ctx, it, cfg).cap() }, sets.indexOf(selected), { selected = sets[it] }, modifier = Modifier.testTag("timetable-pick"))
                }
                Spacer(Modifier.height(8.dp))
            }
            val set = cfg.set(selected)
            GroupedCard {
                Prayer.entries.forEachIndexed { i, p ->
                    if (i > 0) RowDivider(16.dp)
                    ListRow(
                        title = FocusEngine.prayerLabel(ctx, p, false),
                        trailing = { Text(ruleLabel(ctx, set.jamaat[p] ?: cfg.rule(p)), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                        chevron = true, onClick = { editing = p },
                        modifier = Modifier.testTag("timetable-" + p.name.lowercase()),
                    )
                }
                RowDivider(16.dp)
                ListRow(
                    title = stringResource(R.string.jumuah),
                    trailing = { Text(TimeFormat.time(ctx, set.jumuahTime / 60, set.jumuahTime % 60), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.bodyMedium) },
                    chevron = true, onClick = { editingJumuah = true },
                )
            }
            SectionFooter(stringResource(R.string.timetable_in_use, seasonLabel(ctx, inUse, cfg)))
        }
    }

    editing?.let { p ->
        val set = cfg.set(selected)
        JamaatDialog(FocusEngine.prayerLabel(ctx, p, false), set.jamaat[p] ?: cfg.rule(p), today.times.getValue(p), true, { editing = null }) { r ->
            editing = null; vm.updatePrayer(cfg.withSet(selected, set.copy(jamaat = set.jamaat + (p to r))))
        }
    }
    if (editingJumuah) {
        val set = cfg.set(selected)
        JamaatDialog(stringResource(R.string.jumuah), JamaatRule(true, set.jumuahTime), today.times.getValue(Prayer.DHUHR), false, { editingJumuah = false }) { r ->
            editingJumuah = false; vm.updatePrayer(cfg.withSet(selected, set.copy(jumuahTime = r.minutes)))
        }
    }
    dateDialog?.let { summer ->
        MonthDayDialog(
            title = stringResource(if (summer) R.string.timetable_summer_from else R.string.timetable_winter_from),
            value = if (summer) cfg.seasons.summerStart else cfg.seasons.winterStart,
            onDismiss = { dateDialog = null },
        ) { v ->
            dateDialog = null
            vm.updatePrayer(cfg.copy(seasons = if (summer) cfg.seasons.copy(summerStart = v) else cfg.seasons.copy(winterStart = v)))
        }
    }
}

/** "1 April" in the app's language. */
fun monthDay(ctx: Context, v: Int): String {
    val locale = ctx.resources.configuration.locales[0]
    val month = java.time.Month.of((v / 100).coerceIn(1, 12)).getDisplayName(TextStyle.FULL, locale)
    return TimeFormat.digits(ctx, "${v % 100} $month")
}

@Composable
private fun MonthDayDialog(title: String, value: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val ctx = LocalContext.current
    val locale = ctx.resources.configuration.locales[0]
    var month by remember { mutableIntStateOf((value / 100).coerceIn(1, 12)) }
    var day by remember { mutableIntStateOf((value % 100).coerceIn(1, 31)) }
    val maxDay = java.time.YearMonth.of(2024, month).lengthOfMonth()
    if (day > maxDay) day = maxDay
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.ext.card,
        title = { Text(title) },
        text = {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(AppTheme.ext.groupedBackground))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    WheelPicker((1..maxDay).map { TimeFormat.digits(ctx, it.toString()) }, day - 1, { day = it + 1 }, cyclic = false)
                    Spacer(Modifier.width(8.dp))
                    WheelPicker((1..12).map { java.time.Month.of(it).getDisplayName(TextStyle.FULL, locale) }, month - 1, { month = it + 1 }, cyclic = false)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(month * 100 + day) }) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

// ---------------------------------------------------------------------------------
// Share and scan a mosque's times
// ---------------------------------------------------------------------------------

@Composable
fun ShareMosqueScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cfg = settings.prayer
    val code = remember(cfg) { MosqueCode.encode(cfg) }
    val qr = remember(code) { qrBitmap(code, 720) }
    val importer = rememberMosqueImporter(vm)

    LargeTitleList(title = stringResource(R.string.share_times_title), onBack = onBack, backLabel = stringResource(R.string.tab_salah)) {
        item {
            SectionFooter(stringResource(R.string.share_intro))
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF06261B), Color(0xFF0F5A3F)))).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Mosque, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(placeName(ctx, cfg.place), style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.fillMaxWidth(0.82f).aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(14.dp).testTag(SetupTags.QR),
                    contentAlignment = Alignment.Center,
                ) {
                    if (qr != null) Image(qr.asImageBitmap(), stringResource(R.string.share_qr_desc), Modifier.fillMaxSize(), filterQuality = FilterQuality.None)
                }
                Spacer(Modifier.height(14.dp))
                Text(timesLine(ctx, cfg, Season.MAIN), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                if (cfg.seasons.summer != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.season_summer).cap() + ": " + timesLine(ctx, cfg, Season.SUMMER),
                        style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center,
                    )
                }
            }
            if (cfg.timing != PrayerTiming.JAMAAT) SectionFooter(stringResource(R.string.share_needs_jamaat))
        }
        item {
            SectionHeader(stringResource(R.string.share_send))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.share_as_message), subtitle = stringResource(R.string.share_as_message_sub),
                    leading = { IconTile(Icons.Rounded.Share, Emerald) }, chevron = true,
                    onClick = { SystemIntents.share(ctx, mosqueMessage(ctx, cfg)) },
                )
            }
        }
        item {
            SectionHeader(stringResource(R.string.share_get))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.share_scan), subtitle = stringResource(R.string.share_scan_sub),
                    leading = { IconTile(Icons.Rounded.QrCodeScanner, Color(0xFF5B5BD6)) }, chevron = true,
                    onClick = importer.scan, modifier = Modifier.testTag(SetupTags.SCAN),
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.share_paste), subtitle = stringResource(R.string.share_paste_sub),
                    leading = { IconTile(Icons.Rounded.ContentPaste, Color(0xFF0E9FA0)) }, chevron = true,
                    onClick = importer.paste, modifier = Modifier.testTag(SetupTags.PASTE),
                )
            }
            importer.message?.let { SectionFooter(it) }
        }
    }
    importer.Dialogs()
}

/** "Fajr 6:00 AM · Dhuhr 1:30 PM · …" for one timetable. */
fun timesLine(ctx: Context, cfg: PrayerConfig, season: Season): String {
    val set = cfg.set(season)
    return Prayer.entries.joinToString(" · ") { p -> FocusEngine.prayerLabel(ctx, p, false) + " " + ruleLabel(ctx, set.jamaat[p] ?: cfg.rule(p)) } +
        " · " + ctx.getString(R.string.jumuah) + " " + TimeFormat.time(ctx, set.jumuahTime / 60, set.jumuahTime % 60)
}

/** A message people can read, with the code at the end for the app. */
fun mosqueMessage(ctx: Context, cfg: PrayerConfig): String = buildString {
    appendLine(ctx.getString(R.string.share_msg_title, placeName(ctx, cfg.place)))
    appendLine(timesLine(ctx, cfg, Season.MAIN))
    cfg.seasons.summer?.let {
        appendLine(ctx.getString(R.string.share_msg_summer, monthDay(ctx, cfg.seasons.summerStart), monthDay(ctx, cfg.seasons.winterStart)))
        appendLine(timesLine(ctx, cfg, Season.SUMMER))
    }
    cfg.seasons.ramadan?.let {
        appendLine(ctx.getString(R.string.season_ramadan).cap() + ":")
        appendLine(timesLine(ctx, cfg, Season.RAMADAN))
    }
    appendLine()
    appendLine(ctx.getString(R.string.share_msg_how))
    append(MosqueCode.encode(cfg))
}

fun qrBitmap(text: String, size: Int): Bitmap? = runCatching {
    val hints = mapOf(com.google.zxing.EncodeHintType.MARGIN to 0, com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M)
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size, hints)
    val px = IntArray(m.width * m.height)
    for (y in 0 until m.height) for (x in 0 until m.width) px[y * m.width + x] = if (m.get(x, y)) 0xFF0B1C4B.toInt() else 0xFFFFFFFF.toInt()
    Bitmap.createBitmap(px, m.width, m.height, Bitmap.Config.ARGB_8888)
}.getOrNull()

/** Read (with the phone's camera), paste or receive a mosque code, preview it, and use it. */
class MosqueImporter(
    val scan: () -> Unit,
    val paste: () -> Unit,
    /** Text shared into the app from another app. */
    val open: (String) -> Unit,
    val message: String?,
    private val dialogs: @Composable () -> Unit,
) {
    @Composable fun Dialogs() = dialogs()
}

@Composable
fun rememberMosqueImporter(vm: MainViewModel): MosqueImporter {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    var shared by remember { mutableStateOf<MosqueCode.Shared?>(null) }
    var pasting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun found(text: String?) {
        val s = MosqueCode.decode(text)
        if (s == null) message = ctx.getString(R.string.share_not_a_code) else { message = null; shared = s }
    }

    var howTo by remember { mutableStateOf(false) }
    // Reading the QR is left to the phone's own camera, so the app needs no scanner,
    // no camera permission and nothing that talks to the internet.
    val scan: () -> Unit = { message = null; howTo = true }
    val dialogs: @Composable () -> Unit = {
        if (howTo) {
            AlertDialog(
                onDismissRequest = { howTo = false },
                containerColor = AppTheme.ext.card,
                modifier = Modifier.testTag("mosque-read-help"),
                icon = { Icon(Icons.Rounded.QrCodeScanner, null, tint = Color(0xFF5B5BD6)) },
                title = { Text(stringResource(R.string.share_read_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.share_read_step1), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.share_read_step2), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.share_read_step3), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { howTo = false; pasting = true }, modifier = Modifier.testTag("mosque-read-paste")) {
                        Text(stringResource(R.string.share_read_paste))
                    }
                },
                dismissButton = { TextButton(onClick = { howTo = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }
        if (pasting) {
            // Fill the box from the clipboard when it already holds a mosque code.
            var text by remember {
                mutableStateOf(
                    runCatching {
                        val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                        cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()
                    }.getOrNull()?.takeIf { MosqueCode.decode(it) != null } ?: ""
                )
            }
            // A plain Dialog: AlertDialog measures its content twice, and a text field inside
            // that can keep the layout busy forever on some screen sizes.
            Dialog(onDismissRequest = { pasting = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(
                    Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(AppTheme.ext.card).padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 10.dp),
                ) {
                    Text(stringResource(R.string.share_paste), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.share_paste_hint), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        text, { text = it },
                        Modifier.fillMaxWidth().height(120.dp).testTag("mosque-paste-field"),
                        placeholder = { Text("DNDS1;…") },
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { pasting = false }) { Text(stringResource(R.string.cancel)) }
                        TextButton(onClick = { pasting = false; found(text) }, modifier = Modifier.testTag("mosque-paste-check")) { Text(stringResource(R.string.share_check)) }
                    }
                }
            }
        }
        shared?.let { s ->
            val cfg = settings.prayer
            val preview = MosqueCode.apply(cfg, s, usePlace = true)
            val placeDiffers = s.place != null && s.place.id != cfg.place.id
            var usePlace by remember(s) { mutableStateOf(placeDiffers) }
            AlertDialog(
                onDismissRequest = { shared = null },
                containerColor = AppTheme.ext.card,
                icon = { Icon(Icons.Rounded.Mosque, null, tint = Emerald) },
                title = { Text(stringResource(R.string.share_found_title)) },
                text = {
                    Column {
                        Text(timesLine(ctx, preview, Season.MAIN), style = MaterialTheme.typography.bodyMedium)
                        if (s.seasons.summer != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(R.string.share_msg_summer, monthDay(ctx, s.seasons.summerStart), monthDay(ctx, s.seasons.winterStart)),
                                style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary,
                            )
                        }
                        if (s.seasons.ramadan != null) {
                            Text(stringResource(R.string.share_has_ramadan), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                        }
                        if (placeDiffers) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { usePlace = !usePlace },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(usePlace, { usePlace = it })
                                Text(stringResource(R.string.share_use_place, placeName(ctx, s.place!!)), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        vm.updatePrayer(MosqueCode.apply(settings.prayer, s, usePlace))
                        shared = null
                        message = ctx.getString(R.string.share_used)
                    }, modifier = Modifier.testTag(SetupTags.USE)) { Text(stringResource(R.string.share_use)) }
                },
                dismissButton = { TextButton(onClick = { shared = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }
    return MosqueImporter(scan = scan, paste = { message = null; pasting = true }, open = { found(it) }, message = message, dialogs = dialogs)
}

