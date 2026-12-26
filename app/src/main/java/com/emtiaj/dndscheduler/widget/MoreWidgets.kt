package com.emtiaj.dndscheduler.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.background
import androidx.glance.appwidget.cornerRadius
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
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
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusStatus
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.Routes
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId


// =====================================================================
// 5. Bedtime
// =====================================================================

/** What the bedtime widget shows. Pure data, so it can be unit tested. */
data class Bedtime(
    val sleeping: Boolean,
    /** When the current sleep ends (sleeping), or the next bedtime (not sleeping). */
    val start: Instant?,
    val end: Instant?,
    val label: String?,
    val alarm: Instant?,
) {
    companion object {
        /** A night schedule: the moon icon, starting in the evening or just after midnight. */
        fun isSleep(w: QuietWindow, zone: ZoneId): Boolean {
            if (w.source != QuietSource.SCHEDULE || w.icon != "moon") return false
            val h = w.start.atZone(zone).hour
            return h >= 19 || h <= 2
        }

        fun compute(st: FocusStatus, alarm: Instant?, zone: ZoneId = ZoneId.systemDefault()): Bedtime {
            val now = st.now
            val state = st.state
            val untilAlarm = st.isQuick && alarm != null && state?.until != null &&
                kotlin.math.abs(state.until.epochSecond - alarm.epochSecond) < 120
            if (state != null && (isSleep(state.primary, zone) || untilAlarm)) {
                return Bedtime(true, state.primary.start, state.until, state.primary.label, alarm)
            }
            val next = st.windows.filter { isSleep(it, zone) && it.start.isAfter(now) }.minByOrNull { it.start }
            return Bedtime(false, next?.start, next?.end, next?.label, alarm)
        }
    }
}

class BedtimeWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(130.dp, 110.dp), DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp)))

    override suspend fun content(context: Context): @Composable () -> Unit {
        val st = FocusStatus.load(context)
        val alarm = FocusActions.nextAlarm(context)?.let { Instant.ofEpochMilli(it) }
        val b = Bedtime.compute(st, alarm)
        val hasAccess = st.hasAccess
        return { if (!hasAccess) NoAccess() else Content(b, st.now) }
    }

    @Composable
    private fun Content(b: Bedtime, now: Instant) {
        val ctx = LocalContext.current
        val wide = LocalSize.current.width >= 240.dp
        val tall = LocalSize.current.height >= 170.dp
        Frame(WidgetFamily.NIGHT, live = b.sleeping, stars = true, modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())) {
            Column(GlanceModifier.fillMaxSize()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (b.sleeping) LivePing(PingColor.LAVENDER, 16.dp)
                    else Image(ImageProvider(R.drawable.ic_w_moon_white), null, GlanceModifier.size(16.dp))
                    Spacer(GlanceModifier.width(6.dp))
                    Overline(ctx.getString(if (b.sleeping) R.string.bedtime_sleeping else R.string.widget_bedtime_label), Lilac, GlanceModifier.defaultWeight())
                    if (wide) {
                        val sleepLen = if (b.start != null && b.end != null && !b.sleeping)
                            ctx.getString(R.string.bedtime_sleep_for, TimeFormat.durationBetween(ctx, b.start, b.end)) else ""
                        FlipText(
                            listOf(b.alarm?.let { ctx.getString(R.string.bedtime_alarm_at, TimeFormat.time(ctx, it)) } ?: ctx.getString(R.string.bedtime_no_alarm), sleepLen),
                            WhiteSoftArgb, 11f, end = true, modifier = GlanceModifier.width(140.dp),
                        )
                    }
                }
                Spacer(GlanceModifier.height(if (tall) 14.dp else 6.dp))
                if (b.sleeping) {
                    val end = b.end
                    if (end != null) {
                        LiveCountdown(end, onAccent = true, sizeSp = if (tall) 40f else if (wide) 30f else 24f)
                        Text(ctx.getString(R.string.bedtime_wake_at, TimeFormat.time(ctx, end)),
                            style = TextStyle(color = WhiteSoft, fontSize = 12.sp), maxLines = 1)
                    } else {
                        Text(ctx.getString(R.string.until_off), style = TextStyle(color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                } else if (b.start != null) {
                    Text(TimeFormat.time(ctx, b.start),
                        style = TextStyle(color = White, fontSize = if (tall) 34.sp else 26.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text(ctx.getString(R.string.widget_prayer_in, TimeFormat.durationBetween(ctx, now, b.start)),
                        style = TextStyle(color = Lilac, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
                } else {
                    Text(ctx.getString(R.string.bedtime_none), style = TextStyle(color = WhiteSoft, fontSize = 12.sp), maxLines = 2)
                }
                Spacer(GlanceModifier.defaultWeight())
                if (b.sleeping) {
                    Pill(ctx.getString(R.string.action_end), false, GlanceModifier.fillMaxWidth().clickable(WidgetActions.action(ctx, WidgetActions.END)))
                } else {
                    Pill(ctx.getString(R.string.bedtime_sleep_now), true, GlanceModifier.fillMaxWidth().clickable(WidgetActions.action(ctx, WidgetActions.UNTIL_ALARM)))
                }
            }
        }
    }
}

class BedtimeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BedtimeWidget()
}

// =====================================================================
// 6. Salah times (all five in one row)
// =====================================================================

class SalahTimesWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(250.dp, 60.dp), DpSize(250.dp, 110.dp)))

    override suspend fun content(context: Context): @Composable () -> Unit {
        val cfg = Prefs.get(context).current.prayer
        val st = FocusStatus.load(context)
        val now = Instant.now()
        val next = NextPrayer.compute(cfg, now)
        val quietNow = st.state?.primary?.source == QuietSource.PRAYER
        return { Content(cfg, next, now, quietNow) }
    }

    @Composable
    private fun Content(cfg: PrayerConfig, n: NextPrayer, now: Instant, quietNow: Boolean) {
        val ctx = LocalContext.current
        val tall = LocalSize.current.height >= 100.dp
        val friday = now.atZone(n.zone).toLocalDate().let {
            // n.all belongs to the day of the next prayer (tomorrow after Isha).
            if (n.at.atZone(n.zone).toLocalDate() != it) it.plusDays(1) else it
        }.dayOfWeek == DayOfWeek.FRIDAY
        val open = actionStartActivity<MainActivity>(
            actionParametersOf(androidx.glance.action.ActionParameters.Key<String>(MainActivity.EXTRA_ROUTE) to Routes.PRAYER)
        )
        Frame(WidgetFamily.SALAH, live = quietNow, skyline = tall, padding = if (tall) 12.dp else 8.dp, modifier = GlanceModifier.clickable(open)) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                if (tall) {
                    Row(GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(ImageProvider(R.drawable.ic_w_mosque_light), null, GlanceModifier.size(16.dp))
                        Spacer(GlanceModifier.width(6.dp))
                        Text(ctx.getString(R.string.salah_today), style = TextStyle(color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1, modifier = GlanceModifier.defaultWeight())
                        if (quietNow) {
                            LivePing(PingColor.GREEN, 14.dp)
                            Spacer(GlanceModifier.width(4.dp))
                            Text(ctx.getString(R.string.widget_prayer_quiet_now),
                                style = TextStyle(color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
                        } else {
                            val name = FocusEngine.prayerLabel(ctx, n.prayer, n.isJumuah)
                            FlipText(
                                listOf(
                                    "$name " + ctx.getString(R.string.widget_prayer_in, TimeFormat.durationBetween(ctx, now, n.at)),
                                    if (cfg.enabled && n.quietFrom != null) ctx.getString(R.string.widget_prayer_quiet_at, TimeFormat.time(ctx, n.local(n.quietFrom))) else "",
                                    TimeFormat.hijri(ctx, cfg.hijri(now.atZone(n.zone).toLocalDate())),
                                ),
                                GoldArgb, 12f, bold = true, end = true, modifier = GlanceModifier.width(170.dp),
                            )
                        }
                    }
                    Spacer(GlanceModifier.height(8.dp))
                }
                Row(GlanceModifier.fillMaxWidth()) {
                    n.all.forEachIndexed { i, (p, t) ->
                        if (i > 0) Spacer(GlanceModifier.width(5.dp))
                        val isNext = i == n.nextIndex
                        // The prayer being kept quiet is the one before "next" (Isha, once next is tomorrow's Fajr).
                        val isQuiet = quietNow && i == (if (n.nextIndex == 0) n.all.lastIndex else n.nextIndex - 1)
                        Column(
                            GlanceModifier.defaultWeight().cornerRadius(14.dp).background(ImageProvider(when {
                                isQuiet -> R.drawable.wbg_tile_gold
                                isNext -> R.drawable.wbg_tile_white
                                else -> R.drawable.wbg_tile_glass
                            })).padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(FocusEngine.prayerLabel(ctx, p, friday && p == com.emtiaj.dndscheduler.engine.Prayer.DHUHR),
                                style = TextStyle(color = when { isNext -> DeepGreen; isQuiet -> Gold; else -> WhiteSoft },
                                    fontSize = 11.sp, fontWeight = if (isNext || isQuiet) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center),
                                maxLines = 1)
                            Text(TimeFormat.compactTime(ctx, t),
                                style = TextStyle(color = if (isNext) DeepGreen else White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                                maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

class SalahTimesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SalahTimesWidget()
}
