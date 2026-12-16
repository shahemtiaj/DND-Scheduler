package com.emtiaj.dndscheduler.ui.today

import androidx.compose.animation.core.animateRectAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import kotlin.math.roundToInt

/** Where each highlighted thing sits on screen, filled in as it is laid out. */
@Stable
class TutorialTargets {
    val rects = mutableStateMapOf<String, Rect>()
}

fun Modifier.tutorialTarget(targets: TutorialTargets, key: String): Modifier =
    onGloballyPositioned { targets.rects[key] = it.boundsInRoot() }

data class TutorialStep(val key: String, val title: Int, val text: Int)

val TutorialSteps = listOf(
    TutorialStep("hero", R.string.tut1_title, R.string.tut1_text),
    TutorialStep("quick", R.string.tut2_title, R.string.tut2_text),
    TutorialStep("add", R.string.tut3_title, R.string.tut3_text),
    TutorialStep("salah-tab", R.string.tut4_title, R.string.tut4_text),
)

/**
 * A short spotlight tour: the screen dims, one thing stays lit, and a card says
 * what it does. "Skip" ends it at any point; it never comes back by itself.
 */
@Composable
fun TutorialOverlay(step: Int, targets: TutorialTargets, onNext: () -> Unit, onSkip: () -> Unit) {
    val s = TutorialSteps.getOrNull(step) ?: return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val raw = targets.rects[s.key] ?: Rect.Zero
    val density = LocalDensity.current
    val pad = with(density) { 8.dp.toPx() }
    val target by animateRectAsState(Rect(raw.left - pad, raw.top - pad, raw.right + pad, raw.bottom + pad), label = "spot")
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onNext)
            .testTag("tutorial"),
    ) {
        val hPx = with(density) { maxHeight.toPx() }
        Canvas(Modifier.fillMaxSize()) {
            val path = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                if (target.width > 0f) addRoundRect(RoundRect(target, CornerRadius(28.dp.toPx())))
            }
            drawPath(path, Color(0xCC050A18))
        }
        val below = target.center.y < hPx * 0.55f
        val cardY = if (below) target.bottom + with(density) { 14.dp.toPx() } else null
        val cardBottom = if (!below) hPx - target.top + with(density) { 14.dp.toPx() } else null
        Column(
            Modifier
                .then(
                    if (cardY != null) Modifier.offset { IntOffset(0, cardY.roundToInt()) }
                    else Modifier.align(Alignment.BottomStart).offset { IntOffset(0, -(cardBottom ?: 0f).roundToInt()) }
                )
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(AppTheme.ext.card)
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(Brand.Azure), contentAlignment = Alignment.Center) {
                    Text(TimeFormat.number(ctx, step + 1), color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Text(stringResource(s.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    TimeFormat.digits(ctx, "${step + 1}/${TutorialSteps.size}"),
                    style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textTertiary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(s.text), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TutorialSteps.indices.forEach { i ->
                    Box(
                        Modifier.height(6.dp).width(if (i == step) 18.dp else 6.dp).clip(RoundedCornerShape(3.dp))
                            .background(if (i == step) Brand.Azure else AppTheme.ext.separator)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.skip), color = AppTheme.ext.textSecondary, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onSkip)
                        .testTag("tutorial-skip").padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Text(
                    stringResource(if (step == TutorialSteps.lastIndex) R.string.done else R.string.next),
                    color = Color.White, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(AppTheme.ext.accentFill)
                        .clickable(role = Role.Button, onClick = onNext).testTag("tutorial-next")
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}
