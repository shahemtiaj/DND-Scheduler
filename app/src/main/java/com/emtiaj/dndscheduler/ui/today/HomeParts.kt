package com.emtiaj.dndscheduler.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.HealthItem
import com.emtiaj.dndscheduler.ui.Permissions
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.pressScale
import com.emtiaj.dndscheduler.ui.reliability.brandName
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.Brand
import com.emtiaj.dndscheduler.ui.util.OemSettings
import com.emtiaj.dndscheduler.ui.util.TimeFormat

/** The one thing on the home screen that needs fixing, most serious first. */
enum class Attention { EXACT, MODE_OFF, BACKGROUND, LATE, SETUP }

/**
 * Silence that started or ended more than a minute late at least twice in the last 7 days,
 * after the card was last put away. The card then names what to fix on this phone.
 */
fun lateCount(log: List<com.emtiaj.dndscheduler.model.ReliabilityEvent>, dismissedAt: Long, now: Long = System.currentTimeMillis()): Int {
    val since = maxOf(now - 7 * 86_400_000L, dismissedAt)
    return log.count {
        it.ranAt >= since && it.type in com.emtiaj.dndscheduler.model.ReliabilityEvent.TIMED &&
            it.delaySeconds > com.emtiaj.dndscheduler.model.ReliabilityEvent.LATE_SECONDS
    }
}

fun attentionFor(
    perms: Permissions, health: List<HealthItem>, setupDismissedAt: Long, now: Long = System.currentTimeMillis(),
    lateTimes: Int = 0,
): Attention? {
    if (!perms.dnd) return null // the status card asks for access itself
    fun bad(id: String) = health.any { it.id == id && !it.ok }
    return when {
        bad(HealthItem.EXACT_ALARMS) -> Attention.EXACT
        bad(HealthItem.MODES) -> Attention.MODE_OFF
        bad(HealthItem.BACKGROUND) -> Attention.BACKGROUND
        lateTimes >= 2 -> Attention.LATE
        OemSettings.brand() != OemSettings.Brand.OTHER &&
            (bad(HealthItem.BATTERY) || bad(HealthItem.AUTOSTART) || bad(HealthItem.RECENTS_LOCK)) &&
            now - setupDismissedAt > 14 * 86_400_000L -> Attention.SETUP
        else -> null
    }
}

@Composable
fun AttentionCard(kind: Attention, modeLabel: String, onFix: () -> Unit, onLater: () -> Unit) {
    val ext = AppTheme.ext
    val serious = kind != Attention.SETUP && kind != Attention.LATE
    val tint = if (serious) ext.danger else MaterialTheme.colorScheme.primary
    val (icon, title, text, action) = when (kind) {
        Attention.EXACT -> Quad(Icons.Rounded.Alarm, stringResource(R.string.att_exact_title), stringResource(R.string.att_exact_text), stringResource(R.string.allow))
        Attention.MODE_OFF -> Quad(Icons.Rounded.WarningAmber, stringResource(R.string.att_mode_title, modeLabel), stringResource(R.string.att_mode_text), stringResource(R.string.open_settings))
        Attention.BACKGROUND -> Quad(Icons.Rounded.BatteryAlert, stringResource(R.string.att_bg_title), stringResource(R.string.att_bg_text), stringResource(R.string.fix))
        Attention.LATE -> Quad(Icons.Rounded.Schedule, stringResource(R.string.att_late_title),
            if (OemSettings.brand() != OemSettings.Brand.OTHER) stringResource(R.string.att_late_text_brand, brandName()) else stringResource(R.string.att_late_text),
            stringResource(R.string.att_late_action))
        Attention.SETUP -> Quad(Icons.Rounded.HealthAndSafety, stringResource(R.string.att_setup_title), stringResource(R.string.att_setup_text, brandName()), stringResource(R.string.att_setup_action))
    }
    GroupedCard(Modifier.padding(top = 8.dp).testTag("attention-${kind.name.lowercase()}")) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(if (serious) ext.danger else ext.accentFill)
                            .clickable(role = Role.Button, onClick = onFix).testTag("attention-fix")
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { Text(action, color = Color.White, style = MaterialTheme.typography.labelLarge) }
                    if (!serious) {
                        Text(
                            stringResource(R.string.later), style = MaterialTheme.typography.labelLarge, color = ext.textSecondary,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onLater)
                                .testTag("attention-later").padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 4.2: a friendly offer on the home screen (new time zone, a schedule worth making). */
@Composable
fun SuggestCard(
    icon: ImageVector, tint: Color, title: String, text: String, action: String, tag: String,
    onAction: () -> Unit, onLater: () -> Unit, laterLabel: String = stringResource(R.string.later),
) {
    val ext = AppTheme.ext
    GroupedCard(Modifier.padding(top = 8.dp).testTag(tag)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(tint)
                            .clickable(role = Role.Button, onClick = onAction).testTag("$tag-yes")
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { Text(action, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                    Text(
                        laterLabel, style = MaterialTheme.typography.labelLarge, color = ext.textSecondary, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onLater)
                            .testTag("$tag-no").padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private data class Quad(val icon: ImageVector, val title: String, val text: String, val action: String)

/**
 * Quick Focus in one tap: the big button starts the usual length straight away,
 * "More" opens every other way to go quiet.
 */
@Composable
fun QuickFocusCard(minutes: Int, modifier: Modifier = Modifier, onStart: () -> Unit, onMore: () -> Unit) {
    val ctx = LocalContext.current
    val ext = AppTheme.ext
    GroupedCard(modifier) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Brand.Azure.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Timer, null, tint = Brand.Azure, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.quick_focus), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.quick_card_sub), style = MaterialTheme.typography.labelSmall, color = ext.textSecondary, maxLines = 2)
            }
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val i = remember { MutableInteractionSource() }
            Box(
                Modifier.weight(1.6f).pressScale(i).height(48.dp).clip(RoundedCornerShape(14.dp)).background(ext.accentFill)
                    .clickable(interactionSource = i, indication = null, role = Role.Button, onClick = onStart)
                    .testTag(TodayTags.QUICK_START),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.quick_start_cta, TimeFormat.duration(ctx, minutes)), color = Color.White, style = MaterialTheme.typography.labelLarge) }
            val j = remember { MutableInteractionSource() }
            Row(
                Modifier.weight(1f).pressScale(j).height(48.dp).clip(RoundedCornerShape(14.dp)).background(ext.groupedBackground)
                    .clickable(interactionSource = j, indication = null, role = Role.Button, onClick = onMore)
                    .testTag(TodayTags.QUICK_MORE),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.quick_options), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Every way to go quiet now: lengths, custom, focus timer, until the alarm, vacation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickStartSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = state,
        containerColor = AppTheme.ext.groupedBackground,
        modifier = Modifier.testTag("quick-sheet"),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.quick_sheet_title), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            )
            content()
        }
    }
}
