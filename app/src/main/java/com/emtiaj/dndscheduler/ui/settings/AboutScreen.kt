package com.emtiaj.dndscheduler.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.theme.Brand
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emtiaj.dndscheduler.BuildConfig
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.SystemIntents
import com.emtiaj.dndscheduler.ui.util.TimeFormat

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    LargeTitleList(title = stringResource(R.string.about_developer), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        item { DeveloperCard() }
        item {
            SectionHeader(stringResource(R.string.note_title))
            GroupedCard {
                Column(Modifier.padding(18.dp)) {
                    Text(stringResource(R.string.dev_note_v4), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.dev_signoff), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            SectionHeader(stringResource(R.string.story_title))
            GroupedCard { StoryTimeline() }
        }
        item {
            SectionHeader(stringResource(R.string.next_title))
            GroupedCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(R.string.next_1, R.string.next_2, R.string.next_3).forEach { id ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)))
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(id), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        item {
            SectionHeader(stringResource(R.string.thanks_title))
            GroupedCard {
                Text(stringResource(R.string.thanks_text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(18.dp))
            }
        }
        item {
            SectionHeader(stringResource(R.string.say_hello))
            GroupedCard {
                ListRow(stringResource(R.string.rate_app), subtitle = stringResource(R.string.rate_app_sub),
                    leading = { IconTile(Icons.Rounded.Star, Color(0xFFE08A00)) }, chevron = true, onClick = { SystemIntents.playStore(ctx) })
                RowDivider()
                ListRow(stringResource(R.string.send_feedback), subtitle = stringResource(R.string.feedback_sub),
                    leading = { IconTile(Icons.Rounded.Mail, Color(0xFF2F6BFF)) }, chevron = true,
                    onClick = { SystemIntents.email(ctx, "shahemtiajahmed@gmail.com", "DND Scheduler " + BuildConfig.VERSION_NAME) })
                RowDivider()
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                ListRow(stringResource(R.string.report_problem), subtitle = stringResource(R.string.report_problem_sub),
                    leading = { IconTile(Icons.Rounded.BugReport, Color(0xFFE5484D)) }, chevron = true,
                    onClick = {
                        scope.launch {
                            val text = com.emtiaj.dndscheduler.engine.ReliabilityLog.report(
                                ctx, com.emtiaj.dndscheduler.engine.ReliabilityLog(ctx).recent(),
                                com.emtiaj.dndscheduler.engine.Health.check(ctx),
                            )
                            SystemIntents.emailWithBody(ctx, "shahemtiajahmed@gmail.com", "DND Scheduler " + BuildConfig.VERSION_NAME + " problem", text)
                        }
                    },
                    modifier = Modifier.testTag("report-problem"))
                RowDivider()
                // 5.0: volunteers translate the app.
                ListRow(stringResource(R.string.help_translate), subtitle = stringResource(R.string.help_translate_sub),
                    leading = { IconTile(Icons.Rounded.Translate, Color(0xFF0EA5E9)) }, chevron = true,
                    onClick = { SystemIntents.url(ctx, "https://github.com/shahemtiaj/DND-Scheduler/blob/main/TRANSLATING.md") },
                    modifier = Modifier.testTag("help-translate"))
                RowDivider()
                ListRow(stringResource(R.string.more_apps), subtitle = stringResource(R.string.more_apps_sub),
                    leading = { IconTile(Icons.Rounded.Apps, Color(0xFF8E4EC6)) }, chevron = true,
                    onClick = { SystemIntents.playDeveloper(ctx) })
            }
            SectionFooter(TimeFormat.digits(ctx, stringResource(R.string.version_footer_v3, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)) + "\n" + stringResource(R.string.credits))
        }
    }
}

/**
 * The photo inside the app's Moon Dial ring. The ring turns slowly (one lap a minute),
 * a soft glow breathes behind it and a small light runs at the head of the night arc.
 * With animations turned off in Android settings everything simply stands still.
 */
@Composable
private fun PhotoDial() {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "dial")
    val turn by t.animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable<Float>(androidx.compose.animation.core.tween<Float>(60_000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "turn",
    )
    val breath by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable<Float>(
            androidx.compose.animation.core.tween<Float>(2_800, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "breath",
    )
    Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
        // Glow behind the photo.
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                Brush.radialGradient(
                    listOf(Brand.Azure.copy(alpha = 0.30f + 0.18f * breath), Color.Transparent),
                    center = center, radius = size.minDimension / 2,
                ),
            )
        }
        Canvas(Modifier.fillMaxSize().padding(6.dp).graphicsLayer { rotationZ = turn }) {
            val sw = 4.dp.toPx()
            val inset = sw / 2
            val arc = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw)
            val o = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, o, arc, style = Stroke(sw))
            // The same arcs as the app icon: a night block and three short prayer marks.
            drawArc(Brush.sweepGradient(listOf(Brand.Cyan, Brand.Azure, Brand.Cyan)), 200f, 120f, false, o, arc, style = Stroke(sw, cap = StrokeCap.Round))
            listOf(20f, 70f, 115f).forEach { a ->
                drawArc(Color(0xFF34D399), a, 9f, false, o, arc, style = Stroke(sw, cap = StrokeCap.Round))
            }
            // The running light at the head of the night arc.
            val r = (size.minDimension - sw) / 2
            val head = Math.toRadians(320.0)
            val hx = center.x + r * kotlin.math.cos(head).toFloat()
            val hy = center.y + r * kotlin.math.sin(head).toFloat()
            drawCircle(Brand.Cyan.copy(alpha = 0.35f * (0.6f + 0.4f * breath)), sw * 2.4f, androidx.compose.ui.geometry.Offset(hx, hy))
            drawCircle(Color.White, sw * 0.9f, androidx.compose.ui.geometry.Offset(hx, hy))
        }
        // Hour ticks stay still so the ring reads as a dial turning around a clock face.
        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
            val sw = 4.dp.toPx()
            for (i in 0 until 24) {
                val ang = Math.toRadians(i * 15.0)
                val r1 = size.minDimension / 2 - sw * 2.4f
                val r2 = r1 - if (i % 6 == 0) 6.dp.toPx() else 3.dp.toPx()
                val c = center
                drawLine(Color.White.copy(alpha = if (i % 6 == 0) 0.5f else 0.2f),
                    androidx.compose.ui.geometry.Offset(c.x + r1 * kotlin.math.cos(ang).toFloat(), c.y + r1 * kotlin.math.sin(ang).toFloat()),
                    androidx.compose.ui.geometry.Offset(c.x + r2 * kotlin.math.cos(ang).toFloat(), c.y + r2 * kotlin.math.sin(ang).toFloat()),
                    strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        Image(
            painterResource(R.drawable.shah_emtiaj), stringResource(R.string.dev_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(116.dp).clip(CircleShape),
        )
    }
}

/** Photo in the app's own Moon Dial ring, name, a live clock for Habiganj and links. */
@Composable
private fun DeveloperCard() {
    val ctx = LocalContext.current
    val now by produceState(java.time.Instant.now()) {
        while (true) { kotlinx.coroutines.delay(30_000); value = java.time.Instant.now() }
    }
    val home = java.time.ZoneId.of("Asia/Dhaka")
    val homeTime = TimeFormat.time(ctx, now.atZone(home).toLocalTime())
    val asleep = now.atZone(home).hour.let { it < 7 || it >= 23 }
    Box(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(AppTheme.ext.heroOn).padding(vertical = 26.dp, horizontal = 20.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            PhotoDial()
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.dev_name), style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(stringResource(R.string.dev_role_v3), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f))
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (asleep) Color(0xFF8DB6FF) else Color(0xFF34D399)))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(if (asleep) R.string.dev_clock_night else R.string.dev_clock_day, homeTime),
                    style = MaterialTheme.typography.labelMedium, color = Color.White,
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SocialButton(painterResource(R.drawable.ic_web), "shahemtiaj.com") { SystemIntents.url(ctx, "https://shahemtiaj.com") }
                SocialButton(painterResource(R.drawable.ic_github), "GitHub") { SystemIntents.url(ctx, "https://github.com/shahemtiaj") }
                SocialButton(painterResource(R.drawable.ic_facebook), "Facebook") { SystemIntents.url(ctx, "https://facebook.com/shahemtiaj") }
                SocialButton(painterResource(R.drawable.ic_x), "X") { SystemIntents.url(ctx, "https://x.com/shahemtiaj") }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.fact_no_ads, R.string.fact_no_tracking, R.string.fact_offline).forEach {
                    Text(stringResource(it), style = MaterialTheme.typography.labelSmall, color = Brand.Cyan,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Brand.Cyan.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun SocialButton(icon: androidx.compose.ui.graphics.painter.Painter, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
}

/** Every version so far, as a small vertical timeline; the newest is marked as this one. */
@Composable
private fun StoryTimeline() {
    val ctx = LocalContext.current
    val steps = listOf(
        Triple("1.0", R.string.story_v1_title, R.string.story_v1_text),
        Triple("2.0", R.string.story_v2_title, R.string.story_v2_text),
        Triple("3.0", R.string.story_v3_title, R.string.story_v3_text),
        Triple("4.0", R.string.story_v4_title, R.string.story_v4_text),
        Triple("4.1", R.string.story_v41_title, R.string.story_v41_text),
        Triple("4.2", R.string.story_v42_title, R.string.story_v42_text),
        Triple("5.0", R.string.story_v50_title, R.string.story_v50_text),
    )
    Column(Modifier.padding(vertical = 8.dp)) {
        steps.forEachIndexed { i, (v, title, text) ->
            val current = i == steps.lastIndex
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).padding(horizontal = 16.dp)) {
                Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(2.dp).height(10.dp).background(if (i == 0) Color.Transparent else AppTheme.ext.separator))
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp))
                            .background(if (current) AppTheme.ext.accentFill else AppTheme.ext.groupedBackground)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(TimeFormat.digits(ctx, v), style = MaterialTheme.typography.labelMedium,
                            color = if (current) Color.White else AppTheme.ext.textSecondary, fontWeight = FontWeight.Bold)
                    }
                    Box(Modifier.width(2.dp).weight(1f).background(if (current) Color.Transparent else AppTheme.ext.separator))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(top = 10.dp, bottom = 14.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                }
            }
        }
    }
}

const val PRIVACY_URL = "https://dndscheduler.blogspot.com/p/privacy-policy.html"

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    LargeTitleList(title = stringResource(R.string.privacy_policy), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        item {
            GroupedCard(Modifier.padding(top = 8.dp)) {
                Column(Modifier.padding(20.dp)) {
                    listOf(
                        R.string.pp_h1 to R.string.pp_b1,
                        R.string.pp_h2 to R.string.pp_b2,
                        R.string.pp_h3 to R.string.pp_b3,
                        R.string.pp_h4 to R.string.pp_b4,
                        R.string.pp_h6 to R.string.pp_b6,
                        R.string.pp_h7 to R.string.pp_b7,
                        R.string.pp_h5 to R.string.pp_b5,
                    ).forEach { (h, b) ->
                        Text(stringResource(h), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(b), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
                        Spacer(Modifier.height(16.dp))
                    }
                    Text(stringResource(R.string.pp_updated), style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textTertiary)
                    Spacer(Modifier.height(12.dp))
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    Text(
                        stringResource(R.string.pp_full_online), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(PRIVACY_URL)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }.padding(vertical = 6.dp).testTag("privacy-online"),
                    )
                }
            }
        }
    }
}
