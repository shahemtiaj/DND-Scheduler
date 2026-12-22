package com.emtiaj.dndscheduler

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import com.emtiaj.dndscheduler.widget.WidgetContent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.FocusActions
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.widget.PrayerWidget
import com.emtiaj.dndscheduler.widget.BedtimeWidget
import com.emtiaj.dndscheduler.widget.SalahTimesWidget
import com.emtiaj.dndscheduler.widget.QuickFocusWidget
import com.emtiaj.dndscheduler.widget.StatsWidget
import com.emtiaj.dndscheduler.widget.StatusWidget
import com.emtiaj.dndscheduler.widget.TodayWidget
import com.emtiaj.dndscheduler.widget.ToggleWidget
import com.emtiaj.dndscheduler.widget.WeekWidget
import kotlinx.coroutines.runBlocking
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalTime

/**
 * Renders the real Glance widgets (same code the launcher runs) to PNGs, for review
 * and for the widget-picker previews.
 * Run: ./gradlew testDebugUnitTest --tests '*WidgetRenderTest*' -Proborazzi.record=true
 * Output: app/build/outputs/widgets/
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetRenderTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun onlyWhenRecording() {
        Assume.assumeTrue(System.getProperty("roborazzi.test.record") == "true")
    }

    @Before fun seed() = runBlocking {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Dhaka"))
        val nm = ctx.getSystemService(NotificationManager::class.java)
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        DndDatabase.resetForTests(); Prefs.resetForTests()
        ctx.deleteDatabase(DndDatabase.NAME)
        val db = DndDatabase.get(ctx)
        val h = LocalTime.now().hour
        db.dndDao().insert(DndSchedule(name = "Sleep", startHour = 23, startMinute = 0, endHour = 6, endMinute = 30, icon = "moon", color = 1))
        db.dndDao().insert(DndSchedule(name = "Office", startHour = (h + 2) % 24, startMinute = 0, endHour = (h + 5) % 24, endMinute = 0,
            days = "7,1,2,3,4", mode = FocusMode.ALARMS.id, icon = "work"))
        db.dndDao().insert(DndSchedule(name = "Study", startHour = 19, startMinute = 30, endHour = 21, endMinute = 0, days = "6,1,3", icon = "book", color = 2))
        val day = 86_400_000L
        val t0 = System.currentTimeMillis()
        for (d in 0..9) {
            val start = t0 - d * day - 5 * 3_600_000L
            val len = (2 + d % 3) * 3_600_000L
            db.usageDao().insert(DndUsage(startTimeMillis = start, endTimeMillis = start + len, durationMillis = len, label = "Sleep", kind = DndUsage.KIND_SCHEDULE))
        }
        Prefs.get(ctx).setPrayer(PrayerConfig(enabled = true, cityId = "habiganj"))
    }

    private fun render(widget: GlanceAppWidget, size: DpSize, name: String, night: Boolean = false, preview: Boolean = false) = runBlocking {
        val content = (widget as WidgetContent).content(ctx)
        val rv = GlanceRemoteViews().compose(ctx, size) { content() }.remoteViews
        val density = ctx.resources.displayMetrics.density
        val w = (size.width.value * density).toInt()
        val h = (size.height.value * density).toInt()
        val parent = FrameLayout(ctx)
        val view: View = rv.apply(ctx, parent)
        parent.addView(view, FrameLayout.LayoutParams(w, h))
        parent.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, w, h)
        val pad = if (preview) 0 else (16 * density).toInt()
        val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (!preview) {
            val p = android.graphics.Paint().apply {
                shader = android.graphics.LinearGradient(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(),
                    Color.parseColor(if (night) "#1A1030" else "#C9A8F0"), Color.parseColor(if (night) "#2A1858" else "#8E7BE8"), android.graphics.Shader.TileMode.CLAMP)
            }
            c.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), p)
        }
        c.translate(pad.toFloat(), pad.toFloat())
        parent.draw(c)
        val dir = File(if (preview) "build/outputs/widget_previews" else "build/outputs/widgets").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val small = DpSize(150.dp, 150.dp)
    private val wide = DpSize(320.dp, 150.dp)
    private val large = DpSize(320.dp, 250.dp)

    private fun all(suffix: String, night: Boolean) {
        render(PrayerWidget(), small, "prayer_small$suffix", night)
        render(PrayerWidget(), large, "prayer_large$suffix", night)
        render(WeekWidget(), large, "week_large$suffix", night)
        render(WeekWidget(), DpSize(320.dp, 320.dp), "week_xl$suffix", night)
        render(ToggleWidget(), DpSize(70.dp, 70.dp), "toggle_1x1$suffix", night)
        render(ToggleWidget(), DpSize(110.dp, 110.dp), "toggle_2x2$suffix", night)
        render(StatsWidget(), small, "stats_small$suffix", night)
        render(StatsWidget(), wide, "stats_wide$suffix", night)
        render(QuickFocusWidget(), wide, "quick_wide$suffix", night)
        render(StatusWidget(), wide, "status_wide$suffix", night)
        render(TodayWidget(), large, "today_large$suffix", night)
        render(BedtimeWidget(), small, "bedtime_small$suffix", night)
        render(BedtimeWidget(), wide, "bedtime_wide$suffix", night)
        render(SalahTimesWidget(), DpSize(320.dp, 76.dp), "salah_row$suffix", night)
        render(SalahTimesWidget(), DpSize(320.dp, 130.dp), "salah_tall$suffix", night)
    }

    @Test fun light() = all("", false)
    @Test @Config(qualifiers = "+night") fun dark() = all("_dark", true)
    @Test @Config(qualifiers = "+bn") fun bangla() = all("_bn", false)
    /** Images for the widget picker (res/drawable-nodpi/widget_preview_*.png). */
    @Test fun previews() {
        render(PrayerWidget(), DpSize(160.dp, 160.dp), "widget_preview_prayer", preview = true)
        render(WeekWidget(), DpSize(300.dp, 230.dp), "widget_preview_week", preview = true)
        render(ToggleWidget(), DpSize(110.dp, 110.dp), "widget_preview_toggle", preview = true)
        render(StatsWidget(), DpSize(160.dp, 160.dp), "widget_preview_stats", preview = true)
        render(BedtimeWidget(), DpSize(160.dp, 160.dp), "widget_preview_bedtime", preview = true)
        render(QuickFocusWidget(), DpSize(300.dp, 150.dp), "widget_preview_quick", preview = true)
        render(StatusWidget(), DpSize(300.dp, 150.dp), "widget_preview_status", preview = true)
        render(TodayWidget(), DpSize(300.dp, 230.dp), "widget_preview_today", preview = true)
        render(SalahTimesWidget(), DpSize(320.dp, 76.dp), "widget_preview_salah_times", preview = true)
    }

    @Test fun quickOn() {
        runBlocking { FocusActions.startQuick(ctx, 45) }
        render(ToggleWidget(), DpSize(110.dp, 110.dp), "toggle_on", false)
        render(QuickFocusWidget(), wide, "quick_on", false)
        render(StatusWidget(), wide, "status_on", false)
        render(QuickFocusWidget(), small, "quick_on_small", false)
        render(QuickFocusWidget(), large, "quick_on_large", false)
    }

    @Test fun sleeping() {
        runBlocking { FocusActions.startQuick(ctx, 7 * 60) }
        render(BedtimeWidget(), wide, "bedtime_on_wide", false)
    }
}
