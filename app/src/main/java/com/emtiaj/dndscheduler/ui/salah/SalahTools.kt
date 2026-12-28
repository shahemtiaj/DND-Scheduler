package com.emtiaj.dndscheduler.ui.salah

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.MosqueCode
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerTracker
import com.emtiaj.dndscheduler.engine.PrayerTracker.Mark
import com.emtiaj.dndscheduler.engine.Qibla
import com.emtiaj.dndscheduler.engine.Season
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.Haptics
import com.emtiaj.dndscheduler.ui.components.rememberHapticView
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.io.File
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val Missed = Color(0xFFE5484D)
private val MadeUp = Color(0xFFF5A524)
private val Flame = Color(0xFFFF7A1A)

// ---------------------------------------------------------------------------------
// Prayer tracker
// ---------------------------------------------------------------------------------

@Composable
fun PrayerTrackerCard(date: LocalDate, minuteTick: Long) {
    val ctx = LocalContext.current
    val haptic = rememberHapticView()
    var version by remember { mutableIntStateOf(0) }
    // Keep the home-screen tracker widget in step with taps here.
    androidx.compose.runtime.LaunchedEffect(version) { if (version > 0) runCatching { com.emtiaj.dndscheduler.widget.WidgetSync.updateAll(ctx) } }
    val marks = remember(date, version, minuteTick) { PrayerTracker.day(ctx, date) }
    val stats = remember(date, version, minuteTick) { PrayerTracker.stats(ctx, date) }
    val history = remember(date, version, minuteTick) { PrayerTracker.history(ctx) }
    var showHistory by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val ext = AppTheme.ext

    Spacer(Modifier.height(8.dp))
    val milestone = remember(version, minuteTick) { com.emtiaj.dndscheduler.engine.Milestones.pending(ctx) }
    GroupedCard(Modifier.testTag("tracker-card")) {
        Column(Modifier.padding(16.dp)) {
            if (milestone != null) {
                MilestoneBanner(milestone, onShare = { MosquePoster.share(ctx, MilestoneCard.render(ctx, milestone), "milestone.png") },
                    onClose = { com.emtiaj.dndscheduler.engine.Milestones.clearPending(ctx); version++ })
                Spacer(Modifier.height(14.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.tracker_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.tracker_today, TimeFormat.number(ctx, stats.todayDone)),
                        style = MaterialTheme.typography.labelMedium, color = ext.textSecondary,
                    )
                }
                // Streak pill: the flame warms up as the streak grows.
                val warm by animateColorAsState(if (stats.streak > 0) Flame else ext.textTertiary, label = "flame")
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(warm.copy(alpha = 0.13f)).padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("tracker-streak"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = warm, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.tracker_streak, TimeFormat.number(ctx, stats.streak)),
                        style = MaterialTheme.typography.labelLarge, color = warm, fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Prayer.entries.forEach { p ->
                    PrayerDot(
                        label = FocusEngine.prayerLabel(ctx, p, false), mark = marks[p.ordinal], tag = "tracker-${p.name.lowercase()}",
                    ) {
                        val m = PrayerTracker.cycle(ctx, date, p)
                        com.emtiaj.dndscheduler.engine.Milestones.check(ctx, date)
                        if (m == Mark.PRAYED) Haptics.confirm(haptic) else Haptics.tick(haptic)
                        version++
                    }
                }
            }
            if (stats.owed > 0) {
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MadeUp.copy(alpha = 0.10f)).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.tracker_owed, TimeFormat.number(ctx, stats.owed)),
                        style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.tracker_made_up),
                        style = MaterialTheme.typography.labelLarge, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MadeUp)
                            .clickable(role = Role.Button) { if (PrayerTracker.makeUpOne(ctx)) { com.emtiaj.dndscheduler.engine.Milestones.check(ctx, date); Haptics.confirm(haptic); version++ } }
                            .testTag("tracker-makeup").padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            if (stats.owed > 0 && showHistory) {
                // Qaza planner: a small daily goal and how long it will take.
                val goal = remember(version) { com.emtiaj.dndscheduler.engine.Milestones.goal(ctx) }
                val doneToday = remember(version, minuteTick) { com.emtiaj.dndscheduler.engine.Milestones.madeUpOn(ctx, date) }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (goal > 0) {
                        val frac by animateFloatAsState((doneToday.toFloat() / goal).coerceIn(0f, 1f), label = "qz")
                        Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.size(38.dp)) {
                                drawCircle(MadeUp.copy(alpha = 0.18f), style = Stroke(4.dp.toPx()))
                                drawArc(MadeUp, -90f, 360f * frac, false, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                            }
                            Text(TimeFormat.number(ctx, doneToday), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.qaza_goal), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (goal == 0) stringResource(R.string.qaza_goal_off)
                            else stringResource(R.string.qaza_goal_sub, TimeFormat.number(ctx, doneToday), TimeFormat.number(ctx, goal),
                                TimeFormat.number(ctx, com.emtiaj.dndscheduler.engine.Milestones.daysToClear(stats.owed, goal) ?: 0)),
                            style = MaterialTheme.typography.labelSmall, color = ext.textSecondary,
                        )
                    }
                    MiniStepper(goal, tag = "qaza-goal") { com.emtiaj.dndscheduler.engine.Milestones.setGoal(ctx, it); version++ }
                }
            }
            androidx.compose.animation.AnimatedVisibility(showHistory) {
                Column {
                    Spacer(Modifier.height(16.dp))
                    MonthGrid(history, date)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        listOf(
                            stringResource(R.string.tracker_best, TimeFormat.number(ctx, stats.best)),
                            stringResource(R.string.tracker_month, TimeFormat.number(ctx, stats.last30Pct)),
                        ).joinToString("  ·  "),
                        style = MaterialTheme.typography.labelMedium, color = ext.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(if (showHistory) R.string.ux_less else if (stats.owed > 0) R.string.ux_tracker_more_qaza else R.string.ux_tracker_more),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { showHistory = !showHistory }
                    .testTag("tracker-more").padding(vertical = 6.dp, horizontal = 2.dp),
            )
        }
    }
}

