package com.emtiaj.dndscheduler

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emtiaj.dndscheduler.model.FocusMode
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.widget.DialRenderer
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/**
 * Renders the widget-picker preview images.
 * Run with -Proborazzi.record=true, then copy the PNGs in build/outputs/widget_previews
 * into res/drawable-nodpi (rounded corners are masked afterwards).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h400dp-xxhdpi")
class WidgetPreviewRender {
    // Let background engine runs finish before Robolectric tears the test down.
    @org.junit.After fun drainEngine() { com.emtiaj.dndscheduler.engine.FocusEngine.awaitIdleForTests() }

    @Before fun onlyWhenRecording() {
        // Image renders are for design review; skip them in normal test runs.
        Assume.assumeTrue(System.getProperty("roborazzi.test.record") == "true")
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val ink = Color(0xFF0E1526)
    private val sub = Color(0xFF5B6478)
    private val chip = Color(0xFFEEF2FB)
    private val grad = Brush.horizontalGradient(listOf(Color(0xFF0047AB), Color(0xFF2F6BFF), Color(0xFF22C5F0)))

    @Composable
    private fun Card(w: Dp, h: Dp, content: @Composable () -> Unit) =
        Box(Modifier.size(w, h).clip(RoundedCornerShape(24.dp)).background(Color.White).padding(14.dp)) { content() }

    @Composable
    private fun ChipBox(text: String, primary: Boolean, modifier: Modifier) =
        Box(modifier.height(40.dp).clip(RoundedCornerShape(14.dp)).then(if (primary) Modifier.background(grad) else Modifier.background(chip)),
            contentAlignment = Alignment.Center) {
            Text(text, color = if (primary) Color.White else ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }

    private var lang = "en"
    private fun t(en: String, bn: String) = if (lang == "bn") bn else en
    private fun save(name: String) = compose.onRoot().captureRoboImage(
        "build/outputs/widget_previews/widget_preview_$name" + (if (lang == "bn") "_bn" else "") + ".png")

    @Test fun quickBn() { lang = "bn"; quick() }
    @Test fun statusBn() { lang = "bn"; status() }
    @Test fun todayBn() { lang = "bn"; today() }

    @Test fun quick() {
        compose.setContent {
            Card(250.dp, 130.dp) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bedtime, null, tint = Color(0xFF1D5BD6), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(t("Quick Focus", "কুইক ফোকাস"), color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(t("Tap a time to go quiet", "সময় বেছে চাপ দিন"), color = sub, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(t("30m", "৩০ মি."), t("1h", "১ ঘণ্টা"), t("2h", "২ ঘণ্টা"), "∞").forEachIndexed { i, t -> ChipBox(t, i == 0, Modifier.weight(1f)) }
                    }
                }
            }
        }
        save("quick")
    }

    @Test fun status() {
        val zone = ZoneId.systemDefault()
        val day = LocalDate.now(zone).atStartOfDay(zone).toInstant()
        val ws = listOf(
            QuietWindow(day, day.plusSeconds(6 * 3600 + 1800), FocusMode.PRIORITY, QuietSource.SCHEDULE, ""),
            QuietWindow(day.plusSeconds(9 * 3600), day.plusSeconds(17 * 3600), FocusMode.ALARMS, QuietSource.SCHEDULE, ""),
            QuietWindow(day.plusSeconds(23 * 3600), day.plusSeconds(24 * 3600), FocusMode.PRIORITY, QuietSource.SCHEDULE, ""),
            QuietWindow(day.plusSeconds(13 * 3600 + 1800), day.plusSeconds(13 * 3600 + 3000), FocusMode.PRIORITY, QuietSource.PRAYER, ""),
            QuietWindow(day.plusSeconds(18 * 3600), day.plusSeconds(18 * 3600 + 1200), FocusMode.PRIORITY, QuietSource.PRAYER, ""),
        )
        val bmp = DialRenderer.render(ws, day.plusSeconds(10 * 3600 + 1200), 300, dark = false, on = true).asImageBitmap()
        compose.setContent {
            Card(250.dp, 130.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                        Image(bmp, null, Modifier.size(100.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Bedtime, null, tint = Color(0xFF1D5BD6), modifier = Modifier.size(20.dp))
                            Text(t("On", "চালু"), color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(t("Quiet now", "এখন সাইলেন্ট"), color = Color(0xFF1D5BD6), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(t("Work", "অফিস"), color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(t("Until 5:00 PM", "বিকেল ৫:০০ পর্যন্ত"), color = sub, fontSize = 12.sp)
                    }
                }
            }
        }
        save("status")
    }

    @Test fun today() {
        compose.setContent {
            Card(250.dp, 130.dp) {
                Column {
                    Row(Modifier.fillMaxWidth()) {
                        Text(t("Up next", "এরপর যা আছে"), color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(t("Off", "বন্ধ"), color = Color(0xFF1D5BD6), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(8.dp))
                    listOf(t("Asr", "আসর") to t("3:45 PM - 4:05 PM", "বিকেল ৩:৪৫ - বিকেল ৪:০৫"), t("Study", "পড়াশোনা") to t("7:30 PM - 9:00 PM", "সন্ধ্যা ৭:৩০ - রাত ৯:০০")).forEach { (t, s) ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(4.dp).height(28.dp).clip(RoundedCornerShape(2.dp)).background(grad))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(t, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(s, color = sub, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        save("today")
    }
}
