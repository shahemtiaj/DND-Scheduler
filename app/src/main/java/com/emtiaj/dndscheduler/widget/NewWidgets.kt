package com.emtiaj.dndscheduler.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.Routes
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.Cities
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerSilence
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.ui.insights.dailyTotals
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private val GreenText = androidx.glance.color.ColorProvider(
    day = androidx.compose.ui.graphics.Color(0xFF0E9F6E), night = androidx.compose.ui.graphics.Color(0xFF34D399),
)

private fun openPrayer() = actionStartActivity<MainActivity>(
    actionParametersOf(androidx.glance.action.ActionParameters.Key<String>(MainActivity.EXTRA_ROUTE) to Routes.PRAYER)
)

// =====================================================================
// 1. Next prayer
// =====================================================================

/** What the prayer widget shows. Pure data, so it can be unit tested. */
data class NextPrayer(
    val prayer: Prayer,
    val isJumuah: Boolean,
    val at: Instant,
    val quietFrom: Instant?,      // null when Salah Silence won't quiet this one
    val all: List<Pair<Prayer, LocalTime>>,
    val nextIndex: Int,
    val zone: ZoneId,
) {
    /** Times are shown in the city's own clock, like the list of all five prayers. */
    fun local(t: Instant): LocalTime = t.atZone(zone).toLocalTime()

    companion object {
        fun compute(cfg: PrayerConfig, now: Instant): NextPrayer {
            val zone = cfg.zone
            val today = now.atZone(zone).toLocalDate()
            val jamaatMode = cfg.timing == com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT
            fun pick(date: LocalDate): NextPrayer? {
                val day = PrayerSilence.times(cfg, date)
                // With jamaat timing the widget shows jamaat times, since that is when people pray.
                val list = day.times.entries.map { (p, t) ->
                    p to (if (jamaatMode) PrayerSilence.jamaatTime(cfg, date, p, day).at.toLocalTime() else t)
                }
                list.forEachIndexed { i, (p, t) ->
                    val at = ZonedDateTime.of(date, t, zone).toInstant()
                    if (at.isAfter(now)) {
                        val jumuah = p == Prayer.DHUHR && date.dayOfWeek == DayOfWeek.FRIDAY
                        val quiet = if (cfg.enabled && p in cfg.enabledPrayers) PrayerSilence.window(cfg, date, p, day).first.toInstant() else null
                        return NextPrayer(p, jumuah, at, quiet, list, i, zone)
                    }
                }
                return null
            }
            return pick(today) ?: pick(today.plusDays(1))!!
        }
    }
}

class PrayerWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(120.dp, 110.dp), DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp)))


    override suspend fun content(context: Context): @Composable () -> Unit {
        val cfg = Prefs.get(context).current.prayer
        val data = WidgetData.load(context)
        val now = Instant.now()
        val next = NextPrayer.compute(cfg, now)
        val quietNow = data.status.state?.primary?.source == QuietSource.PRAYER
        return { Content(cfg, next, now, quietNow) }
    }

    @Composable
    private fun Content(cfg: PrayerConfig, n: NextPrayer, now: Instant, quietNow: Boolean) {
        val ctx = LocalContext.current
        val wide = LocalSize.current.width >= 240.dp
        val tall = LocalSize.current.height >= 170.dp
        val name = FocusEngine.prayerLabel(ctx, n.prayer, n.isJumuah)
        // Through Ramadan the widget also counts down to Sehri's end or Iftar.
        val ramadanLine = run {
            val date = now.atZone(n.zone).toLocalDate()
            if (!cfg.isRamadan(date)) return@run null
            val t = com.emtiaj.dndscheduler.engine.PrayerSilence.times(cfg, date)
            val sehri = java.time.ZonedDateTime.of(date, t.sehriEnd, n.zone).toInstant()
            val iftar = java.time.ZonedDateTime.of(date, t.iftar, n.zone).toInstant()
            when {
                now.isBefore(sehri) -> ctx.getString(R.string.sehri_ends_in, TimeFormat.durationBetween(ctx, now, sehri))
                now.isBefore(iftar) -> ctx.getString(R.string.iftar_in, TimeFormat.durationBetween(ctx, now, iftar))
                else -> null
            }
        }
        val statusLine = when {
            !cfg.enabled -> ctx.getString(R.string.widget_prayer_off)
            quietNow -> ctx.getString(R.string.widget_prayer_quiet_now)
            n.quietFrom != null -> ctx.getString(R.string.widget_prayer_quiet_at, TimeFormat.time(ctx, n.local(n.quietFrom)))
            else -> ""
        }
        Frame(WidgetFamily.SALAH, live = quietNow, skyline = true, padding = 14.dp, modifier = GlanceModifier.clickable(openPrayer())) {
            Column(GlanceModifier.fillMaxSize()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Image(ImageProvider(R.drawable.ic_w_mosque_light), null, GlanceModifier.size(16.dp))
                    Spacer(GlanceModifier.width(6.dp))
                    Overline(ctx.getString(if (cfg.timing == com.emtiaj.dndscheduler.engine.PrayerTiming.JAMAAT) R.string.next_jamaat else R.string.widget_prayer_label),
                        modifier = GlanceModifier.defaultWeight())
                    if (wide) {
                        FlipText(listOf(TimeFormat.hijri(ctx, cfg.hijri(now.atZone(n.zone).toLocalDate())), ramadanLine.orEmpty()),
                            WhiteSoftArgb, 11f, end = true, modifier = GlanceModifier.width(150.dp))
                    }
                }
                Spacer(GlanceModifier.height(4.dp))
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(GlanceModifier.defaultWeight()) {
                        Text(name, style = TextStyle(color = White, fontSize = if (wide) 26.sp else 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        Text(TimeFormat.time(ctx, n.local(n.at)), style = TextStyle(color = WhiteSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1)
                    }
                    if (wide) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(TimeFormat.durationBetween(ctx, now, n.at), style = TextStyle(color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                            Text(ctx.getString(R.string.left_label), style = TextStyle(color = WhiteSoft, fontSize = 11.sp), maxLines = 1)
                        }
                    }
                }
                if (!wide) {
                    Text(ctx.getString(R.string.widget_prayer_in, TimeFormat.durationBetween(ctx, now, n.at)),
                        style = TextStyle(color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                }
                Spacer(GlanceModifier.defaultWeight())
                if (tall && wide) {
                    Row(GlanceModifier.fillMaxWidth()) {
                        n.all.forEachIndexed { i, (p, t) ->
                            if (i > 0) Spacer(GlanceModifier.width(4.dp))
                            val isNext = i == n.nextIndex
                            Column(
                                GlanceModifier.defaultWeight().cornerRadius(14.dp).background(ImageProvider(if (isNext) R.drawable.wbg_tile_white else R.drawable.wbg_tile_glass))
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(FocusEngine.prayerLabel(ctx, p, false), style = TextStyle(color = if (isNext) DeepGreen else WhiteSoft, fontSize = 11.sp, textAlign = TextAlign.Center), maxLines = 1)
                                Text(TimeFormat.compactTime(ctx, t), style = TextStyle(color = if (isNext) DeepGreen else White, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), maxLines = 1)
                            }
                        }
                    }
                    Spacer(GlanceModifier.height(8.dp))
                }
                if (quietNow && wide) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LivePing(PingColor.GREEN, 14.dp)
                        Spacer(GlanceModifier.width(4.dp))
                        Text(statusLine, style = TextStyle(color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1,
                            modifier = GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        Pill(ctx.getString(R.string.action_plus_10), false, GlanceModifier.width(84.dp).clickable(WidgetActions.action(ctx, WidgetActions.PLUS_TEN)), height = 34.dp, textSize = 12.sp)
                    }
                } else if (wide) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(statusLine, style = TextStyle(color = if (cfg.enabled) Mint else WhiteSoft, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1,
                            modifier = GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        Pill(ctx.getString(R.string.at_mosque_short), false, GlanceModifier.width(118.dp).clickable(WidgetActions.action(ctx, WidgetActions.MOSQUE)), height = 34.dp, textSize = 12.sp)
                    }
                } else if (statusLine.isNotEmpty()) {
                    Text(statusLine, style = TextStyle(color = if (cfg.enabled) Mint else WhiteSoft, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 2)
                }
            }
        }
    }
}

class PrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrayerWidget()
}

// =====================================================================
// 2. Week schedule
// =====================================================================

object WeekBarRenderer {
    /** One day's 24-hour track with the quiet parts filled in. */
    fun render(windows: List<QuietWindow>, dayStart: Instant, now: Instant, widthPx: Int, heightPx: Int): Bitmap {
        // The grey track is the widget's own day/night background (wbg_track), so the
        // bitmap only holds the quiet parts and works in light and dark mode.
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = heightPx / 2f
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x5594A3BF; strokeWidth = heightPx * 0.08f }
        for (h in listOf(6, 12, 18)) {
            val x = widthPx * h / 24f
            c.drawLine(x, heightPx * 0.3f, x, heightPx * 0.7f, tick)
        }
        val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, widthPx.toFloat(), 0f, 0xFFFFFFFF.toInt(), 0xFF8FE6FF.toInt(), Shader.TileMode.CLAMP)
        }
        val green = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6EE7B7.toInt() }
        val day = 86_400L
        for (w in windows) {
            val s = (w.start.epochSecond - dayStart.epochSecond).coerceIn(0, day)
            val e = (if (w.end == Instant.MAX) day else w.end.epochSecond - dayStart.epochSecond).coerceIn(0, day)
            if (e <= s) continue
            val x1 = widthPx * s / day.toFloat()
            val x2 = (widthPx * e / day.toFloat()).coerceAtLeast(x1 + heightPx * 0.5f)
            c.drawRoundRect(RectF(x1, 0f, x2.coerceAtMost(widthPx.toFloat()), heightPx.toFloat()), r, r,
                if (w.source == QuietSource.PRAYER) green else blue)
        }
        val n = now.epochSecond - dayStart.epochSecond
        if (n in 0..day) {
            val x = widthPx * n / day.toFloat()
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7CF6B.toInt() }
            c.drawCircle(x.coerceIn(r, widthPx - r), r, r * 0.95f, ring)
            c.drawCircle(x.coerceIn(r, widthPx - r), r, r * 0.55f, dot)
        }
        return bmp
    }
}

class WeekWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp), DpSize(250.dp, 250.dp)))


    override suspend fun content(context: Context): @Composable () -> Unit {
        val data = WidgetData.load(context)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val now = Instant.now()
        val density = context.resources.displayMetrics.density
        val w = (230 * density).toInt()
        val h = (10 * density).toInt().coerceAtLeast(12)
        val windows = data.status.windows.filter { it.source != QuietSource.QUICK }
        val days = (0 until 7).map { i ->
            val d = today.plusDays(i.toLong())
            val start = d.atStartOfDay(zone).toInstant()
            val end = d.plusDays(1).atStartOfDay(zone).toInstant()
            val list = windows.filter { it.end.isAfter(start) && it.start.isBefore(end) }
            Triple(d, list.isNotEmpty(), WeekBarRenderer.render(list, start, now, w, h))
        }
        val anything = days.any { it.second }
        return {
            val ctx = LocalContext.current
            val rows = when {
                LocalSize.current.height >= 240.dp -> 7
                LocalSize.current.height >= 170.dp -> 5
                else -> 3
            }
            Frame(WidgetFamily.FOCUS, live = data.isOn, padding = 14.dp, modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())) {
                Column(GlanceModifier.fillMaxSize()) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(ctx.getString(R.string.widget_week_label), style = TextStyle(color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            modifier = GlanceModifier.defaultWeight(), maxLines = 1)
                        if (data.isOn) { LivePing(PingColor.CYAN, 14.dp); Spacer(GlanceModifier.width(4.dp)) }
                        Overline(if (data.isOn) ctx.getString(R.string.focus_on) else ctx.getString(R.string.state_off_short), if (data.isOn) Cyan else WhiteSoft)
                    }
                    Spacer(GlanceModifier.height(6.dp))
                    if (!anything) {
                        Text(ctx.getString(if (data.masterEnabled) R.string.widget_no_schedules else R.string.schedules_paused),
                            style = TextStyle(color = WhiteSoft, fontSize = 13.sp))
                    }
                    // hour legend above the bars
                    Row(GlanceModifier.fillMaxWidth()) {
                        Spacer(GlanceModifier.width(44.dp))
                        listOf(0, 6, 12, 18).forEach { hr ->
                            Text(TimeFormat.hourLabel(ctx, hr), style = TextStyle(color = WhiteFaint, fontSize = 9.sp),
                                modifier = GlanceModifier.defaultWeight(), maxLines = 1)
                        }
                    }
                    days.take(rows).forEachIndexed { i, (d, _, bmp) ->
                        Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (i == 0) ctx.getString(R.string.day_today) else TimeFormat.dayShort(ctx, d.dayOfWeek),
                                style = TextStyle(color = if (i == 0) Cyan else White, fontSize = 12.sp, fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Medium),
                                modifier = GlanceModifier.width(44.dp), maxLines = 1,
                            )
                            Box(GlanceModifier.defaultWeight().height(10.dp).cornerRadius(5.dp).background(ImageProvider(R.drawable.wbg_glass_bar))) {
                                Image(ImageProvider(bmp), null, GlanceModifier.fillMaxWidth().height(10.dp), contentScale = ContentScale.FillBounds)
                            }
                        }
                    }
                }
            }
        }
    }
}

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekWidget()
}

// =====================================================================
// 3. One-tap DND (1×1)
// =====================================================================

class ToggleWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(50.dp, 50.dp), DpSize(100.dp, 100.dp)))


    override suspend fun content(context: Context): @Composable () -> Unit {
        val data = WidgetData.load(context)
        val minutes = Prefs.get(context).current.tileMinutes
        return {
            val ctx = LocalContext.current
            val big = LocalSize.current.height >= 90.dp && LocalSize.current.width >= 90.dp
            val action = if (data.hasAccess) WidgetActions.action(ctx, WidgetActions.TOGGLE) else actionStartActivity<MainActivity>()
            Frame(WidgetFamily.FOCUS, live = data.isOn, stars = data.isOn && big, padding = if (big) 10.dp else 4.dp, modifier = GlanceModifier.clickable(action)) {
                Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                    Orb(if (big) 60.dp else 46.dp, live = data.isOn, icon = if (data.isOn) R.drawable.ic_w_moon_light else R.drawable.ic_w_moon_white)
                    if (big) {
                        Spacer(GlanceModifier.height(4.dp))
                        Text(
                            when {
                                !data.hasAccess -> ctx.getString(R.string.needs_access_short)
                                data.isOn -> data.status.state?.until?.let { TimeFormat.time(ctx, it) } ?: ctx.getString(R.string.focus_on)
                                else -> TimeFormat.duration(ctx, minutes)
                            },
                            style = TextStyle(color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

class ToggleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ToggleWidget()
}

// =====================================================================
// 4. Focus stats
// =====================================================================

data class FocusStats(val todayMin: Int, val weekMin: Int, val streak: Int) {
    companion object {
        fun from(usage: List<DndUsage>): FocusStats {
            val week = dailyTotals(usage, 7)
            val streak = dailyTotals(usage, 35).reversed().let { l ->
                val list = if (l.first().minutes == 0) l.drop(1) else l
                list.takeWhile { it.minutes >= 30 }.size
            }
            return FocusStats(week.last().minutes, week.sumOf { it.minutes }, streak)
        }

        /** History plus the session that is running right now. */
        suspend fun load(context: Context): FocusStats {
            val now = System.currentTimeMillis()
            val usage = DndDatabase.get(context).usageDao().getSince(now - 36L * 86_400_000).toMutableList()
            val prefs = Prefs.get(context)
            if (prefs.sessionActive && prefs.sessionStart in 1 until now) {
                usage += DndUsage(startTimeMillis = prefs.sessionStart, endTimeMillis = now, durationMillis = now - prefs.sessionStart,
                    label = prefs.sessionLabel, kind = prefs.sessionKind)
            }
            return from(usage)
        }
    }
}

class StatsWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(120.dp, 110.dp), DpSize(250.dp, 110.dp)))


    override suspend fun content(context: Context): @Composable () -> Unit {
        val stats = FocusStats.load(context)
        return {
            val ctx = LocalContext.current
            val wide = LocalSize.current.width >= 240.dp
            val streakText = TimeFormat.digits(ctx, ctx.resources.getQuantityString(R.plurals.days_count, stats.streak, stats.streak))
            Frame(WidgetFamily.FOCUS, live = false, padding = 14.dp, modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())) {
                Column(GlanceModifier.fillMaxSize()) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Image(ImageProvider(R.drawable.ic_w_moon_light), null, GlanceModifier.size(16.dp))
                        Spacer(GlanceModifier.width(6.dp))
                        Overline(ctx.getString(R.string.widget_stats_label))
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    if (wide) {
                        Row(GlanceModifier.fillMaxWidth()) {
                            StatCell(ctx.getString(R.string.widget_stats_today), TimeFormat.duration(ctx, stats.todayMin), GlanceModifier.defaultWeight())
                            StatCell(ctx.getString(R.string.this_week), TimeFormat.duration(ctx, stats.weekMin), GlanceModifier.defaultWeight())
                            StatCell(ctx.getString(R.string.stat_streak), streakText, GlanceModifier.defaultWeight(), flame = true)
                        }
                    } else {
                        Text(TimeFormat.duration(ctx, stats.todayMin), style = TextStyle(color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        Text(ctx.getString(R.string.widget_stats_today), style = TextStyle(color = WhiteSoft, fontSize = 12.sp), maxLines = 1)
                        Spacer(GlanceModifier.height(8.dp))
                        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Image(ImageProvider(R.drawable.ic_w_flame), null, GlanceModifier.size(14.dp))
                            Spacer(GlanceModifier.width(4.dp))
                            Text(streakText, style = TextStyle(color = White, fontSize = 13.sp, fontWeight = FontWeight.Medium), maxLines = 1,
                                modifier = GlanceModifier.defaultWeight())
                            Text(TimeFormat.duration(ctx, stats.weekMin), style = TextStyle(color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun StatCell(label: String, value: String, modifier: GlanceModifier, flame: Boolean = false) {
        Column(modifier) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (flame) { Image(ImageProvider(R.drawable.ic_w_flame), null, GlanceModifier.size(16.dp)); Spacer(GlanceModifier.width(3.dp)) }
                Text(value, style = TextStyle(color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            }
            Text(label, style = TextStyle(color = WhiteSoft, fontSize = 11.sp), maxLines = 1)
        }
    }
}

class StatsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatsWidget()
}
