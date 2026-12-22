package com.emtiaj.dndscheduler.widget

import android.os.Build
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.emtiaj.dndscheduler.R

/*
 * "Night Glass": the look of every widget.
 *
 * Each widget sits on a deep gradient in its family's colours, with two soft lights that
 * drift in slow circles behind it (faster and brighter while the phone is quiet) and a
 * glass shine on top. The lights are indeterminate ProgressBars with rotating gradient
 * drawables: the one kind of animation a launcher runs for a widget on its own, so it
 * costs no updates and stops when the screen is off.
 */

enum class WidgetFamily(val base: Int, val baseLive: Int, val calm: Int, val live: Int) {
    /** Quick Focus, status, schedules, stats: the app's cobalt and cyan. */
    FOCUS(R.drawable.wbg_focus, R.drawable.wbg_focus_live, R.layout.w_aurora_focus_calm, R.layout.w_aurora_focus_live),
    /** Prayer: emerald with a little gold, and a mosque skyline. */
    SALAH(R.drawable.wbg_salah, R.drawable.wbg_salah, R.layout.w_aurora_salah_calm, R.layout.w_aurora_salah_live),
    /** Bedtime: indigo and violet with stars. */
    NIGHT(R.drawable.wbg_night, R.drawable.wbg_night, R.layout.w_aurora_night_calm, R.layout.w_aurora_night_live),
}

internal val White = ColorProvider(day = Color.White, night = Color.White)
internal val WhiteSoft = ColorProvider(day = Color(0xC7FFFFFF), night = Color(0xC7FFFFFF))
internal val WhiteFaint = ColorProvider(day = Color(0x8CFFFFFF), night = Color(0x8CFFFFFF))
internal val Navy = ColorProvider(day = Color(0xFF0B1C4B), night = Color(0xFF0B1C4B))
internal val Cyan = ColorProvider(day = Color(0xFF8FE6FF), night = Color(0xFF8FE6FF))
internal val Mint = ColorProvider(day = Color(0xFF6EE7B7), night = Color(0xFF6EE7B7))
internal val Gold = ColorProvider(day = Color(0xFFF7CF6B), night = Color(0xFFF7CF6B))
internal val DeepGreen = ColorProvider(day = Color(0xFF065F46), night = Color(0xFF065F46))
internal val Lilac = ColorProvider(day = Color(0xFFD5CCFF), night = Color(0xFFD5CCFF))

internal const val WhiteSoftArgb = 0xC7FFFFFF.toInt()
internal const val CyanArgb = 0xFF8FE6FF.toInt()
internal const val GoldArgb = 0xFFF7CF6B.toInt()

/** The background of every widget: gradient, drifting lights, optional stars or skyline, glass shine. */
@Composable
internal fun Frame(
    family: WidgetFamily,
    live: Boolean,
    modifier: GlanceModifier = GlanceModifier,
    stars: Boolean = false,
    skyline: Boolean = false,
    padding: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    Box(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(ImageProvider(if (live) family.baseLive else family.base))) {
        // Rounded clipping of the moving lights needs Android 12; older phones get the still gradient.
        if (Build.VERSION.SDK_INT >= 31) {
            AndroidRemoteViews(RemoteViews(ctx.packageName, if (live) family.live else family.calm), GlanceModifier.fillMaxSize())
        }
        if (stars) Image(ImageProvider(R.drawable.w_stars), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (skyline) {
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Image(ImageProvider(R.drawable.w_skyline), null, GlanceModifier.fillMaxWidth().height(44.dp), contentScale = ContentScale.FillBounds)
            }
        }
        Box(modifier.fillMaxSize().padding(padding)) { content() }
    }
}

/** A pill button. The main action is white with dark text; the rest are glass. */
@Composable
internal fun Pill(label: String, primary: Boolean, modifier: GlanceModifier, height: Dp = 44.dp, textSize: TextUnit = 14.sp) {
    Box(
        modifier.height(height).cornerRadius(height / 2)
            .background(ImageProvider(if (primary) R.drawable.wbg_pill_white else R.drawable.wbg_pill_glass)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(color = if (primary) Navy else White, fontSize = textSize, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            maxLines = 1,
        )
    }
}

/** The moon in a glass orb; while the phone is quiet a comet ring turns around it. */
@Composable
internal fun Orb(size: Dp, live: Boolean, icon: Int = R.drawable.ic_w_moon_light) {
    Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        if (live) LiveRing(GlanceModifier.fillMaxSize())
        Box(
            GlanceModifier.size(size - 8.dp).cornerRadius((size - 8.dp) / 2).background(ImageProvider(R.drawable.wbg_orb)),
            contentAlignment = Alignment.Center,
        ) {
            Image(ImageProvider(icon), null, GlanceModifier.size((size.value * 0.42f).dp))
        }
    }
}

/** Small label in capitals-free sentence case over the content, like "Next prayer". */
@Composable
internal fun Overline(text: String, color: androidx.glance.unit.ColorProvider = WhiteSoft, modifier: GlanceModifier = GlanceModifier) {
    Text(text, style = TextStyle(color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1, modifier = modifier)
}
