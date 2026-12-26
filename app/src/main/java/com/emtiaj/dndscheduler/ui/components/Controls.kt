package com.emtiaj.dndscheduler.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** iOS-style segmented control with a sliding thumb. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (AppTheme.ext.isDark) Color(0xFF1A2442) else Color(0xFFE8ECF4))
            .padding(3.dp)
    ) {
        val segW = maxWidth / options.size
        val x by animateDpAsState(segW * selected, spring(dampingRatio = 0.8f, stiffness = 500f), label = "seg")
        Box(
            Modifier.offset(x = x).width(segW).fillMaxHeight()
                .shadow(2.dp, RoundedCornerShape(9.dp))
                .clip(RoundedCornerShape(9.dp))
                .background(if (AppTheme.ext.isDark) Color(0xFF34405F) else Color.White)
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                    ) {
                        if (i != selected) { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(i) }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, maxLines = 1,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** A row of seven round day toggles. */
@Composable
fun <T> DayPicker(
    days: List<T>,
    label: (T) -> String,
    isSelected: (T) -> Boolean,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { d ->
            val sel = isSelected(d)
            val bg by animateColorAsState(if (sel) MaterialTheme.colorScheme.primary else AppTheme.ext.groupedBackground, label = "day")
            val fg by animateColorAsState(if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, label = "dayfg")
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(bg)
                    .clickable { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onToggle(d) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label(d), color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * iOS-style wheel. Items snap to the centre band; neighbours fade and shrink.
 * [cyclic] lets hours and minutes loop around.
 */
@Composable
fun WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    cyclic: Boolean = true,
    itemHeight: Dp = 40.dp,
    visible: Int = 5,
    width: Dp = 64.dp,
    tag: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    val count = if (cyclic) items.size * 400 else items.size
    val base = if (cyclic) items.size * 200 else 0
    val state = rememberLazyListState(initialFirstVisibleItemIndex = base + selectedIndex)
    val latestSelected = remember { androidx.compose.runtime.mutableIntStateOf(selectedIndex) }
    val fling = rememberSnapFlingBehavior(state)
    val itemPx = with(LocalDensity.current) { itemHeight.toPx() }
    val centre by remember {
        derivedStateOf { state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0 }
    }
    // The callback changes on every recomposition (it closes over the other wheels' values),
    // so always call the latest one. v2 kept the first one, which made the minute wheel
    // jump back after turning the hour wheel.
    val latestOnSelected by rememberUpdatedState(onSelected)
    LaunchedEffect(state) {
        snapshotFlow { centre }.distinctUntilChanged().collect { haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress to centre }.collect { (scrolling, c) ->
            if (!scrolling) {
                val idx = c.mod(items.size)
                if (idx != latestSelected.intValue) latestOnSelected(idx)
            }
        }
    }
    // Follow changes made from outside (for example picking a template while the wheel is open).
    LaunchedEffect(selectedIndex, items.size) {
        latestSelected.intValue = selectedIndex
        if (!state.isScrollInProgress && centre.mod(items.size) != selectedIndex) {
            val target = if (cyclic) centre - centre.mod(items.size) + selectedIndex else selectedIndex
            state.scrollToItem(target.coerceIn(0, count - 1))
        }
    }
    LazyColumn(
        state = state,
        flingBehavior = fling,
        modifier = modifier.width(width).height(itemHeight * visible).then(if (tag != null) Modifier.testTag(tag) else Modifier),
        contentPadding = PaddingValues(vertical = itemHeight * (visible / 2)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(count) { i ->
            val label = items[i.mod(items.size)]
            Box(
                Modifier.height(itemHeight).fillMaxWidth().graphicsLayer {
                    val pos = state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset / itemPx
                    val d = abs(i - pos).coerceAtMost(3f)
                    alpha = 1f - d * 0.28f
                    val s = 1f - d * 0.08f
                    scaleX = s; scaleY = s
                    rotationX = (i - pos).coerceIn(-3f, 3f) * -14f
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 22.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** Hour + minute (+ AM/PM) wheels over a highlighted centre band. */
@Composable
fun WheelTimePicker(
    hour: Int,
    minute: Int,
    is24h: Boolean,
    amPm: Pair<String, String>,
    digits: (String) -> String,
    onChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemH = 40.dp
    Box(modifier.fillMaxWidth().height(itemH * 5), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(itemH)
                .clip(RoundedCornerShape(10.dp))
                .background(if (AppTheme.ext.isDark) Color(0xFF1A2442) else Color(0xFFEEF1F7))
        )
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (is24h) {
                WheelPicker((0..23).map { digits("%02d".format(it)) }, hour, { onChange(it, minute) }, tag = "wheel-hour")
            } else {
                val h12 = if (hour % 12 == 0) 12 else hour % 12
                WheelPicker((1..12).map { digits(it.toString()) }, h12 - 1, { idx ->
                    val newH12 = idx + 1
                    val pm = hour >= 12
                    onChange((newH12 % 12) + if (pm) 12 else 0, minute)
                }, tag = "wheel-hour")
            }
            Text(":", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            WheelPicker((0..59).map { digits("%02d".format(it)) }, minute, { onChange(hour, it) }, tag = "wheel-minute")
            if (!is24h) {
                WheelPicker(listOf(amPm.first, amPm.second), if (hour >= 12) 1 else 0, { idx ->
                    val base = hour % 12
                    onChange(base + if (idx == 1) 12 else 0, minute)
                }, cyclic = false, width = 72.dp, tag = "wheel-ampm")
            }
        }
    }
}

data class DialArc(val startFraction: Float, val endFraction: Float, val color: Color? = null)

/**
 * The 24-hour dial: a soft track, quiet periods as brand-gradient arcs,
 * three-hour ticks and a dot for "now". Midnight sits at the top.
 */
@Composable
fun FocusDial(
    arcs: List<DialArc>,
    nowFraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 150.dp,
    stroke: Dp = 14.dp,
    onDark: Boolean = false,
    content: @Composable () -> Unit = {},
) {
    val trackColor = when {
        onDark -> Color.White.copy(alpha = 0.14f)
        AppTheme.ext.isDark -> Color(0xFF1E2A4A)
        else -> Color(0xFFE6ECF7)
    }
    val tickColor = when {
        onDark -> Color.White.copy(alpha = 0.35f)
        AppTheme.ext.isDark -> Color(0xFF3A4A72)
        else -> Color(0xFFC3CDE0)
    }
    val dotColor = if (onDark || AppTheme.ext.isDark) Color.White else Brand.Navy
    // The arcs draw themselves in when the dial first shows, and the "now" dot breathes.
    val motion = rememberMotion()
    val reveal = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (motion) 0f else 1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        reveal.animateTo(1f, androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val pulse = rememberPulse(if (onDark) 1_600 else 2_400)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val inset = sw / 2 + 4.dp.toPx()
            val d = min(this.size.width, this.size.height) - inset * 2
            val tl = Offset(inset, inset)
            val sz = Size(d, d)
            drawArc(trackColor, 0f, 360f, false, tl, sz, style = Stroke(sw))
            val c = center
            val r = d / 2
            for (h in 0 until 24 step 3) {
                val a = Math.toRadians(h * 15.0 - 90)
                val r1 = r - sw * 0.95f
                val r2 = r - sw * (if (h % 6 == 0) 1.55f else 1.3f)
                drawLine(tickColor, Offset(c.x + r1 * cos(a).toFloat(), c.y + r1 * sin(a).toFloat()),
                    Offset(c.x + r2 * cos(a).toFloat(), c.y + r2 * sin(a).toFloat()), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
            }
            val brush = Brush.sweepGradient(listOf(Brand.Cobalt, Brand.Azure, Brand.Cyan, Brand.Sky, Brand.Cobalt), c)
            arcs.forEach { a ->
                val start = a.startFraction.coerceIn(0f, 1f) * 360f - 90f
                val sweep = (a.endFraction.coerceIn(0f, 1f) - a.startFraction.coerceIn(0f, 1f)) * 360f * reveal.value
                if (sweep > 0.4f) {
                    if (a.color != null) drawArc(a.color, start, sweep, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                    else drawArc(brush, start, sweep, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                }
            }
            val na = Math.toRadians(nowFraction * 360.0 - 90)
            val p = Offset(c.x + r * cos(na).toFloat(), c.y + r * sin(na).toFloat())
            if (pulse > 0f) drawCircle(Brand.Cyan.copy(alpha = 0.45f * (1f - pulse)), sw * (0.62f + 0.9f * pulse), p)
            drawCircle(Brand.Cyan, sw * 0.62f, p)
            drawCircle(dotColor, sw * 0.36f, p)
        }
        content()
    }
}