/** The "Ask after each prayer" switch, now kept with the other Salah settings. */
@Composable
fun TrackerAskRow() {
    val ctx = LocalContext.current
    var ask by remember { mutableStateOf(PrayerTracker.askAfter(ctx)) }
    com.emtiaj.dndscheduler.ui.components.ListRow(
        title = stringResource(R.string.tracker_ask), subtitle = stringResource(R.string.tracker_ask_sub),
        trailing = { AppSwitch(ask, { ask = it; PrayerTracker.setAskAfter(ctx, it) }, tag = "tracker-ask") },
    )
}

/**
 * The Salah tools in one 2 by 2 grid: Qibla, mosques, the Islamic calendar and the poster.
 * Each tile says its state at a glance, so nothing needs a card of its own.
 */
@Composable
fun SalahToolsGrid(cfg: PrayerConfig, date: LocalDate, onOpenMosques: () -> Unit, onOpenCalendar: () -> Unit) {
    val ctx = LocalContext.current
    var qibla by remember { mutableStateOf(false) }
    var poster by remember { mutableStateOf(false) }
    val bearing = remember(cfg.place) { Qibla.bearing(cfg.place.lat, cfg.place.lng) }
    val places = remember { com.emtiaj.dndscheduler.engine.MosquePlaces.settings(ctx) }
    val saved = remember { com.emtiaj.dndscheduler.engine.MosquePlaces.mosques(ctx) }
    val at = remember { com.emtiaj.dndscheduler.engine.MosquePlaces.presence(ctx) }
    val next = remember(date, cfg.hijriOffset) { com.emtiaj.dndscheduler.engine.IslamicCalendar.upcoming(cfg, date, 1).firstOrNull() }
    val mosqueSub = when {
        at != null && places.enabled -> stringResource(R.string.ux_tile_mosque_here)
        places.enabled && saved.isNotEmpty() -> stringResource(R.string.mosque_auto_count, TimeFormat.number(ctx, saved.size))
        else -> stringResource(R.string.ux_tile_mosque_off)
    }
    val calSub = next?.let {
        val days = java.time.temporal.ChronoUnit.DAYS.between(date, if (it.night) it.date.minusDays(1) else it.date).toInt()
        val name = FocusEngine.eventName(ctx, it.kind)
        when (days) {
            0 -> stringResource(R.string.cal_next_today, name)
            1 -> stringResource(R.string.cal_next_tomorrow, name)
            else -> stringResource(R.string.cal_next_in, name, TimeFormat.number(ctx, days))
        }
    } ?: TimeFormat.hijri(ctx, cfg.hijri(date))
    com.emtiaj.dndscheduler.ui.components.SectionHeader(stringResource(R.string.ux_tools))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GridTile(Icons.Rounded.Explore, Emerald, stringResource(R.string.qibla),
                stringResource(R.string.qibla_tile_sub, TimeFormat.number(ctx, bearing.toInt())), "tool-qibla", Modifier.weight(1f)) { qibla = true }
            GridTile(Icons.Rounded.Mosque, Color(0xFF0E9F6E), stringResource(R.string.ux_tile_mosques), mosqueSub, "places-card", Modifier.weight(1f), onOpenMosques)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GridTile(Icons.Rounded.CalendarMonth, Color(0xFF6366F1), stringResource(R.string.cal_title), calSub, "cal-card", Modifier.weight(1f), onOpenCalendar)
            GridTile(Icons.Rounded.Print, Color(0xFF2F6BFF), stringResource(R.string.poster), stringResource(R.string.ux_tile_poster), "tool-poster", Modifier.weight(1f)) { poster = true }
        }
    }
    if (qibla) QiblaSheet(cfg) { qibla = false }
    if (poster) PosterDialog(cfg) { poster = false }
}

