package com.emtiaj.dndscheduler.widget

import android.content.Context
import androidx.compose.runtime.Composable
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
import androidx.glance.layout.Alignment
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
import com.emtiaj.dndscheduler.Routes
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.IslamicCalendar
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.PrayerTracker
import com.emtiaj.dndscheduler.engine.PrayerTracker.Mark
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// =====================================================================
// 5.0 · Prayer tracker: tap a circle to mark today's prayer
// =====================================================================

class TrackerWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(250.dp, 60.dp), DpSize(250.dp, 110.dp)))

    override suspend fun content(context: Context): @Composable () -> Unit {
        val cfg = Prefs.get(context).current.prayer
        val today = LocalDate.now(cfg.zone)
        val marks = PrayerTracker.day(context, today)
        val stats = PrayerTracker.stats(context, today)
        return { Content(marks, stats) }
    }

    @Composable
    private fun Content(marks: List<Mark>, stats: PrayerTracker.Stats) {
        val ctx = LocalContext.current
        val tall = LocalSize.current.height >= 100.dp
        val open = actionStartActivity<MainActivity>(actionParametersOf(androidx.glance.action.ActionParameters.Key<String>(MainActivity.EXTRA_ROUTE) to Routes.PRAYER))
        Frame(WidgetFamily.SALAH, live = false, skyline = tall, padding = if (tall) 12.dp else 8.dp, modifier = GlanceModifier.clickable(open)) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                if (tall) {
                    Row(GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(ctx.getString(R.string.tracker_title), style = TextStyle(color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1, modifier = GlanceModifier.defaultWeight())
                        Image(ImageProvider(R.drawable.ic_w_flame), null, GlanceModifier.size(14.dp))
                        Spacer(GlanceModifier.width(4.dp))
                        Text(ctx.getString(R.string.tracker_streak, TimeFormat.number(ctx, stats.streak)),
                            style = TextStyle(color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                    Spacer(GlanceModifier.height(8.dp))
                }
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Prayer.entries.forEachIndexed { i, p ->
                        if (i > 0) Spacer(GlanceModifier.width(4.dp))
                        Column(
                            GlanceModifier.defaultWeight().clickable(WidgetActions.action(ctx, WidgetActions.TRACK, p.ordinal)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Image(
                                ImageProvider(when (marks[i]) {
                                    Mark.PRAYED -> R.drawable.ic_w_dot_done
                                    Mark.MADE_UP -> R.drawable.ic_w_dot_made
                                    Mark.MISSED -> R.drawable.ic_w_dot_missed
                                    Mark.NONE -> R.drawable.ic_w_dot_empty
                                }),
                                FocusEngine.prayerLabel(ctx, p, false), GlanceModifier.size(if (tall) 34.dp else 28.dp),
                            )
                            Spacer(GlanceModifier.height(3.dp))
                            Text(FocusEngine.prayerLabel(ctx, p, false),
                                style = TextStyle(color = WhiteSoft, fontSize = 10.sp, textAlign = TextAlign.Center), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

class TrackerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TrackerWidget()
}

// =====================================================================
// 5.0 · Hijri date and the next big day
// =====================================================================

class HijriWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 110.dp), DpSize(250.dp, 110.dp)))

    override suspend fun content(context: Context): @Composable () -> Unit {
        val cfg = Prefs.get(context).current.prayer
        val today = LocalDate.now(cfg.zone)
        val next = IslamicCalendar.upcoming(cfg, today, 1).firstOrNull()
        return { Content(cfg, today, next) }
    }

    @Composable
    private fun Content(cfg: PrayerConfig, today: LocalDate, next: IslamicCalendar.Event?) {
        val ctx = LocalContext.current
        val wide = LocalSize.current.width >= 200.dp
        val h = cfg.hijri(today)
        val lang = ctx.resources.configuration.locales[0].language
        val months = com.emtiaj.dndscheduler.engine.Hijri.months(lang)
        val open = actionStartActivity<MainActivity>(actionParametersOf(androidx.glance.action.ActionParameters.Key<String>(MainActivity.EXTRA_ROUTE) to Routes.CALENDAR))
        Frame(WidgetFamily.NIGHT, live = false, stars = true, padding = 14.dp, modifier = GlanceModifier.clickable(open)) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Text(TimeFormat.number(ctx, h.day), style = TextStyle(color = White, fontSize = if (wide) 40.sp else 34.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                val monthYear = when {
                    lang == "zh" && wide -> "${h.year}年${months[h.month - 1]}"
                    lang == "zh" -> "${h.year}年${h.month}月"
                    else -> months[h.month - 1] + " " + TimeFormat.number(ctx, h.year)
                }
                Text(monthYear, style = TextStyle(color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text(com.emtiaj.dndscheduler.ui.util.TimeFormat.digits(ctx, today.format(DateTimeFormatter.ofPattern(if (wide) "EEEE, d MMMM" else "EEE d MMM", Locale.getDefault()))),
                    style = TextStyle(color = WhiteSoft, fontSize = 12.sp), maxLines = 1)
                if (next != null) {
                    Spacer(GlanceModifier.height(8.dp))
                    val days = ChronoUnit.DAYS.between(today, if (next.night) next.date.minusDays(1) else next.date).toInt()
                    val name = FocusEngine.eventName(ctx, next.kind)
                    Text(
                        when (days) {
                            0 -> ctx.getString(R.string.cal_next_today, name)
                            1 -> ctx.getString(R.string.cal_next_tomorrow, name)
                            else -> ctx.getString(R.string.cal_next_in, name, TimeFormat.number(ctx, days))
                        },
                        style = TextStyle(color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 2,
                    )
                }
            }
        }
    }
}

class HijriWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HijriWidget()
}
