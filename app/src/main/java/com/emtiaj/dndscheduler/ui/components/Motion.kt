package com.emtiaj.dndscheduler.ui.components

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.draw.drawBehind
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import kotlinx.coroutines.delay
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin

/**
 * The app's motion: small, quick and never in the way.
 * Everything here turns itself off when the phone's "Remove animations" setting is on.
 */
object Motion {
    /** Tests render still frames, so motion is off there too. */
    private val isTest = Build.FINGERPRINT == "robolectric"

    /** Keys of the parts that already slid in, so scrolling back doesn't replay it. */
    internal val seen = mutableSetOf<String>()

    fun enabled(context: android.content.Context): Boolean {
        if (isTest) return false
        val scale = runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
        return scale > 0f
    }
}

@Composable
fun rememberMotion(): Boolean {
    val ctx = LocalContext.current
    return remember { Motion.enabled(ctx) }
}

/** Fades and lifts a part of the screen in, once per app start, a little after the one above it. */
fun Modifier.enterOnce(key: String, order: Int): Modifier = composed {
    val motion = rememberMotion()
    val first = motion && key !in Motion.seen
    val p = remember { Animatable(if (first) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (first) {
            Motion.seen += key
            delay(order.coerceAtMost(6) * 45L)
            p.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 18f * density
    }
}

/** A slow light moving behind a card while the phone is quiet: the card feels awake. */
fun Modifier.aurora(active: Boolean, tint: Color, strength: Float = 0.32f): Modifier = composed {
    if (!active || !rememberMotion()) return@composed this
    val t by rememberInfiniteTransition(label = "aurora").animateFloat(
        0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "aurora-t",
    )
    drawBehind {
        val c = Offset(size.width * (0.62f + 0.28f * cos(t)), size.height * (0.45f + 0.35f * sin(t * 2)))
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = strength), Color.Transparent), c, size.minDimension * 0.9f), size.minDimension * 0.9f, c)
        val c2 = Offset(size.width * (0.25f + 0.2f * sin(t)), size.height * (0.8f + 0.15f * cos(t)))
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = strength * 0.56f), Color.Transparent), c2, size.minDimension * 0.7f), size.minDimension * 0.7f, c2)
    }
}

/** 0→1→0 every [periodMs]; stays at 0 without motion. Used for the "now" dot's glow. */
@Composable
fun rememberPulse(periodMs: Int = 1_800): Float {
    if (!rememberMotion()) return 0f
    val v by rememberInfiniteTransition(label = "pulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "pulse-v",
    )
    return v
}

/** Time left that ticks every second: "44:58", or "1:23:45" past an hour. */
@Composable
fun rememberSecondsLeft(until: Instant?): String? {
    val ctx = LocalContext.current
    val motion = rememberMotion()
    val now by produceState(Instant.now(), until, motion) {
        while (motion && until != null) {
            delay(1_000 - System.currentTimeMillis() % 1_000)
            value = Instant.now()
        }
    }
    until ?: return null
    val s = ((until.toEpochMilli() - now.toEpochMilli()) / 1000).coerceAtLeast(0)
    val text = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    return TimeFormat.digits(ctx, text)
}

/** Text whose changed characters roll up into place, like a clock. */
@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    if (!rememberMotion()) { Text(text, style = style, color = color, modifier = modifier); return }
    Row(modifier) {
        text.forEachIndexed { i, ch ->
            AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))) togetherWith
                        (slideOutVertically(tween(260)) { -it / 2 } + fadeOut(tween(160)))
                },
                label = "roll-$i",
            ) { c -> Text(c.toString(), style = style, color = color) }
        }
    }
}

/** 0→1 once when something first shows (charts growing, rings filling); 1 straight away without motion. */
@Composable
fun rememberGrow(durationMs: Int = 900, delayMs: Long = 120): Float {
    val motion = rememberMotion()
    val p = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (motion) { delay(delayMs); p.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing)) }
    }
    return p.value
}

/** Item [i] of [n]'s share of a staggered [grow]: each starts a little after the one before. */
fun stagger(grow: Float, i: Int, n: Int, overlap: Float = 3f): Float =
    ((grow * (n + overlap) - i) / overlap).coerceIn(0f, 1f)

/**
 * A few stars that twinkle on the night-blue card while the phone is quiet.
 * Positions are fixed, so it looks like the same sky every time.
 */
fun Modifier.starfield(active: Boolean): Modifier = composed {
    if (!active || !rememberMotion()) return@composed this
    val t by rememberInfiniteTransition(label = "stars").animateFloat(
        0f, 1f, infiniteRepeatable(tween(6_000, easing = LinearEasing)), label = "stars-t",
    )
    drawBehind {
        Stars.forEach { (x, y, r, phase) ->
            val tw = (sin((t + phase) * 2 * Math.PI).toFloat() + 1f) / 2f
            drawCircle(Color.White.copy(alpha = 0.15f + 0.55f * tw), r * density * (0.7f + 0.3f * tw), Offset(size.width * x, size.height * y))
        }
    }
}

private val Stars = listOf(
    floatArrayOf(0.48f, 0.12f, 1.2f, 0.0f), floatArrayOf(0.63f, 0.08f, 0.9f, 0.3f), floatArrayOf(0.82f, 0.16f, 1.4f, 0.6f),
    floatArrayOf(0.93f, 0.34f, 0.8f, 0.15f), floatArrayOf(0.72f, 0.28f, 1.0f, 0.8f), floatArrayOf(0.56f, 0.40f, 0.7f, 0.45f),
    floatArrayOf(0.88f, 0.58f, 1.1f, 0.9f), floatArrayOf(0.97f, 0.12f, 0.9f, 0.7f), floatArrayOf(0.40f, 0.05f, 0.8f, 0.25f),
    floatArrayOf(0.77f, 0.50f, 0.6f, 0.55f),
).map { Quad(it[0], it[1], it[2], it[3]) }

private data class Quad(val x: Float, val y: Float, val r: Float, val phase: Float)

/** The moon drifts up and down a little, like it is floating. */
@Composable
fun rememberFloat(active: Boolean): Float {
    if (!active || !rememberMotion()) return 0f
    val v by rememberInfiniteTransition(label = "float").animateFloat(
        -1f, 1f, infiniteRepeatable(tween(2_800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "float-v",
    )
    return v
}

/** A light tick under the finger when something starts or stops. Follows the app's Haptics switch. */
object Haptics {
    fun confirm(h: androidx.compose.ui.hapticfeedback.HapticFeedback) =
        h.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)

    fun tick(h: androidx.compose.ui.hapticfeedback.HapticFeedback) =
        h.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick)
}

@Composable
fun rememberHapticView(): androidx.compose.ui.hapticfeedback.HapticFeedback = androidx.compose.ui.platform.LocalHapticFeedback.current