@Composable
private fun GridTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, sub: String, tag: String,
    modifier: Modifier, onClick: () -> Unit,
) {
    Column(
        modifier.heightIn(min = 112.dp).clip(RoundedCornerShape(22.dp)).background(AppTheme.ext.card)
            .clickable(role = Role.Button, onClick = onClick).testTag(tag).padding(14.dp),
    ) {
        com.emtiaj.dndscheduler.ui.components.IconTile(icon, tint, size = 34.dp, corner = 10.dp)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textSecondary, maxLines = 2)
    }
}

@Composable
private fun MiniStepper(value: Int, tag: String, onChange: (Int) -> Unit) {
    val ext = AppTheme.ext
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(ext.separator.copy(alpha = 0.5f)), verticalAlignment = Alignment.CenterVertically) {
        Text("−", Modifier.clickable(role = Role.Button) { onChange((value - 1).coerceAtLeast(0)) }.testTag("$tag-minus").padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.titleMedium)
        Text(LocalContext.current.let { TimeFormat.number(it, value) }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text("+", Modifier.clickable(role = Role.Button) { onChange((value + 1).coerceAtMost(10)) }.testTag("$tag-plus").padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun MilestoneBanner(m: Int, onShare: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFFF5A524), Color(0xFFFF7A1A))))
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp).testTag("milestone-banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color.White, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (m == com.emtiaj.dndscheduler.engine.Milestones.QAZA_CLEAR) stringResource(R.string.ms_qaza_title)
                else stringResource(R.string.ms_streak_title, TimeFormat.number(ctx, m)),
                style = MaterialTheme.typography.titleSmall, color = Color.White,
            )
            Text(stringResource(R.string.ms_banner_sub), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        }
        Text(stringResource(R.string.poster_share), style = MaterialTheme.typography.labelLarge, color = Color(0xFFB45309),
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).clickable(role = Role.Button, onClick = onShare)
                .testTag("milestone-share").padding(horizontal = 12.dp, vertical = 7.dp))
        Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = Color.White,
            modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClose).padding(8.dp).size(18.dp))
    }
}

