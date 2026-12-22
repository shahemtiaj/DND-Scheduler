package com.emtiaj.dndscheduler.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.text.TextAlign
import androidx.glance.appwidget.cornerRadius
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.emtiaj.dndscheduler.MainActivity
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.Instant

/** Loads a widget's data and returns its UI, so the same UI can also be rendered in tests. */
interface WidgetContent {
    suspend fun content(context: Context): @Composable () -> Unit
}

/**
 * Base for every widget. Android keeps a widget's session alive for a while after
 * a tap, and while it is alive updateAll() only recomposes: data loaded once in
 * provideGlance would stay stale, so the buttons looked like they did nothing.
 * Here the content is reloaded whenever [WidgetBus] is bumped.
 */
abstract class LiveWidget : GlanceAppWidget(), WidgetContent {
    final override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = content(context)
        val startVersion = WidgetBus.version.value
        provideContent {
            val v by WidgetBus.version.collectAsState()
            val ui by produceState<@Composable () -> Unit>(first, v) {
                if (v != startVersion) value = content(context)
            }
            ui()
        }
    }
}

/** Bumped after every change, so live widget sessions reload their data. */
object WidgetBus {
    val version = MutableStateFlow(0L)
    fun bump() = version.update { it + 1 }
}

// ---------- shared look (see WidgetDesign.kt) ----------
// Every widget sits on a rich, dark gradient now, so text is light in both phone themes.
internal val TextPrimary = White
internal val TextSecondary = WhiteSoft
internal val TextOnAccent = Navy
internal val Accent = Cyan

internal fun isNight(context: Context) =
    (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

@Composable
internal fun Chip(label: String, primary: Boolean, modifier: GlanceModifier) = Pill(label, primary, modifier)

/**
 * A countdown that ticks every second on the home screen. It is a Chronometer, so the
 * launcher runs it by itself and the widget costs no extra updates or battery.
 */
@Composable
internal fun LiveCountdown(until: Instant, onAccent: Boolean, sizeSp: Float, modifier: GlanceModifier = GlanceModifier) {
    val ctx = LocalContext.current
    val left = (until.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(0)
    val rv = android.widget.RemoteViews(ctx.packageName, R.layout.w_countdown_on).apply {
        setChronometer(R.id.w_chrono, android.os.SystemClock.elapsedRealtime() + left, null, true)
        setChronometerCountDown(R.id.w_chrono, true)
        setTextViewTextSize(R.id.w_chrono, android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp)
    }
    // A fixed height: on its own the remote view would fill all the space it is given.
    androidx.glance.appwidget.AndroidRemoteViews(rv, modifier.height((sizeSp * 1.3f).dp))
}

/** A slow comet ring turning around an icon while the phone is quiet. */
@Composable
internal fun LiveRing(modifier: GlanceModifier) {
    val ctx = LocalContext.current
    androidx.glance.appwidget.AndroidRemoteViews(android.widget.RemoteViews(ctx.packageName, R.layout.w_live_ring), modifier)
}

enum class PingColor(val layout: Int) { CYAN(R.layout.w_live_ping_cyan), GREEN(R.layout.w_live_ping_green), LAVENDER(R.layout.w_live_ping_lav) }

/** A dot that sends out a ring every second and a half: "this is happening now". */
@Composable
internal fun LivePing(color: PingColor, size: androidx.compose.ui.unit.Dp = 16.dp) {
    val ctx = LocalContext.current
    androidx.glance.appwidget.AndroidRemoteViews(android.widget.RemoteViews(ctx.packageName, color.layout), GlanceModifier.size(size))
}

/**
 * Lines that take turns in the same spot, sliding up every few seconds (a ViewFlipper,
 * which the launcher runs by itself). One line is shown as plain text.
 */
@Composable
internal fun FlipText(
    lines: List<String>,
    color: Int,
    sizeSp: Float,
    bold: Boolean = false,
    end: Boolean = false,
    modifier: GlanceModifier = GlanceModifier,
) {
    val ctx = LocalContext.current
    val list = lines.filter { it.isNotBlank() }.distinct()
    val line = when {
        end && bold -> R.layout.w_flip_line_end_bold
        end -> R.layout.w_flip_line_end_normal
        bold -> R.layout.w_flip_line_start_bold
        else -> R.layout.w_flip_line_start_normal
    }
    val rv = android.widget.RemoteViews(ctx.packageName, R.layout.w_flipper)
    list.ifEmpty { listOf("") }.forEach { t ->
        val child = android.widget.RemoteViews(ctx.packageName, line).apply {
            setTextViewText(R.id.w_flip_text, t)
            setTextColor(R.id.w_flip_text, color)
            setTextViewTextSize(R.id.w_flip_text, android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp)
        }
        rv.addView(R.id.w_flip, child)
    }
    androidx.glance.appwidget.AndroidRemoteViews(rv, modifier.height((sizeSp * 1.45f).dp))
}

@Composable
internal fun NoAccess() {
    val ctx = LocalContext.current
    Frame(WidgetFamily.FOCUS, live = false, modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())) {
        Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
            Orb(44.dp, live = false)
            Spacer(GlanceModifier.height(8.dp))
            Text(ctx.getString(R.string.widget_needs_access), style = TextStyle(color = WhiteSoft, fontSize = 12.sp, textAlign = TextAlign.Center))
        }
    }
}

