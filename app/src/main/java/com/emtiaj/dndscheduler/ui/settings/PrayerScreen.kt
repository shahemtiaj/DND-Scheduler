package com.emtiaj.dndscheduler.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.AsrMethod
import com.emtiaj.dndscheduler.engine.CalcMethod
import com.emtiaj.dndscheduler.engine.Cities
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerSilence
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
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import com.emtiaj.dndscheduler.ui.util.modeLabel
import java.time.LocalDate

private val Emerald = Color(0xFF12A150)

@Composable
fun PrayerScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cfg = settings.prayer
    var cityDialog by remember { mutableStateOf(false) }
    var methodDialog by remember { mutableStateOf(false) }
    val bangla = TimeFormat.isBangla(ctx)
    val city = Cities.byId(cfg.cityId)
    val today = remember(cfg) { PrayerSilence.times(cfg, LocalDate.now()) }

    LargeTitleList(title = stringResource(R.string.salah_silence), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        item {
            GroupedCard(Modifier.padding(top = 8.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.Mosque, Emerald, size = 44.dp, corner = 12.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.salah_sub_off), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.salah_intro), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                        }
                        AppSwitch(cfg.enabled, { vm.updatePrayer(cfg.copy(enabled = it)) })
                    }
                }
            }
        }
        item {
            SectionHeader(stringResource(R.string.location))
            GroupedCard {
                ListRow(
                    title = if (bangla) city.nameBn else city.name,
                    subtitle = stringResource(R.string.city_hint),
                    leading = { IconTile(Icons.Rounded.LocationCity, Color(0xFF2F6BFF)) },
                    chevron = true, onClick = { cityDialog = true },
                )
            }
        }
        item {
            SectionHeader(stringResource(R.string.todays_times))
            GroupedCard {
                today.times.entries.forEachIndexed { i, (p, t) ->
                    if (i > 0) RowDivider(16.dp)
                    val on = p in cfg.enabledPrayers
                    ListRow(
                        title = FocusEngine.prayerLabel(ctx, p, false),
                        subtitle = TimeFormat.time(ctx, t),
                        trailing = {
                            AppSwitch(on, { v ->
                                vm.updatePrayer(cfg.copy(enabledPrayers = if (v) cfg.enabledPrayers + p else cfg.enabledPrayers - p))
                            })
                        },
                    )
                }
            }
            SectionFooter(stringResource(R.string.sunrise_x, TimeFormat.time(ctx, today.sunrise)) + " · " + stringResource(R.string.times_disclaimer))
        }
        item {
            SectionHeader(stringResource(R.string.quiet_window))
            GroupedCard {
                Stepper(stringResource(R.string.start_after_adhan), cfg.delayMinutes, 0, 45, 5) { vm.updatePrayer(cfg.copy(delayMinutes = it)) }
                RowDivider(16.dp)
                Stepper(stringResource(R.string.stay_quiet_for), cfg.durationMinutes, 10, 90, 5) { vm.updatePrayer(cfg.copy(durationMinutes = it)) }
                RowDivider(16.dp)
                Stepper(stringResource(R.string.jumuah_duration), cfg.jumuahMinutes, 30, 150, 15) { vm.updatePrayer(cfg.copy(jumuahMinutes = it)) }
            }
            SectionFooter(stringResource(R.string.jumuah_footer))
        }
        item {
            SectionHeader(stringResource(R.string.how_quiet))
            GroupedCard {
                Column(Modifier.padding(16.dp)) {
                    SegmentedControl(FocusMode.entries.map { modeLabel(ctx, it, true) }, cfg.mode.ordinal, { vm.updatePrayer(cfg.copy(mode = FocusMode.entries[it])) })
                }
            }
        }
        item {
            SectionHeader(stringResource(R.string.calculation))
            GroupedCard {
                ListRow(
                    title = stringResource(R.string.calc_method), subtitle = methodName(ctx, cfg.method),
                    chevron = true, onClick = { methodDialog = true },
                )
                RowDivider(16.dp)
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.asr_method), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        listOf(stringResource(R.string.asr_hanafi), stringResource(R.string.asr_standard)),
                        if (cfg.asr == AsrMethod.HANAFI) 0 else 1,
                        { vm.updatePrayer(cfg.copy(asr = if (it == 0) AsrMethod.HANAFI else AsrMethod.STANDARD)) },
                    )
                }
            }
            SectionFooter(stringResource(R.string.calc_footer))
        }
    }

    if (cityDialog) {
        CityDialog(selected = cfg.cityId, bangla = bangla, onDismiss = { cityDialog = false }) { id ->
            cityDialog = false
            val c = Cities.byId(id)
            // sensible defaults per region
            val method = when (c.country) { "SA", "AE", "QA", "KW", "OM" -> CalcMethod.MAKKAH; "US", "CA" -> CalcMethod.ISNA; "GB", "MY", "SG" -> CalcMethod.MWL; else -> CalcMethod.KARACHI }
            val asr = if (c.country in setOf("BD", "IN", "PK")) AsrMethod.HANAFI else cfg.asr
            vm.updatePrayer(cfg.copy(cityId = id, method = method, asr = asr))
        }
    }
    if (methodDialog) {
        ChoiceDialog(
            title = stringResource(R.string.calc_method),
            options = CalcMethod.entries.map { methodName(ctx, it) },
            selected = cfg.method.ordinal,
            onDismiss = { methodDialog = false },
        ) { i -> methodDialog = false; vm.updatePrayer(cfg.copy(method = CalcMethod.entries[i])) }
    }
}