/** A 4:5 card for WhatsApp, Facebook or Instagram. */
object MilestoneCard {
    fun render(ctx: Context, m: Int): Bitmap {
        val w = 1080; val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF06261B.toInt(), 0xFF12704F.toInt(), Shader.TileMode.CLAMP) })
        c.drawCircle(w / 2f, h * 0.38f, 420f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(w / 2f, h * 0.38f, 420f, 0x55F5A524, 0x00F5A524, Shader.TileMode.CLAMP)
        })
        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        fun p(color: Int, size: Float, tf: Typeface = Typeface.DEFAULT) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = tf; textAlign = Paint.Align.CENTER }
        val qaza = m == com.emtiaj.dndscheduler.engine.Milestones.QAZA_CLEAR
        c.drawText(if (qaza) "✓" else TimeFormat.number(ctx, m), w / 2f, h * 0.45f, p(0xFFFFD166.toInt(), if (qaza) 300f else 330f, bold))
        c.drawText(ctx.getString(if (qaza) R.string.ms_card_qaza else R.string.ms_card_days), w / 2f, h * 0.56f, p(0xFFFFFFFF.toInt(), 64f, bold))
        c.drawText(ctx.getString(R.string.ms_card_sub), w / 2f, h * 0.62f, p(0xCCFFFFFF.toInt(), 40f))
        c.drawText(ctx.getString(R.string.ms_card_dua), w / 2f, h * 0.74f, p(0xFFE9C46A.toInt(), 46f, bold))
        c.drawText(ctx.getString(R.string.app_name) + "  ·  Google Play", w / 2f, h - 80f, p(0x99FFFFFF.toInt(), 32f))
        return bmp
    }
}

@Composable
private fun PrayerDot(label: String, mark: Mark, tag: String, onTap: () -> Unit) {
    val ext = AppTheme.ext
    val fill by animateColorAsState(
        when (mark) { Mark.PRAYED -> Emerald; Mark.MISSED -> Missed.copy(alpha = 0.14f); Mark.MADE_UP -> MadeUp; Mark.NONE -> Color.Transparent },
        label = "dot",
    )
    val scale by animateFloatAsState(if (mark == Mark.NONE) 0.92f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "pop")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp)) {
        Box(
            Modifier.size((46 * scale).dp).clip(CircleShape).background(fill)
                .border(2.dp, if (mark == Mark.NONE) ext.separator else if (mark == Mark.MISSED) Missed else Color.Transparent, CircleShape)
                .clickable(role = Role.Button, onClick = onTap).testTag(tag),
            contentAlignment = Alignment.Center,
        ) {
            when (mark) {
                Mark.PRAYED, Mark.MADE_UP -> Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(24.dp))
                Mark.MISSED -> Icon(Icons.Rounded.Close, null, tint = Missed, modifier = Modifier.size(22.dp))
                Mark.NONE -> {}
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary, maxLines = 1)
    }
}

