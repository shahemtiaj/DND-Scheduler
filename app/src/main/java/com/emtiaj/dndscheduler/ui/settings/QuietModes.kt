package com.emtiaj.dndscheduler.ui.settings

import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.ContactsContract
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.Prefs
import com.emtiaj.dndscheduler.engine.DndController
import com.emtiaj.dndscheduler.engine.ZenModes
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.components.SegmentedControl
import com.emtiaj.dndscheduler.ui.theme.AppTheme

private val Green = Color(0xFF12A150)
private val Blue = Color(0xFF2F6BFF)
private val Violet = Color(0xFF7C5CE0)
private val Teal = Color(0xFF0E9FA0)
private val Orange = Color(0xFFE08A00)
private val Slate = Color(0xFF5B6B84)
private val Indigo = Color(0xFF5B5BD6)

object QuietTags {
    const val CUSTOM = "people-custom"
    const val CALLS = "calls-from"
    const val GRAY = "calm-gray"
}

@Composable
private fun senderLabels() = listOf(stringResource(R.string.senders_anyone), stringResource(R.string.senders_contacts), stringResource(R.string.senders_starred), stringResource(R.string.none))

/**
 * Who can reach you while the app keeps the phone quiet, and how the phone looks.
 *
 * On Android 10+ these belong to the app's own modes, so the phone's general DND
 * settings are left as they are. Android 8-9 have one global setting, edited directly.
 */