private fun methodName(ctx: android.content.Context, m: CalcMethod) = ctx.getString(
    when (m) {
        CalcMethod.KARACHI -> R.string.method_karachi
        CalcMethod.MWL -> R.string.method_mwl
        CalcMethod.ISNA -> R.string.method_isna
        CalcMethod.EGYPT -> R.string.method_egypt
        CalcMethod.MAKKAH -> R.string.method_makkah
    }
)

@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            if (value == 0) stringResource(R.string.at_adhan) else TimeFormat.duration(ctx, value),
            style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary,
        )
        Spacer(Modifier.width(10.dp))
        Row(Modifier.clip(RoundedCornerShape(10.dp)).background(AppTheme.ext.groupedBackground)) {
            StepButton(Icons.Rounded.Remove, value > min) { onChange((value - step).coerceAtLeast(min)) }
            Box(Modifier.width(0.7.dp).height(32.dp).background(AppTheme.ext.separator))
            StepButton(Icons.Rounded.Add, value < max) { onChange((value + step).coerceAtMost(max)) }
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(width = 44.dp, height = 32.dp).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (enabled) MaterialTheme.colorScheme.onSurface else AppTheme.ext.textTertiary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun CityDialog(selected: String, bangla: Boolean, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    val list = Cities.all.filter { q.isBlank() || it.name.contains(q, true) || it.nameBn.contains(q) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.ext.card,
        title = { Text(stringResource(R.string.choose_city)) },
        text = {
            Column {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AppTheme.ext.groupedBackground).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, null, tint = AppTheme.ext.textTertiary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (q.isEmpty()) Text(stringResource(R.string.search), color = AppTheme.ext.textTertiary)
                        BasicTextField(q, { q = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(list, key = { it.id }) { c ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onSelect(c.id) }.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(if (bangla) c.nameBn else c.name, style = MaterialTheme.typography.bodyLarge)
                                Text(java.util.Locale("", c.country).getDisplayCountry(java.util.Locale(if (bangla) "bn" else "en")),
                                    style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textSecondary)
                            }
                            if (c.id == selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Suppress("unused") private val keepPrayer = Prayer.FAJR
@Suppress("unused") private val keepShape = CircleShape