/** Thirty days at a glance: one column a day, Fajr on top. */
@Composable
private fun MonthGrid(history: Map<LocalDate, List<Mark>>, today: LocalDate) {
    val empty = AppTheme.ext.separator
    Canvas(Modifier.fillMaxWidth().height(62.dp).testTag("tracker-grid")) {
        val cols = 30
        val gap = 2.5f * density
        val cell = minOf((size.width - gap * (cols - 1)) / cols, (size.height - gap * 4) / 5)
        val left = size.width - (cell * cols + gap * (cols - 1))
        for (i in 0 until cols) {
            val d = today.minusDays((cols - 1 - i).toLong())
            val m = history[d] ?: List(5) { Mark.NONE }
            for (r in 0 until 5) {
                val c = when (m[r]) { Mark.PRAYED -> Emerald; Mark.MISSED -> Missed; Mark.MADE_UP -> MadeUp; Mark.NONE -> empty }
                drawRoundRect(
                    c, Offset(left + i * (cell + gap), r * (cell + gap)), androidx.compose.ui.geometry.Size(cell, cell),
                    androidx.compose.ui.geometry.CornerRadius(cell * 0.3f),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// Qibla compass
// ---------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QiblaSheet(cfg: PrayerConfig, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val haptic = rememberHapticView()
    val place = cfg.place
    val bearing = remember(place) { Qibla.bearing(place.lat, place.lng) }
    val km = remember(place) { Qibla.distanceKm(place.lat, place.lng) }
    val sm = remember { ctx.getSystemService(SensorManager::class.java) }
    val sensor = remember { sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    var heading by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var lowAccuracy by remember { mutableStateOf(false) }
    val declination = remember(place) {
        GeomagneticField(place.lat.toFloat(), place.lng.toFloat(), 0f, System.currentTimeMillis()).declination
    }

    DisposableEffect(sensor) {
        val rot = FloatArray(9); val ori = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rot, e.values)
                SensorManager.getOrientation(rot, ori)
                val raw = ((Math.toDegrees(ori[0].toDouble()) + declination + 360) % 360).toFloat()
                // Smooth the needle, turning the short way round.
                heading = if (!hasReading) raw else ((heading + Qibla.delta(heading.toDouble(), raw.toDouble()).toFloat() * 0.18f) + 360f) % 360f
                hasReading = true
            }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) { lowAccuracy = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW }
        }
        if (sensor != null) sm?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }

    val turn = Qibla.delta(heading.toDouble(), bearing)
    val aligned = hasReading && abs(turn) < 4
    LaunchedEffect(aligned) { if (aligned) Haptics.confirm(haptic) }
    val glow by animateColorAsState(if (aligned) Emerald else Color(0xFF1B2B4F), label = "glow")

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp).testTag("qibla-sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.qibla), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.qibla_from, placeName(ctx, place), TimeFormat.number(ctx, km.toInt())),
                style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth(0.86f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(Brush.radialGradient(listOf(glow.copy(alpha = 0.95f), Color(0xFF0A1530)))))
                val textColor = Color.White
                val north = stringResource(R.string.compass_n)
                Canvas(Modifier.fillMaxSize().rotate(-heading)) {
                    val r = size.minDimension / 2
                    val c = Offset(size.width / 2, size.height / 2)
                    // Ticks every 10°, longer every 90°.
                    for (deg in 0 until 360 step 10) {
                        val a = Math.toRadians(deg.toDouble() - 90)
                        val long = deg % 90 == 0
                        val inner = r * (if (long) 0.80f else 0.87f)
                        drawLine(
                            textColor.copy(alpha = if (long) 0.9f else 0.35f),
                            Offset(c.x + inner * cos(a).toFloat(), c.y + inner * sin(a).toFloat()),
                            Offset(c.x + r * 0.93f * cos(a).toFloat(), c.y + r * 0.93f * sin(a).toFloat()),
                            strokeWidth = if (long) 3.dp.toPx() else 1.5.dp.toPx(), cap = StrokeCap.Round,
                        )
                    }
                    // North marker.
                    val n = Path().apply {
                        moveTo(c.x, c.y - r * 0.78f); lineTo(c.x - r * 0.05f, c.y - r * 0.66f); lineTo(c.x + r * 0.05f, c.y - r * 0.66f); close()
                    }
                    drawPath(n, Missed)
                    drawContext.canvas.nativeCanvas.drawText(north, c.x, c.y - r * 0.52f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE; textSize = 15.sp.toPx(); textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                    })
                    // Qibla needle, fixed to the dial at the Kaaba's bearing.
                    rotate(bearing.toFloat(), c) {
                        drawLine(Color.White.copy(alpha = 0.25f), c, Offset(c.x, c.y - r * 0.62f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        val tip = Path().apply {
                            moveTo(c.x, c.y - r * 0.64f); lineTo(c.x - r * 0.07f, c.y - r * 0.46f); lineTo(c.x + r * 0.07f, c.y - r * 0.46f); close()
                        }
                        drawPath(tip, Color(0xFFFFD166))
                        drawRect(Color(0xFF111111), Offset(c.x - r * 0.06f, c.y - r * 0.80f), androidx.compose.ui.geometry.Size(r * 0.12f, r * 0.12f))
                        drawRect(Color(0xFFFFD166), Offset(c.x - r * 0.06f, c.y - r * 0.765f), androidx.compose.ui.geometry.Size(r * 0.12f, r * 0.018f))
                    }
                    drawCircle(Color.White, r * 0.035f, c)
                }
                // Fixed pointer at the top: where the phone is facing.
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    val p = Path().apply { moveTo(size.width / 2, size.height / 2 - r * 1.0f); lineTo(size.width / 2 - 9.dp.toPx(), size.height / 2 - r * 0.9f); lineTo(size.width / 2 + 9.dp.toPx(), size.height / 2 - r * 0.9f); close() }
                    drawPath(p, Color.White)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                when {
                    sensor == null -> stringResource(R.string.qibla_no_sensor, TimeFormat.number(ctx, bearing.toInt()))
                    !hasReading -> stringResource(R.string.qibla_hold_flat)
                    aligned -> stringResource(R.string.qibla_facing)
                    turn > 0 -> stringResource(R.string.qibla_turn_right, TimeFormat.number(ctx, abs(turn).toInt()))
                    else -> stringResource(R.string.qibla_turn_left, TimeFormat.number(ctx, abs(turn).toInt()))
                },
                style = MaterialTheme.typography.titleMedium, color = if (aligned) Emerald else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center, modifier = Modifier.testTag("qibla-hint"),
            )
            Text(
                if (sensor == null) "" else stringResource(R.string.qibla_bearing, TimeFormat.number(ctx, bearing.toInt())) +
                    if (lowAccuracy) "\n" + stringResource(R.string.qibla_calibrate) else "",
                style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary, textAlign = TextAlign.Center,
            )
        }
    }
}

