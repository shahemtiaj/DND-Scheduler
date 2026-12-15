package com.emtiaj.dndscheduler.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import androidx.glance.appwidget.updateAll
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.DndController
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.FocusPlanner
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Everything a widget needs, computed once per refresh. */
data class WidgetData(
    val isOn: Boolean,
    val isQuick: Boolean,
    val title: String,          // "Sleep" / "Quick Focus" / "Focus off"
    val subtitle: String,       // "until 7:00 AM" / "Next: Work · 9:00 AM"
    val todayWindows: List<QuietWindow>,
    val upcoming: List<QuietWindow>,
    val hasAccess: Boolean,
    val masterEnabled: Boolean,
) {
    companion object {
        suspend fun load(context: Context): WidgetData {
            val now = Instant.now()
            val windows = FocusEngine.timeline(context, now)
            val state = FocusPlanner.stateAt(windows, now)
                ?.takeIf { Prefs.get(context).overrideUntil <= now.toEpochMilli() || it.primary.source == QuietSource.QUICK }
            val next = FocusPlanner.nextWindow(windows, now)
            val zone = ZoneId.systemDefault()
            val dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant()
            val dayEnd = dayStart.plusSeconds(86_400)
            val today = windows.filter { it.end.isAfter(dayStart) && it.start.isBefore(dayEnd) }
            val quickLabel = context.getString(R.string.quick_focus)
            val title = when {
                state == null -> context.getString(R.string.state_off)
                state.primary.source == QuietSource.QUICK -> quickLabel
                else -> state.primary.label
            }
            val subtitle = when {
                state != null -> state.until?.let { context.getString(R.string.until_x, TimeFormat.time(context, it)) }
                    ?: context.getString(R.string.until_off)
                next != null -> context.getString(R.string.next_x_at_y, next.label, TimeFormat.time(context, next.start))
                else -> context.getString(R.string.nothing_planned)
            }
            return WidgetData(
                isOn = state != null,
                isQuick = state?.primary?.source == QuietSource.QUICK,
                title = title,
                subtitle = subtitle,
                todayWindows = today,
                upcoming = windows.filter { it.end.isAfter(now) && it.source != QuietSource.QUICK }.take(4),
                hasAccess = DndController(context).hasAccess,
                masterEnabled = Prefs.get(context).current.masterEnabled,
            )
        }
    }
}

object WidgetSync {
    suspend fun updateAll(context: Context) {
        runCatching { QuickFocusWidget().updateAll(context) }
        runCatching { StatusWidget().updateAll(context) }
        runCatching { TodayWidget().updateAll(context) }
    }
}

/** Draws the 24-hour dial as a bitmap, since widgets can't draw on a canvas directly. */
object DialRenderer {
    fun render(windows: List<QuietWindow>, now: Instant, sizePx: Int, dark: Boolean, on: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val stroke = sizePx * 0.10f
        val pad = stroke / 2 + sizePx * 0.03f
        val rect = RectF(pad, pad, sizePx - pad, sizePx - pad)
        val zone = ZoneId.systemDefault()
        val dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant()

        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = stroke
            color = if (dark) Color.parseColor("#1E2A4A") else Color.parseColor("#E6ECF7")
        }
        c.drawArc(rect, 0f, 360f, false, track)

        // hour ticks
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.parseColor("#3A4A72") else Color.parseColor("#C3CDE0")
            strokeWidth = sizePx * 0.012f; strokeCap = Paint.Cap.ROUND
        }
        val cx = sizePx / 2f; val r = rect.width() / 2f
        for (h in 0 until 24 step 3) {
            val a = Math.toRadians(h * 15.0 - 90)
            val r1 = r - stroke * 0.95f; val r2 = r - stroke * 1.35f
            c.drawLine(cx + (r1 * Math.cos(a)).toFloat(), cx + (r1 * Math.sin(a)).toFloat(),
                cx + (r2 * Math.cos(a)).toFloat(), cx + (r2 * Math.sin(a)).toFloat(), tick)
        }

        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND
            shader = SweepGradient(cx, cx, intArrayOf(
                Color.parseColor("#0047AB"), Color.parseColor("#2F6BFF"), Color.parseColor("#22C5F0"), Color.parseColor("#0047AB")
            ), null)
        }
        val prayerArc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = Color.parseColor("#34D399")
        }
        for (w in windows) {
            val s = ((w.start.epochSecond - dayStart.epochSecond).coerceIn(0, 86_400)) / 240f
            val e = ((w.end.epochSecond - dayStart.epochSecond).coerceIn(0, 86_400)) / 240f
            if (e - s > 0.5f) c.drawArc(rect, s - 90f, e - s, false, if (w.source == QuietSource.PRAYER) prayerArc else arc)
        }

        val nowDeg = (now.epochSecond - dayStart.epochSecond) / 240f
        val a = Math.toRadians(nowDeg - 90.0)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (on) Color.WHITE else if (dark) Color.WHITE else Color.parseColor("#0B1C4B") }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22C5F0") }
        val px = cx + (r * Math.cos(a)).toFloat(); val py = cx + (r * Math.sin(a)).toFloat()
        c.drawCircle(px, py, stroke * 0.62f, ring)
        c.drawCircle(px, py, stroke * 0.38f, dot)
        return bmp
    }
}
