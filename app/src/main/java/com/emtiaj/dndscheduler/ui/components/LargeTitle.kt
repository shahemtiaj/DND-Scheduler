package com.emtiaj.dndscheduler.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emtiaj.dndscheduler.ui.theme.AppTheme

/**
 * iOS-style screen: a large bold title that scrolls away, and a slim bar with
 * the same title that fades in once you scroll.
 */
@Composable
fun LargeTitleList(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backLabel: String? = null,
    contentPadding: PaddingValues = PaddingValues(),
    state: LazyListState = rememberLazyListState(),
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val collapsed by remember { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 90 } }
    val barAlpha by animateFloatAsState(if (collapsed) 1f else 0f, label = "bar")
    val status = WindowInsets.statusBars.asPaddingValues()
    Box(modifier.fillMaxSize().background(AppTheme.ext.groupedBackground)) {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize().testTag("screen-list"),
            contentPadding = PaddingValues(
                top = status.calculateTopPadding() + if (onBack != null) 48.dp else 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item(key = "large-title") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        if (subtitle != null) {
                            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = AppTheme.ext.textSecondary)
                        }
                        FitText(title, MaterialTheme.typography.displaySmall.copy(color = MaterialTheme.colorScheme.onBackground))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            }
            content()
        }
        // slim bar
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier.fillMaxWidth()
                    .background(AppTheme.ext.groupedBackground.copy(alpha = if (onBack != null) 0.96f.coerceAtLeast(barAlpha) else barAlpha * 0.96f))
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(48.dp),
            ) {
                if (onBack != null) {
                    Row(
                        Modifier.align(Alignment.CenterStart).padding(start = 8.dp).clip(CircleShape).clickable(onClick = onBack)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        if (backLabel != null) Text(backLabel, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(
                    title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.align(Alignment.Center).alpha(barAlpha), maxLines = 1,
                )
            }
            HorizontalDivider(Modifier.alpha(barAlpha), thickness = 0.5.dp, color = AppTheme.ext.separator)
        }
    }
}

/** Round tonal icon button used in title rows ("+", "…"). */
@Composable
fun CircleIconButton(icon: ImageVector, contentDescription: String?, onClick: () -> Unit, filled: Boolean = false, tag: String? = null) {
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .background(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun VSpace(h: Int) = Spacer(Modifier.height(h.dp))

/**
 * One line that never wraps; if it is too wide for the space (a long title, very large
 * system font) it shrinks a little instead of breaking a word.
 */
@Composable
fun FitText(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, minSize: androidx.compose.ui.unit.TextUnit = 18.sp) {
    androidx.compose.foundation.text.BasicText(
        text, modifier, style = style, maxLines = 1, softWrap = false,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = minSize, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
}
