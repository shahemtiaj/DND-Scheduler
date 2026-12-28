package com.emtiaj.dndscheduler.ui.onboarding

import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.graphicsLayer
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.DialArc
import com.emtiaj.dndscheduler.ui.components.FocusDial
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.pressScale
import com.emtiaj.dndscheduler.ui.settings.StatusChip
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import com.emtiaj.dndscheduler.ui.util.AppLocales
import com.emtiaj.dndscheduler.ui.util.SystemIntents
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(vm: MainViewModel, onDone: (prayer: Boolean) -> Unit) {
    val pager = rememberPagerState { 3 }
    var prayer by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var schedules by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val perms by vm.permissions.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().background(AppTheme.ext.groupedBackground).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (AppLocales.supported) {
                val activeLocale = AppLocales.current(ctx)?.let { java.util.Locale.forLanguageTag(it) } ?: ctx.resources.configuration.locales[0]
                val cur = when {
                    activeLocale.language == "bn" -> "bn"
                    com.emtiaj.dndscheduler.engine.Hijri.isSimplifiedChinese(activeLocale) -> "zh-CN"
                    else -> "en"
                }
                LangToggle(cur) { AppLocales.set(ctx, it) }
            }
            Spacer(Modifier.weight(1f))
            if (pager.currentPage < 2) TextButton(onClick = { scope.launch { pager.animateScrollToPage(2) } }) { Text(stringResource(R.string.skip)) }
            else Spacer(Modifier.height(48.dp))
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            when (page) {
                0 -> WelcomePage()
                1 -> ChoosePage(prayer, schedules, { prayer = it; if (!it && !schedules) schedules = true }, { schedules = it; if (!it && !prayer) prayer = true })
                else -> PermissionsPage(vm, perms)
            }
        }
        // dots
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
            repeat(3) { i ->
                val w by animateDpAsState(if (pager.currentPage == i) 22.dp else 8.dp, label = "dot")
                val c by animateColorAsState(if (pager.currentPage == i) MaterialTheme.colorScheme.primary else AppTheme.ext.separator, label = "dotc")
                Box(Modifier.padding(horizontal = 3.dp).height(8.dp).width(w).clip(CircleShape).background(c))
            }
        }
        val last = pager.currentPage == 2
        BigButton(
            text = stringResource(if (!last) R.string.continue_ else if (perms.dnd) R.string.get_started else R.string.continue_without),
            primary = !last || perms.dnd,
        ) {
            if (!last) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } else onDone(prayer)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LangToggle(selectedTag: String, onChange: (String) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(AppTheme.ext.card).padding(3.dp)) {
        listOf("en" to "EN", "bn" to "বাং", "zh-CN" to "中文").forEach { (tag, label) ->
            val sel = tag == selectedTag
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { if (!sel) onChange(tag) }.padding(horizontal = 12.dp, vertical = 6.dp)
            ) { Text(label, style = MaterialTheme.typography.labelMedium, color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) }
        }
    }
}

@Composable
private fun BigButton(text: String, primary: Boolean, onClick: () -> Unit) {
    val i = remember { MutableInteractionSource() }
    Box(
        Modifier.padding(horizontal = 24.dp).fillMaxWidth().pressScale(i).height(56.dp).clip(RoundedCornerShape(18.dp))
            .background(if (primary) Brand.gradient else androidx.compose.ui.graphics.SolidColor(AppTheme.ext.card))
            .clickable(interactionSource = i, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = if (primary) Color.White else MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun WelcomePage() {
    val t = rememberInfiniteTransition(label = "dial")
    val now by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart), label = "now")
    val arcs = listOf(DialArc(0f, 0.27f), DialArc(0.375f, 0.5f), DialArc(0.54f, 0.56f), DialArc(0.73f, 0.75f), DialArc(0.958f, 1f))
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(260.dp).clip(CircleShape).background(Brand.heroGradientDark), contentAlignment = Alignment.Center) {
            FocusDial(arcs = arcs, nowFraction = now, size = 210.dp, stroke = 16.dp, onDark = true) {
                Icon(Icons.Rounded.Bedtime, null, tint = Brand.Cyan, modifier = Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.height(36.dp))
        Text(stringResource(R.string.ob_welcome_title), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.ob_welcome_text), style = MaterialTheme.typography.bodyLarge, color = AppTheme.ext.textSecondary, textAlign = TextAlign.Center)
    }
}