@Composable
fun QuietModesScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val modes = remember { ZenModes.inUse(ctx, Prefs.get(ctx)) }
    val hasAccess = DndController(ctx).hasAccess
    val p = s.people

    LargeTitleList(title = stringResource(R.string.quiet_modes_title), onBack = onBack, backLabel = stringResource(R.string.tab_settings)) {
        if (!modes) {
            item { LegacyPeopleSection() }
        } else {
            item {
                SectionFooter(stringResource(R.string.people_intro))
                Spacer(Modifier.height(8.dp))
                GroupedCard {
                    ListRow(
                        title = stringResource(R.string.people_custom), subtitle = stringResource(if (p.custom) R.string.people_custom_on else R.string.people_custom_off),
                        leading = { IconTile(Icons.Rounded.Tune, Indigo) },
                        trailing = { AppSwitch(p.custom, { vm.setPeople(p.copy(custom = it)) }, tag = QuietTags.CUSTOM) },
                    )
                }
                if (!hasAccess) SectionFooter(stringResource(R.string.calls_need_access))
            }
            if (p.custom) {
                item {
                    val labels = senderLabels()
                    SectionHeader(stringResource(R.string.calls))
                    GroupedCard {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.calls_from), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(10.dp))
                            SegmentedControl(labels, p.calls, { vm.setPeople(p.copy(calls = it)) }, modifier = Modifier.testTag(QuietTags.CALLS))
                        }
                        RowDivider(16.dp)
                        ListRow(stringResource(R.string.repeat_callers), subtitle = stringResource(R.string.repeat_callers_sub),
                            leading = { IconTile(Icons.Rounded.Repeat, Green) },
                            trailing = { AppSwitch(p.repeatCallers, { vm.setPeople(p.copy(repeatCallers = it)) }) })
                        RowDivider()
                        ListRow(stringResource(R.string.starred_contacts), subtitle = stringResource(R.string.starred_contacts_sub),
                            leading = { IconTile(Icons.Rounded.Contacts, Violet) }, chevron = true,
                            onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } })
                    }
                }
                item {
                    val labels = senderLabels()
                    SectionHeader(stringResource(R.string.messages))
                    GroupedCard {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.messages_from), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(10.dp))
                            SegmentedControl(labels, p.messages, { vm.setPeople(p.copy(messages = it)) })
                        }
                        if (Build.VERSION.SDK_INT >= 30) {
                            RowDivider(16.dp)
                            Column(Modifier.padding(16.dp)) {
                                Text(stringResource(R.string.people_conversations), style = MaterialTheme.typography.bodyLarge)
                                Text(stringResource(R.string.people_conversations_sub), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                                Spacer(Modifier.height(10.dp))
                                SegmentedControl(
                                    listOf(stringResource(R.string.people_convo_all), stringResource(R.string.people_convo_important), stringResource(R.string.none)),
                                    p.conversations, { vm.setPeople(p.copy(conversations = it)) },
                                )
                            }
                        }
                    }
                }
                item {
                    SectionHeader(stringResource(R.string.also_allow))
                    GroupedCard {
                        ListRow(stringResource(R.string.allow_alarms), leading = { IconTile(Icons.Rounded.Alarm, Orange) },
                            trailing = { AppSwitch(p.alarms, { vm.setPeople(p.copy(alarms = it)) }) })
                        RowDivider()
                        ListRow(stringResource(R.string.allow_media), leading = { IconTile(Icons.Rounded.MusicNote, Blue) },
                            trailing = { AppSwitch(p.media, { vm.setPeople(p.copy(media = it)) }) })
                    }
                    SectionFooter(stringResource(R.string.people_footer))
                }
            }

            if (Build.VERSION.SDK_INT >= 35) {
                val c = s.calm
                item {
                    SectionHeader(stringResource(R.string.calm_title))
                    GroupedCard {
                        ListRow(stringResource(R.string.calm_gray), subtitle = stringResource(R.string.calm_gray_sub),
                            leading = { IconTile(Icons.Rounded.Gradient, Slate) },
                            trailing = { AppSwitch(c.grayscale, { vm.setCalm(c.copy(grayscale = it)) }, tag = QuietTags.GRAY) })
                        RowDivider()
                        ListRow(stringResource(R.string.calm_dim), leading = { IconTile(Icons.Rounded.Wallpaper, Teal) },
                            trailing = { AppSwitch(c.dimWallpaper, { vm.setCalm(c.copy(dimWallpaper = it)) }) })
                        RowDivider()
                        ListRow(stringResource(R.string.calm_dark), leading = { IconTile(Icons.Rounded.DarkMode, Indigo) },
                            trailing = { AppSwitch(c.darkTheme, { vm.setCalm(c.copy(darkTheme = it)) }) })
                    }
                    SectionFooter(stringResource(R.string.calm_footer))
                }
                if (c.any) item {
                    SectionHeader(stringResource(R.string.calm_when))
                    GroupedCard {
                        ListRow(stringResource(R.string.zen_rule_prayer), leading = { IconTile(Icons.Rounded.Mosque, Green) },
                            trailing = { AppSwitch(c.onPrayer, { vm.setCalm(c.copy(onPrayer = it)) }) })
                        RowDivider()
                        ListRow(stringResource(R.string.zen_rule_sleep), leading = { IconTile(Icons.Rounded.Bedtime, Indigo) },
                            trailing = { AppSwitch(c.onSleep, { vm.setCalm(c.copy(onSleep = it)) }) })
                        RowDivider()
                        ListRow(stringResource(R.string.zen_rule_focus), leading = { IconTile(Icons.Rounded.WorkOutline, Blue) },
                            trailing = { AppSwitch(c.onFocus, { vm.setCalm(c.copy(onFocus = it)) }) })
                    }
                }
            }

            item {
                SectionHeader(stringResource(R.string.rel_modes))
                GroupedCard {
                    ListRow(
                        title = stringResource(R.string.people_open_phone), subtitle = stringResource(R.string.rel_modes_sub),
                        leading = { IconTile(Icons.Rounded.Forum, Slate) }, chevron = true,
                        onClick = { runCatching { ctx.startActivity(ZenModes.settingsIntent(ctx, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                    )
                }
            }
        }
    }
}

/**
 * Who can still reach you in "Priority only". The app already has DND access,
 * so it can set these directly instead of sending people into system settings.
 */
@Composable
fun LegacyPeopleSection() {
    val ctx = LocalContext.current
    val nm = remember { ctx.getSystemService(NotificationManager::class.java) }
    val hasAccess = DndController(ctx).hasAccess
    var policy by remember { mutableStateOf(runCatching { nm.notificationPolicy }.getOrNull() ?: if (hasAccess) NotificationManager.Policy(0, 0, 0) else null) }

    fun apply(categories: Int, calls: Int = policy?.priorityCallSenders ?: 0, messages: Int = policy?.priorityMessageSenders ?: 0) {
        val old = policy ?: return
        val p = if (Build.VERSION.SDK_INT >= 28) NotificationManager.Policy(categories, calls, messages, old.suppressedVisualEffects)
        else @Suppress("DEPRECATION") NotificationManager.Policy(categories, calls, messages)
        runCatching { nm.notificationPolicy = p }
        policy = runCatching { nm.notificationPolicy }.getOrNull()
    }
    fun has(c: Int) = (policy?.priorityCategories ?: 0) and c != 0
    fun toggle(c: Int, on: Boolean) = apply(if (on) (policy?.priorityCategories ?: 0) or c else (policy?.priorityCategories ?: 0) and c.inv())

    val senders = listOf(
        NotificationManager.Policy.PRIORITY_SENDERS_ANY,
        NotificationManager.Policy.PRIORITY_SENDERS_CONTACTS,
        NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
    )
    val senderLabels = listOf(stringResource(R.string.senders_anyone), stringResource(R.string.senders_contacts), stringResource(R.string.senders_starred), stringResource(R.string.none))
    fun senderIndex(category: Int, sender: Int) = if (!has(category)) 3 else senders.indexOf(sender).coerceAtLeast(0)

    Column {
        SectionFooter(stringResource(R.string.calls_intro))
        Spacer(Modifier.height(8.dp))
        if (!hasAccess || policy == null) {
            SectionFooter(stringResource(R.string.calls_need_access))
        } else {
            val p = policy!!
            run {
                SectionHeader(stringResource(R.string.calls))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.calls_from), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(10.dp))
                        SegmentedControl(senderLabels, senderIndex(NotificationManager.Policy.PRIORITY_CATEGORY_CALLS, p.priorityCallSenders), { i ->
                            if (i == 3) toggle(NotificationManager.Policy.PRIORITY_CATEGORY_CALLS, false)
                            else apply(p.priorityCategories or NotificationManager.Policy.PRIORITY_CATEGORY_CALLS, calls = senders[i])
                        }, modifier = Modifier.testTag("calls-from"))
                    }
                    RowDivider(16.dp)
                    ListRow(stringResource(R.string.repeat_callers), subtitle = stringResource(R.string.repeat_callers_sub),
                        trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS, it) }, tag = "repeat-callers") })
                    RowDivider(16.dp)
                    ListRow(stringResource(R.string.starred_contacts), subtitle = stringResource(R.string.starred_contacts_sub),
                        leading = { IconTile(Icons.Rounded.Contacts, Violet) }, chevron = true,
                        onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } })
                }
            }
            run {
                SectionHeader(stringResource(R.string.messages))
                GroupedCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.messages_from), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(10.dp))
                        SegmentedControl(senderLabels, senderIndex(NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES, p.priorityMessageSenders), { i ->
                            if (i == 3) toggle(NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES, false)
                            else apply(p.priorityCategories or NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES, messages = senders[i])
                        })
                    }
                }
            }
            run {
                SectionHeader(stringResource(R.string.also_allow))
                GroupedCard {
                    if (Build.VERSION.SDK_INT >= 28) {
                        ListRow(stringResource(R.string.allow_alarms), trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS, it) }) })
                        RowDivider(16.dp)
                        ListRow(stringResource(R.string.allow_media), trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA, it) }) })
                        RowDivider(16.dp)
                    }
                    ListRow(stringResource(R.string.allow_reminders), trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_REMINDERS), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_REMINDERS, it) }) })
                    RowDivider(16.dp)
                    ListRow(stringResource(R.string.allow_events), trailing = { AppSwitch(has(NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS), { toggle(NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS, it) }) })
                }
                SectionFooter(stringResource(R.string.calls_footer))
            }
        }
    }
}