// ---------- Quick Focus widget (class name kept from v1.0's Temporary DND widget) ----------
class QuickFocusWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(130.dp, 110.dp), DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp)))

    override suspend fun content(context: Context): @Composable () -> Unit {
        val data = WidgetData.load(context)
        return { if (!data.hasAccess) NoAccess() else Content(data) }
    }

    @Composable
    private fun Content(d: WidgetData) {
        val ctx = LocalContext.current
        val wide = LocalSize.current.width >= 240.dp
        val tall = LocalSize.current.height >= 170.dp
        val until = if (d.isOn) d.status.state?.until?.takeIf { it.isBefore(d.status.now.plusSeconds(24 * 3600)) } else null
        Frame(WidgetFamily.FOCUS, live = d.isOn, stars = d.isOn) {
            Column(GlanceModifier.fillMaxSize()) {
                Row(GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>()), verticalAlignment = Alignment.CenterVertically) {
                    Orb(if (wide) 42.dp else 36.dp, live = d.isOn)
                    Spacer(GlanceModifier.width(10.dp))
                    Column(GlanceModifier.defaultWeight()) {
                        Text(if (d.isOn) d.title else ctx.getString(R.string.quick_focus),
                            style = TextStyle(color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        when {
                            until != null && !tall -> LiveCountdown(until, onAccent = true, sizeSp = 17f)
                            d.isOn -> Text(d.subtitle, style = TextStyle(color = WhiteSoft, fontSize = 12.sp), maxLines = 1)
                            // Off: "tap a time" takes turns with what is coming next.
                            else -> FlipText(listOf(ctx.getString(R.string.widget_tap_to_quiet), if (d.upcoming.isNotEmpty()) "${d.title} · ${d.subtitle}" else ""),
                                WhiteSoftArgb, 12f, modifier = GlanceModifier.fillMaxWidth())
                        }
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                if (until != null && tall) {
                    Column(GlanceModifier.fillMaxWidth()) {
                        LiveCountdown(until, onAccent = true, sizeSp = 46f)
                        Text(ctx.getString(R.string.left_label), style = TextStyle(color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                    Spacer(GlanceModifier.defaultWeight())
                }
                if (d.isOn) {
                    Row(GlanceModifier.fillMaxWidth()) {
                        if (d.isQuick && d.status.state?.until != null && wide) {
                            Pill(ctx.getString(R.string.action_plus_15), false, GlanceModifier.defaultWeight().clickable(WidgetActions.action(ctx, WidgetActions.EXTEND)))
                            Spacer(GlanceModifier.width(8.dp))
                        } else if (!d.isQuick && d.status.state?.until != null && d.status.state.primary.source != com.emtiaj.dndscheduler.engine.QuietSource.TIMER) {
                            // A prayer or schedule: ten more minutes for this one only.
                            Pill(ctx.getString(R.string.action_plus_10), false, GlanceModifier.defaultWeight().clickable(WidgetActions.action(ctx, WidgetActions.PLUS_TEN)))
                            Spacer(GlanceModifier.width(8.dp))
                        }
                        Pill(ctx.getString(R.string.action_end), true, GlanceModifier.defaultWeight().clickable(WidgetActions.action(ctx, WidgetActions.END)))
                    }
                } else {
                    val opts = if (wide) listOf(30, 60, 120, -1) else listOf(30, 60)
                    Row(GlanceModifier.fillMaxWidth()) {
                        opts.forEachIndexed { i, m ->
                            if (i > 0) Spacer(GlanceModifier.width(8.dp))
                            Pill(
                                label = if (m < 0) "∞" else TimeFormat.duration(ctx, m),
                                primary = i == 0,
                                modifier = GlanceModifier.defaultWeight().clickable(WidgetActions.action(ctx, WidgetActions.START, m.coerceAtLeast(0))),
                            )
                        }
                    }
                    if (tall) {
                        Spacer(GlanceModifier.height(8.dp))
                        Pill(ctx.getString(R.string.until_next_alarm), false, GlanceModifier.fillMaxWidth().clickable(WidgetActions.action(ctx, WidgetActions.UNTIL_ALARM)))
                    }
                }
            }
        }
    }
}

class TemporaryDndWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickFocusWidget()
}

// ---------- Status widget with the 24h dial ----------
class StatusWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(120.dp, 120.dp), DpSize(250.dp, 120.dp)))

    override suspend fun content(context: Context): @Composable () -> Unit {
        val data = WidgetData.load(context)
        val density = context.resources.displayMetrics.density
        val bmp = DialRenderer.render(data.todayWindows, Instant.now(), (100 * density).toInt(), true, data.isOn, onGlass = true)
        return content@{
            if (!data.hasAccess) { NoAccess(); return@content }
            val ctx = LocalContext.current
            val wide = LocalSize.current.width >= 240.dp
            Frame(WidgetFamily.FOCUS, live = data.isOn, stars = data.isOn, padding = 14.dp,
                modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())) {
                if (wide) {
                    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        DialBox(bmp, data, 100)
                        Spacer(GlanceModifier.width(16.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (data.isOn) { LivePing(PingColor.CYAN, 14.dp); Spacer(GlanceModifier.width(4.dp)) }
                                Overline(if (data.isOn) ctx.getString(R.string.state_quiet_now) else ctx.getString(R.string.focus_off), if (data.isOn) Cyan else WhiteSoft)
                            }
                            Text(data.title, style = TextStyle(color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                            Text(data.subtitle, style = TextStyle(color = WhiteSoft, fontSize = 12.sp), maxLines = 2)
                        }
                    }
                } else {
                    Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                        DialBox(bmp, data, 80)
                        Spacer(GlanceModifier.height(4.dp))
                        Text(data.subtitle, style = TextStyle(color = WhiteSoft, fontSize = 11.sp, textAlign = TextAlign.Center), maxLines = 1)
                    }
                }
            }
        }
    }

    @Composable
    private fun DialBox(bmp: android.graphics.Bitmap, d: WidgetData, sizeDp: Int) {
        val ctx = LocalContext.current
        Box(GlanceModifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
            Image(ImageProvider(bmp), null, GlanceModifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(ImageProvider(R.drawable.ic_w_moon_light), null, GlanceModifier.size(if (sizeDp > 85) 20.dp else 16.dp))
                Text(if (d.isOn) ctx.getString(R.string.focus_on) else ctx.getString(R.string.state_off_short),
                    style = TextStyle(color = White, fontSize = if (sizeDp > 85) 13.sp else 11.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatusWidget()
}

// ---------- Today / Up next widget ----------
class TodayWidget : LiveWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp)))

    override suspend fun content(context: Context): @Composable () -> Unit {
        val data = WidgetData.load(context)
        return content@{
            if (!data.hasAccess) { NoAccess(); return@content }
            val ctx = LocalContext.current
            val tall = LocalSize.current.height >= 170.dp
            Frame(WidgetFamily.FOCUS, live = data.isOn, padding = 14.dp, modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())) {
                Column(GlanceModifier.fillMaxSize()) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(ctx.getString(R.string.widget_up_next), style = TextStyle(color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            modifier = GlanceModifier.defaultWeight())
                        if (data.isOn) { LivePing(PingColor.CYAN, 14.dp); Spacer(GlanceModifier.width(4.dp)) }
                        Overline(if (data.isOn) ctx.getString(R.string.focus_on) else ctx.getString(R.string.state_off_short), if (data.isOn) Cyan else WhiteSoft)
                    }
                    Spacer(GlanceModifier.height(8.dp))
                    val items = data.upcoming.take(if (tall) 3 else 1)
                    if (items.isEmpty() || !data.masterEnabled) {
                        Text(ctx.getString(if (data.masterEnabled) R.string.nothing_planned else R.string.schedules_paused),
                            style = TextStyle(color = WhiteSoft, fontSize = 13.sp))
                    }
                    items.forEachIndexed { i, w ->
                        if (i > 0) Spacer(GlanceModifier.height(6.dp))
                        val now = data.status.now
                        val running = now in w
                        Row(
                            GlanceModifier.fillMaxWidth().cornerRadius(14.dp)
                                .background(ImageProvider(if (running) R.drawable.wbg_tile_white else R.drawable.wbg_tile_glass))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(ImageProvider(if (w.source == com.emtiaj.dndscheduler.engine.QuietSource.PRAYER) R.drawable.ic_w_mosque_light else R.drawable.ic_w_moon_light),
                                null, GlanceModifier.size(16.dp))
                            Spacer(GlanceModifier.width(10.dp))
                            Column(GlanceModifier.defaultWeight()) {
                                Text(w.label, style = TextStyle(color = if (running) Navy else White, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                                Text(TimeFormat.range(ctx, w.start, w.end),
                                    style = TextStyle(color = if (running) Navy else WhiteSoft, fontSize = 12.sp), maxLines = 1)
                            }
                            Text(
                                if (running) ctx.getString(R.string.focus_on) else TimeFormat.durationBetween(ctx, now, w.start),
                                style = TextStyle(color = if (running) Navy else Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

// ---------- actions ----------
val MinutesKey = ActionParameters.Key<Int>("minutes")

class StartQuickCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val m = parameters[MinutesKey] ?: 30
        FocusActions.startQuick(context, if (m < 0) null else m)
    }
}

class UntilAlarmCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        if (!FocusActions.startUntilAlarm(context)) FocusActions.startQuick(context, 8 * 60)
    }
}

class ExtendCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        FocusActions.extendQuick(context, 15)
}

/** "+10 min" on a running prayer or schedule. */
class PlusTenCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        FocusActions.extendCurrent(context, 10)
    }
}

class EndCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        FocusActions.endNow(context)
    }
}

/** One-tap toggle: quiet → off, off → Quick Focus for the tile length. */
class ToggleCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        FocusActions.toggle(context)
    }
}