/** "What should go quiet?": prayer times, the person's own schedules, or both. */
@Composable
private fun ChoosePage(prayer: Boolean, schedules: Boolean, onPrayer: (Boolean) -> Unit, onSchedules: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        QuietOrbit(prayer, schedules, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.ob_choose_title), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(horizontal = 28.dp))
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.ob_choose_text), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary, modifier = Modifier.padding(horizontal = 28.dp))
        Spacer(Modifier.height(22.dp))
        ChoiceCard(Icons.Rounded.Mosque, Color(0xFF12A150), R.string.ob_choose_prayer, R.string.ob_choose_prayer_sub, prayer, "ob-prayer", onPrayer)
        Spacer(Modifier.height(12.dp))
        ChoiceCard(Icons.Rounded.Schedule, Brand.Azure, R.string.ob_choose_schedules, R.string.ob_choose_schedules_sub, schedules, "ob-schedules", onSchedules)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Widgets, null, tint = AppTheme.ext.textTertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.ob_choose_extra), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textTertiary)
        }
    }
}

/**
 * The night dial with what can go quiet circling around it. Picking a card below
 * lights up its icon here, so the choice feels alive.
 */
@Composable
private fun QuietOrbit(prayer: Boolean, schedules: Boolean, modifier: Modifier = Modifier) {
    val motion = com.emtiaj.dndscheduler.ui.components.rememberMotion()
    val turn = if (motion) {
        val v by rememberInfiniteTransition(label = "orbit").animateFloat(
            0f, 360f, infiniteRepeatable(tween(28_000, easing = LinearEasing), RepeatMode.Restart), label = "orbit-a",
        )
        v
    } else 0f
    val bob = com.emtiaj.dndscheduler.ui.components.rememberFloat(true)
    val ring = AppTheme.ext.separator
    val items = listOf(
        Triple(Icons.Rounded.Mosque, Color(0xFF12A150), prayer),
        Triple(Icons.Rounded.Schedule, Brand.Azure, schedules),
        Triple(Icons.Rounded.Bedtime, Color(0xFF5B5BD6), schedules),
        Triple(Icons.Rounded.Work, Color(0xFF0E9FA0), schedules),
    )
    Box(modifier.size(190.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(150.dp)) {
            drawCircle(ring, style = androidx.compose.ui.graphics.drawscope.Stroke(
                1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 10f)),
            ))
        }
        Box(
            Modifier.size(78.dp).graphicsLayer { translationY = bob * 3f * density }
                .clip(CircleShape).background(Brand.heroGradientDark),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Bedtime, null, tint = Brand.Cyan, modifier = Modifier.size(34.dp))
        }
        items.forEachIndexed { i, (icon, color, on) ->
            val a = Math.toRadians((turn + i * 90.0) - 90.0)
            val lit by androidx.compose.animation.core.animateFloatAsState(
                if (on) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 400f), label = "lit-$i",
            )
            Box(
                Modifier.graphicsLayer {
                    translationX = (75.dp.toPx() * kotlin.math.cos(a)).toFloat()
                    translationY = (75.dp.toPx() * kotlin.math.sin(a)).toFloat()
                    val k = 0.82f + 0.18f * lit
                    scaleX = k; scaleY = k; alpha = 0.35f + 0.65f * lit
                },
            ) { IconTile(icon, color, size = 42.dp, corner = 13.dp) }
        }
    }
}

@Composable
private fun ChoiceCard(icon: ImageVector, color: Color, title: Int, text: Int, selected: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    val i = remember { MutableInteractionSource() }
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().pressScale(i).clip(RoundedCornerShape(22.dp))
            .background(AppTheme.ext.card)
            .border(2.dp, animateColorAsState(if (selected) color else Color.Transparent, label = "choice-border").value, RoundedCornerShape(22.dp))
            .clickable(interactionSource = i, indication = null, role = androidx.compose.ui.semantics.Role.Checkbox) { onChange(!selected) }
            .testTag(tag).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, color, size = 48.dp, corner = 14.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
        }
        Spacer(Modifier.width(10.dp))
        val pop by androidx.compose.animation.core.animateFloatAsState(
            if (selected) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f), label = "check-pop",
        )
        Box(
            Modifier.size(26.dp).clip(CircleShape)
                .background(androidx.compose.ui.graphics.lerp(AppTheme.ext.separator, color, pop.coerceIn(0f, 1f))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Check, null, tint = Color.White,
                modifier = Modifier.size(18.dp).graphicsLayer { scaleX = pop; scaleY = pop; alpha = pop.coerceIn(0f, 1f) })
        }
    }
}