// ---------------------------------------------------------------------------------
// Mosque timetable poster
// ---------------------------------------------------------------------------------

@Composable
fun PosterDialog(cfg: PrayerConfig, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val poster = remember(cfg) { MosquePoster.render(ctx, cfg) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.poster)) },
        text = {
            Column {
                Image(
                    poster.asImageBitmap(), stringResource(R.string.poster),
                    Modifier.fillMaxWidth().aspectRatio(poster.width / poster.height.toFloat()).clip(RoundedCornerShape(10.dp)).testTag("poster-image"),
                    filterQuality = FilterQuality.Medium,
                )
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.poster_hint), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
            }
        },
        confirmButton = { TextButton(onClick = { MosquePoster.share(ctx, poster) }, modifier = Modifier.testTag("poster-share")) { Text(stringResource(R.string.poster_share)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** A print-ready A4 poster (150 dpi) of the mosque's jamaat times, with the code as a QR. */
object MosquePoster {
    const val W = 1240
    const val H = 1754

    fun render(ctx: Context, cfg: PrayerConfig): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        fun paint(color: Int, size: Float, tf: Typeface = Typeface.DEFAULT, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = tf; textAlign = align }

        // Background: deep green, a soft light, a thin gold frame.
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), 0xFF06261B.toInt(), 0xFF0F5A3F.toInt(), Shader.TileMode.CLAMP) })
        c.drawCircle(W * 0.85f, H * 0.08f, 520f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(W * 0.85f, H * 0.08f, 520f, 0x3334D399, 0x0034D399, Shader.TileMode.CLAMP)
        })
        val gold = 0xFFE9C46A.toInt()
        c.drawRoundRect(RectF(40f, 40f, W - 40f, H - 40f), 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = gold })

        // Mosque skyline at the top.
        val sky = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2EFFFFFF }
        c.drawCircle(W / 2f, 250f, 100f, sky)
        c.drawRect(W / 2f - 140f, 250f, W / 2f + 140f, 340f, sky)
        c.drawRect(W / 2f - 250f, 150f, W / 2f - 218f, 340f, sky)
        c.drawRect(W / 2f + 218f, 150f, W / 2f + 250f, 340f, sky)
        c.drawCircle(W / 2f - 234f, 150f, 24f, sky); c.drawCircle(W / 2f + 234f, 150f, 24f, sky)

        val white = 0xFFFFFFFF.toInt()
        val soft = 0xCCFFFFFF.toInt()
        c.drawText(ctx.getString(R.string.poster_heading), W / 2f, 430f, paint(gold, 44f, bold, Paint.Align.CENTER))
        c.drawText(placeName(ctx, cfg.place), W / 2f, 520f, paint(white, 72f, bold, Paint.Align.CENTER))

        // The timetable.
        val set = cfg.set(Season.MAIN)
        val rows = Prayer.entries.map { p -> FocusEngine.prayerLabel(ctx, p, false) to ruleLabel(ctx, set.jamaat[p] ?: cfg.rule(p)) } +
            (ctx.getString(R.string.jumuah) to TimeFormat.time(ctx, set.jumuahTime / 60, set.jumuahTime % 60))
        var y = 600f
        val rowH = 104f
        rows.forEachIndexed { i, (name, time) ->
            if (i % 2 == 0) c.drawRoundRect(RectF(110f, y, W - 110f, y + rowH - 12f), 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1FFFFFFF })
            c.drawText(name, 160f, y + 62f, paint(white, 48f, bold))
            c.drawText(time, W - 160f, y + 62f, paint(if (i == rows.lastIndex) gold else white, 48f, bold, Paint.Align.RIGHT))
            y += rowH
        }

        // The code as a QR, with what it does.
        val qrSize = 300
        val qr = qrBitmap(MosqueCode.encode(cfg), qrSize)
        val qx = 150f; val qy = H - 130f - qrSize.toFloat()
        c.drawRoundRect(RectF(qx - 20f, qy - 20f, qx + qrSize + 20f, qy + qrSize + 20f), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = white })
        if (qr != null) c.drawBitmap(qr, null, RectF(qx, qy, qx + qrSize, qy + qrSize), Paint(Paint.FILTER_BITMAP_FLAG))
        val tx = qx + qrSize + 70f
        val textW = (W - 150f - tx).toInt()
        drawWrapped(c, ctx.getString(R.string.poster_qr_title), tx, qy + 40f, textW, paint(white, 46f, bold), 58f)
        drawWrapped(c, ctx.getString(R.string.poster_qr_text), tx, qy + 190f, textW, paint(soft, 32f), 44f)
        c.drawText(ctx.getString(R.string.app_name) + "  ·  Google Play", W / 2f, H - 66f, paint(0x99FFFFFF.toInt(), 28f, Typeface.DEFAULT, Paint.Align.CENTER))
        return bmp
    }

    private fun drawWrapped(c: android.graphics.Canvas, text: String, x: Float, top: Float, width: Int, p: Paint, line: Float) {
        val closing = setOf('，'.code, '。'.code, '、'.code, '；'.code, '：'.code, '！'.code, '？'.code, '）'.code, '》'.code, '”'.code, '】'.code, '·'.code)
        val opening = setOf('（'.code, '《'.code, '“'.code, '【'.code)
        fun isHanOrFullwidth(cp: Int): Boolean =
            Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN || cp in closing || cp in opening

        val tokens = mutableListOf<Pair<String, Boolean>>()
        val word = StringBuilder()
        var pendingSpace = false

        fun flushWord() {
            if (word.isNotEmpty()) {
                tokens += word.toString() to pendingSpace
                word.setLength(0)
                pendingSpace = false
            }
        }

        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val step = Character.charCount(cp)
            val ch = text.substring(i, i + step)
            when {
                Character.isWhitespace(cp) -> {
                    flushWord()
                    pendingSpace = true
                }
                cp in closing -> {
                    if (word.isNotEmpty()) {
                        word.append(ch)
                        flushWord()
                    } else if (tokens.isNotEmpty() && !pendingSpace) {
                        val last = tokens.removeAt(tokens.lastIndex)
                        tokens += (last.first + ch) to last.second
                    } else {
                        tokens += ch to pendingSpace
                        pendingSpace = false
                    }
                }
                isHanOrFullwidth(cp) -> {
                    flushWord()
                    tokens += ch to pendingSpace
                    pendingSpace = false
                }
                else -> word.append(ch)
            }
            i += step
        }
        flushWord()

        var y = top
        var cur = ""
        fun emitLongToken(tok: String) {
            var j = 0
            while (j < tok.length) {
                val cp = tok.codePointAt(j)
                val step = Character.charCount(cp)
                val part = tok.substring(j, j + step)
                val next = cur + part
                if (p.measureText(next) > width && cur.isNotEmpty()) {
                    c.drawText(cur, x, y, p)
                    y += line
                    cur = part
                } else {
                    cur = next
                }
                j += step
            }
        }

        for ((tok, spaceBefore) in tokens) {
            val next = if (cur.isEmpty()) tok else if (spaceBefore) "$cur $tok" else "$cur$tok"
            if (p.measureText(next) <= width) {
                cur = next
            } else {
                if (cur.isNotEmpty()) {
                    c.drawText(cur, x, y, p)
                    y += line
                    cur = ""
                }
                if (p.measureText(tok) <= width) cur = tok else emitLongToken(tok)
            }
        }
        if (cur.isNotEmpty()) c.drawText(cur, x, y, p)
    }

    fun share(ctx: Context, bmp: Bitmap, name: String = "mosque_times.png") {
        val dir = File(ctx.cacheDir, "posters").apply { mkdirs() }
        val f = File(dir, name)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
