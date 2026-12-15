package com.emtiaj.dndscheduler.ui.settings

import androidx.compose.foundation.Image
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
        item {
            GroupedCard(Modifier.padding(top = 8.dp)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.shah_emtiaj), stringResource(R.string.dev_name), Modifier.size(132.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.dev_name), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.dev_role), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.dev_bio), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary, textAlign = TextAlign.Center)
                }
            }
        }
        item {
            SectionHeader(stringResource(R.string.find_me))
            GroupedCard {
                ListRow("shahemtiaj.com", leading = { Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.primary) }, chevron = true,
                    onClick = { SystemIntents.url(ctx, "https://shahemtiaj.com") })
                RowDivider(56.dp)
                ListRow("Facebook", leading = { Icon(painterResource(R.drawable.ic_facebook), null, tint = Color(0xFF1877F2), modifier = Modifier.size(24.dp)) }, chevron = true,
                    onClick = { SystemIntents.url(ctx, "https://facebook.com/shahemtiaj") })
                RowDivider(56.dp)
                ListRow("X", leading = { Icon(painterResource(R.drawable.ic_x), null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }, chevron = true,
                    onClick = { SystemIntents.url(ctx, "https://x.com/shahemtiaj") })
                RowDivider(56.dp)
                ListRow("GitHub", leading = { Icon(painterResource(R.drawable.ic_github), null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }, chevron = true,
                    onClick = { SystemIntents.url(ctx, "https://github.com/shahemtiaj") })
            }
            SectionFooter(TimeFormat.digits(ctx, stringResource(R.string.version_footer, BuildConfig.VERSION_NAME)) + "\n" + stringResource(R.string.credits))
        }
    }
}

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
                        R.string.pp_h5 to R.string.pp_b5,
                    ).forEach { (h, b) ->
                        Text(stringResource(h), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(b), style = MaterialTheme.typography.bodyMedium, color = AppTheme.ext.textSecondary)
                        Spacer(Modifier.height(16.dp))
                    }
                    Text(stringResource(R.string.pp_updated), style = MaterialTheme.typography.labelSmall, color = AppTheme.ext.textTertiary)
                }
            }
        }
    }
}