@Suppress("unused")
@Composable
private fun FeaturesPage() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text(
            stringResource(R.string.ob_features_title), style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(horizontal = 28.dp),
        )
        Spacer(Modifier.height(24.dp))
        Feature(Icons.Rounded.Schedule, Brand.Azure, R.string.ob_f1_title, R.string.ob_f1_text)
        Feature(Icons.Rounded.Mosque, Color(0xFF12A150), R.string.ob_f2_title, R.string.ob_f2_text)
        Feature(Icons.Rounded.Bedtime, Color(0xFF5B5BD6), R.string.ob_f3_title, R.string.ob_f3_text)
        Feature(Icons.Rounded.Widgets, Color(0xFFE08A00), R.string.ob_f4_title, R.string.ob_f4_text)
    }
}

@Composable
private fun Feature(icon: ImageVector, color: Color, title: Int, text: Int) {
    Row(Modifier.padding(horizontal = 28.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        IconTile(icon, color, size = 44.dp, corner = 12.dp)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
        }
    }
}

@Composable
private fun PermissionsPage(vm: MainViewModel, p: com.emtiaj.dndscheduler.ui.Permissions) {
    val ctx = LocalContext.current
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.ob_perm_title), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(horizontal = 28.dp))
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.ob_perm_text), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary, modifier = Modifier.padding(horizontal = 28.dp))
        Spacer(Modifier.height(20.dp))
        GroupedCard {
            ListRow(
                stringResource(R.string.perm_dnd), subtitle = stringResource(R.string.ob_perm_dnd_sub),
                leading = { IconTile(Icons.Rounded.DoNotDisturbOn, Color(0xFF5B5BD6)) },
                trailing = { StatusChip(p.dnd, stringResource(R.string.ok), stringResource(R.string.allow)) },
                onClick = { SystemIntents.dndAccess(ctx) },
            )
            if (Build.VERSION.SDK_INT >= 33) {
                RowDivider()
                ListRow(
                    stringResource(R.string.perm_notif), subtitle = stringResource(R.string.perm_notif_sub),
                    leading = { IconTile(Icons.Rounded.Notifications, Color(0xFFE5484D)) },
                    trailing = { StatusChip(p.notifications, stringResource(R.string.ok), stringResource(R.string.allow)) },
                    onClick = { notif.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
            }
            if (Build.VERSION.SDK_INT >= 31) {
                RowDivider()
                ListRow(
                    stringResource(R.string.perm_exact), subtitle = stringResource(R.string.perm_exact_sub),
                    leading = { IconTile(Icons.Rounded.Alarm, Color(0xFFE08A00)) },
                    trailing = { StatusChip(p.exactAlarms, stringResource(R.string.ok), stringResource(R.string.allow)) },
                    onClick = { SystemIntents.exactAlarms(ctx) },
                )
            }
            RowDivider()
            ListRow(
                stringResource(R.string.perm_battery), subtitle = stringResource(R.string.ob_perm_battery_sub),
                leading = { IconTile(Icons.Rounded.BatteryChargingFull, Color(0xFF12A150)) },
                trailing = { StatusChip(p.battery, stringResource(R.string.ok), stringResource(R.string.fix)) },
                onClick = { com.emtiaj.dndscheduler.ui.util.OemSettings.open(ctx, com.emtiaj.dndscheduler.ui.util.OemSettings.batteryIntents(ctx)) },
            )
            val brand = com.emtiaj.dndscheduler.ui.util.OemSettings.brand()
            if (brand.autostart || brand.neverSleep) {
                val read = com.emtiaj.dndscheduler.ui.util.OemSettings.autostartOn(ctx, brand)
                RowDivider()
                ListRow(
                    if (brand.neverSleep) stringResource(R.string.rel_never_sleep)
                    else stringResource(R.string.rel_autostart, com.emtiaj.dndscheduler.ui.reliability.brandName()),
                    subtitle = stringResource(if (brand.neverSleep) R.string.rel_never_sleep_sub else R.string.rel_autostart_sub),
                    leading = { IconTile(Icons.Rounded.RestartAlt, Color(0xFF5B6B84)) },
                    trailing = { StatusChip(read == true, stringResource(R.string.ok), stringResource(R.string.open_settings_short)) },
                    onClick = {
                        com.emtiaj.dndscheduler.ui.util.OemSettings.open(ctx, com.emtiaj.dndscheduler.ui.util.OemSettings.autostartIntents(ctx))
                        // Phones that can't report it get the tick from on-time changes later.
                        if (read == null) vm.setAutostartDone(true)
                    },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.ob_perm_footer), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textTertiary,
            modifier = Modifier.padding(horizontal = 32.dp))
    }
}
