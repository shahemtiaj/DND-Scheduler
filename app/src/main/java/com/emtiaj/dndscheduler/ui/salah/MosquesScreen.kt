package com.emtiaj.dndscheduler.ui.salah

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.engine.FocusEngine
import com.emtiaj.dndscheduler.engine.MosqueDirectory
import com.emtiaj.dndscheduler.engine.MosquePlaces
import com.emtiaj.dndscheduler.engine.WorldCities
import com.emtiaj.dndscheduler.ui.components.AppSwitch
import com.emtiaj.dndscheduler.ui.components.GroupedCard
import com.emtiaj.dndscheduler.ui.components.IconTile
import com.emtiaj.dndscheduler.ui.components.LargeTitleList
import com.emtiaj.dndscheduler.ui.components.ListRow
import com.emtiaj.dndscheduler.ui.components.RowDivider
import com.emtiaj.dndscheduler.ui.components.SectionFooter
import com.emtiaj.dndscheduler.ui.components.SectionHeader
import com.emtiaj.dndscheduler.ui.components.StepperRow
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import kotlinx.coroutines.launch

/** A Google Maps place shared into the app, waiting for the mosques screen to open. */
object MosqueInbox { var pending: String? = null }

private data class Found(val e: MosqueDirectory.Entry, val metres: Double?)

@Composable
fun MosquesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val bangla = ctx.resources.configuration.locales[0].language == "bn"
    var version by remember { mutableIntStateOf(0) }
    val settings = remember(version) { MosquePlaces.settings(ctx) }
    val saved = remember(version) { MosquePlaces.mosques(ctx) }
    var fine by remember { mutableStateOf(MosquePlaces.hasFine(ctx)) }
    var background by remember { mutableStateOf(MosquePlaces.hasBackground(ctx)) }
    var disclosure by remember { mutableStateOf(false) }
    // Asked before a rounded position is first sent to Google Maps and OpenStreetMap: (agree, decline).
    var onlineAsk by remember { mutableStateOf<Pair<() -> Unit, () -> Unit>?>(null) }
    fun withOnline(run: (Boolean) -> Unit) {
        if (MosquePlaces.onlineOk(ctx)) run(true)
        else onlineAsk = Pair({ MosquePlaces.setOnlineOk(ctx, true); run(true) }, { run(false) })
    }
    var results by remember { mutableStateOf<List<Found>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var here by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var confirm by remember { mutableStateOf<MosqueDirectory.Shared?>(null) }
    var mapsHelp by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val fence = remember(version, tick) { MosquePlaces.fenceStatus(ctx) }
    val last = remember(version, tick) { MosquePlaces.lastCheck(ctx) }

    LifecycleResumeEffect(Unit) {
        fine = MosquePlaces.hasFine(ctx); background = MosquePlaces.hasBackground(ctx)
        tick++
        onPauseOrDispose { }
    }
    // Geofence results arrive a moment after saving; refresh the status line while the screen is open.
    LaunchedEffect(version) { repeat(6) { kotlinx.coroutines.delay(1_500); tick++ } }

    // Google's "turn on location accuracy" prompt, when geofences can't run.
    val accuracyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        MosquePlaces.sync(ctx); version++
    }
    fun fixLocationSettings() {
        val act = ctx as? android.app.Activity
        val req = com.google.android.gms.location.LocationSettingsRequest.Builder()
            .addLocationRequest(com.google.android.gms.location.LocationRequest.Builder(com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, 60_000L).build())
            .setAlwaysShow(true).build()
        val client = com.google.android.gms.location.LocationServices.getSettingsClient(act ?: ctx)
        client.checkLocationSettings(req)
            .addOnSuccessListener { MosquePlaces.sync(ctx); version++ }
            .addOnFailureListener { e ->
                val r = e as? com.google.android.gms.common.api.ResolvableApiException
                if (r != null) runCatching { accuracyLauncher.launch(androidx.activity.result.IntentSenderRequest.Builder(r.resolution).build()) }
                else runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
    }

    fun changed() {
        version++
        MosquePlaces.sync(ctx)
        scope.launch { FocusEngine.reconcile(ctx, "places") }
    }

    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { background = it || MosquePlaces.hasBackground(ctx); changed() }
    val fineLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        fine = MosquePlaces.hasFine(ctx)
        if (fine && !background && Build.VERSION.SDK_INT >= 29) bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        changed()
    }

    fun askLocation() {
        if (!fine) fineLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        else if (!background && Build.VERSION.SDK_INT >= 29) bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }

    suspend fun locate(): Pair<Double, Double>? {
        here?.let { return it }
        // A reading from the last 10 minutes, or a new one: never where the user was hours ago.
        val loc = com.emtiaj.dndscheduler.engine.LocationHelper.freshLocation(ctx, 10 * 60_000L, highAccuracy = false)
        return loc?.let { (it.latitude to it.longitude).also { p -> here = p } }
    }

    fun add(name: String, lat: Double, lng: Double) {
        val label = name.ifBlank { ctx.getString(R.string.mosque_unnamed) }
        val id = "m:%.5f,%.5f".format(java.util.Locale.ROOT, lat, lng)
        if (MosquePlaces.add(ctx, MosquePlaces.Mosque(id, label, lat, lng))) {
            if (!settings.enabled) MosquePlaces.setSettings(ctx, settings.copy(enabled = true))
            message = ctx.getString(R.string.mosque_added, label)
            if (!fine || !background) disclosure = true
        } else message = ctx.getString(R.string.mosque_full)
        changed()
    }

    // A place shared from Google Maps.
    LaunchedEffect(Unit) {
        val text = MosqueInbox.pending ?: return@LaunchedEffect
        MosqueInbox.pending = null
        // Most shares carry the location in the link itself: no waiting. Short links are opened online.
        val direct = MosqueDirectory.coordsIn(text)?.let { MosqueDirectory.Shared(MosqueDirectory.nameIn(text), it.first, it.second) }
        if (direct == null) busy = true
        val shared = direct ?: runCatching { MosqueDirectory.fromShare(text) }.getOrNull()
        busy = false
        if (shared != null) confirm = shared
        else {
            // No location in the link: look the name up in the built-in list.
            val name = MosqueDirectory.nameIn(text)
            val hits = MosqueDirectory.search(MosqueDirectory.all(ctx), name, null, null)
            if (hits.isNotEmpty()) { query = name; results = hits.map { Found(it, null) } }
            message = ctx.getString(if (hits.isEmpty()) R.string.mosque_maps_failed else R.string.mosque_maps_name_only)
        }
    }

    LargeTitleList(title = stringResource(R.string.mosque_auto_title), onBack = onBack, backLabel = stringResource(R.string.tab_salah)) {
        item {
            SectionFooter(stringResource(R.string.mosque_auto_intro))
            Spacer(Modifier.height(12.dp))
            GroupedCard {
                ListRow(
                    stringResource(R.string.mosque_auto_switch),
                    subtitle = when (saved.size) {
                        0 -> stringResource(R.string.mosque_auto_none)
                        1 -> stringResource(R.string.mosque_auto_one)
                        else -> stringResource(R.string.mosque_auto_count, TimeFormat.number(ctx, saved.size))
                    },
                    leading = { IconTile(Icons.Rounded.Mosque, Emerald) },
                    trailing = {
                        AppSwitch(settings.enabled, {
                            MosquePlaces.setSettings(ctx, settings.copy(enabled = it))
                            if (it && (!fine || !background)) disclosure = true
                            changed()
                        }, tag = "places-switch")
                    },
                )
                if (settings.enabled && (!fine || !background)) {
                    RowDivider(16.dp)
                    ListRow(
                        stringResource(R.string.mosque_perm_title), subtitle = stringResource(R.string.mosque_perm_sub),
                        titleColor = Color(0xFFE5484D), chevron = true, modifier = Modifier.testTag("places-perm"),
                    ) { disclosure = true }
                }
                if (settings.enabled && fine && background && saved.isNotEmpty()) {
                    RowDivider(16.dp)
                    if (fence == 1000) ListRow(
                        stringResource(R.string.mosque_accuracy_title), subtitle = stringResource(R.string.mosque_accuracy_sub),
                        titleColor = Color(0xFFE5484D), chevron = true, modifier = Modifier.testTag("places-accuracy"),
                    ) { fixLocationSettings() }
                    else ListRow(
                        stringResource(R.string.mosque_status_title),
                        subtitle = statusText(ctx, last, MosquePlaces.presence(ctx)?.let { p -> saved.firstOrNull { it.id == p.mosqueId }?.name }),
                        leading = { IconTile(Icons.Rounded.MyLocation, Color(0xFF0EA5E9)) },
                        trailing = {
                            if (checking) CircularProgressIndicator(Modifier.size(22.dp), color = Emerald, strokeWidth = 2.dp)
                            else Text(stringResource(R.string.mosque_check_now), style = MaterialTheme.typography.labelLarge, color = Emerald)
                        },
                        modifier = Modifier.testTag("places-status"),
                    ) {
                        if (checking) return@ListRow
                        checking = true
                        scope.launch {
                            val r = com.emtiaj.dndscheduler.engine.MosqueCheck.check(ctx)
                            checking = false; version++
                            message = ctx.getString(when (r) {
                                com.emtiaj.dndscheduler.engine.MosqueCheck.Outcome.ARRIVED -> R.string.mosque_check_arrived
                                com.emtiaj.dndscheduler.engine.MosqueCheck.Outcome.LEFT -> R.string.mosque_check_left
                                com.emtiaj.dndscheduler.engine.MosqueCheck.Outcome.STILL_HERE -> R.string.mosque_check_here
                                com.emtiaj.dndscheduler.engine.MosqueCheck.Outcome.NO_LOCATION -> R.string.mosque_no_location
                                else -> R.string.mosque_check_not_near
                            })
                        }
                    }
                }
                RowDivider(16.dp)
                StepperRow(stringResource(R.string.mosque_radius), settings.radius, MosquePlaces.MIN_RADIUS, MosquePlaces.MAX_RADIUS, 10,
                    format = { ctx.getString(R.string.metres, TimeFormat.number(ctx, it)) }, tag = "places-radius") {
                    MosquePlaces.setSettings(ctx, settings.copy(radius = it)); changed()
                }
                RowDivider(16.dp)
                ListRow(
                    stringResource(R.string.mosque_only_prayer), subtitle = stringResource(R.string.mosque_only_prayer_sub),
                    trailing = { AppSwitch(settings.onlyPrayerTimes, { MosquePlaces.setSettings(ctx, settings.copy(onlyPrayerTimes = it)); changed() }, tag = "places-prayer") },
                )
            }
        }

        if (saved.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.mosque_saved)) }
            item {
                GroupedCard {
                    saved.forEachIndexed { i, m ->
                        if (i > 0) RowDivider()
                        val atNow = MosquePlaces.presence(ctx)?.mosqueId == m.id
                        ListRow(
                            m.name,
                            subtitle = if (atNow) stringResource(R.string.mosque_here_now) else stringResource(R.string.ux_mosque_see_map),
                            leading = { IconTile(Icons.Rounded.Mosque, if (atNow) Emerald else Color(0xFF64748B)) },
                            // Tap to check the spot on a map.
                            onClick = {
                                val uri = android.net.Uri.parse("geo:${m.lat},${m.lng}?q=${m.lat},${m.lng}(" + android.net.Uri.encode(m.name) + ")")
                                runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            },
                            trailing = {
                                Icon(
                                    Icons.Rounded.DeleteOutline, stringResource(R.string.delete), tint = AppTheme.ext.textSecondary,
                                    modifier = Modifier.clip(CircleShape).clickable(role = Role.Button) { MosquePlaces.remove(ctx, m.id); changed() }
                                        .padding(8.dp).testTag("places-del-$i"),
                                )
                            },
                        )
                    }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.mosque_add)) }
        item {
            GroupedCard {
                ListRow(stringResource(R.string.mosque_near_me), subtitle = stringResource(R.string.mosque_near_me_sub),
                    leading = { IconTile(Icons.Rounded.NearMe, Color(0xFF2F6BFF)) }, chevron = true, modifier = Modifier.testTag("places-near")) {
                    if (!fine) { disclosure = true; return@ListRow }
                    withOnline { useOnline -> scope.launch {
                        busy = true
                        message = null
                        val p = locate()
                        if (p == null) { busy = false; message = ctx.getString(R.string.mosque_no_location); return@launch }
                        // The built-in list first (instant, offline), then Google Maps and OpenStreetMap.
                        val local = MosqueDirectory.nearest(MosqueDirectory.all(ctx), p.first, p.second, 30, 3_000.0).map { it.first }
                        results = local.map { Found(it, MosqueDirectory.metres(p.first, p.second, it.lat, it.lng)) }
                        val online = if (!useOnline) null else runCatching { MosqueDirectory.nearbyOnline(p.first, p.second) }.getOrNull()
                        results = MosqueDirectory.dedupe(online.orEmpty() + local)
                            .map { Found(it, MosqueDirectory.metres(p.first, p.second, it.lat, it.lng)) }
                            .filter { (it.metres ?: 0.0) <= 10_000.0 }.sortedBy { it.metres }.take(40)
                        busy = false
                        message = when {
                            results.isNotEmpty() -> null
                            !useOnline -> ctx.getString(R.string.mosque_none_builtin_only)
                            online == null -> ctx.getString(R.string.mosque_none_offline_noweb)
                            else -> ctx.getString(R.string.mosque_none_anywhere)
                        }
                    } }
                }
                RowDivider()
                ListRow(stringResource(R.string.mosque_online), subtitle = stringResource(R.string.mosque_online_sub),
                    leading = { IconTile(Icons.Rounded.Cloud, Color(0xFF0EA5E9)) }, chevron = true, modifier = Modifier.testTag("places-online")) {
                    if (!fine) { disclosure = true; return@ListRow }
                    withOnline { useOnline -> if (useOnline) scope.launch {
                        busy = true
                        message = null
                        val p = locate()
                        val r = if (p == null) null else runCatching { MosqueDirectory.nearbyOnline(p.first, p.second) }.getOrNull()
                        busy = false
                        if (p == null) message = ctx.getString(R.string.mosque_no_location)
                        else if (r == null) message = ctx.getString(R.string.mosque_online_failed)
                        else {
                            results = r.map { Found(it, MosqueDirectory.metres(p.first, p.second, it.lat, it.lng)) }
                                .filter { (it.metres ?: 0.0) <= 10_000.0 }.sortedBy { it.metres }.take(40)
                            if (results.isEmpty()) message = ctx.getString(R.string.mosque_none_anywhere)
                        }
                    } }
                }
                RowDivider()
                ListRow(stringResource(R.string.mosque_from_maps), subtitle = stringResource(R.string.mosque_from_maps_sub),
                    leading = { IconTile(Icons.Rounded.Map, Color(0xFF34A853)) }, chevron = true, modifier = Modifier.testTag("places-maps")) { mapsHelp = true }
                RowDivider()
                ListRow(stringResource(R.string.mosque_standing), subtitle = stringResource(R.string.mosque_standing_sub),
                    leading = { IconTile(Icons.Rounded.MyLocation, Color(0xFFF59E0B)) }, chevron = true, modifier = Modifier.testTag("places-here")) {
                    if (!fine) { disclosure = true; return@ListRow }
                    scope.launch {
                        busy = true
                        // The exact spot: a GPS reading from the last minute.
                        val loc = com.emtiaj.dndscheduler.engine.LocationHelper.freshLocation(ctx, 60_000L, highAccuracy = true)
                        busy = false
                        if (loc == null) message = ctx.getString(R.string.mosque_no_location)
                        else {
                            val near = MosqueDirectory.nearest(MosqueDirectory.all(ctx), loc.latitude, loc.longitude, 1, 60.0).firstOrNull()
                            confirm = MosqueDirectory.Shared(near?.first?.name(bangla).orEmpty(), loc.latitude, loc.longitude)
                        }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                query, { q ->
                    query = q
                    scope.launch {
                        val list = MosqueDirectory.all(ctx)
                        results = MosqueDirectory.search(list, q, here?.first, here?.second).map { e -> Found(e, here?.let { MosqueDirectory.metres(it.first, it.second, e.lat, e.lng) }) }
                    }
                },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).testTag("places-search"),
                placeholder = { Text(stringResource(R.string.mosque_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
        }
        if (busy) item {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), color = Emerald) }
        }
        message?.let { m -> item { SectionFooter(m) } }
        if (results.isNotEmpty()) item {
            GroupedCard(Modifier.testTag("places-results")) {
                results.forEachIndexed { i, f ->
                    if (i > 0) RowDivider()
                    val name = f.e.name(bangla).ifBlank { stringResource(R.string.mosque_unnamed) }
                    val already = saved.any { MosqueDirectory.metres(it.lat, it.lng, f.e.lat, f.e.lng) < 30 }
                    ListRow(
                        name,
                        subtitle = f.metres?.let { distanceText(ctx, it) },
                        leading = { IconTile(Icons.Rounded.Mosque, Emerald.copy(alpha = 0.85f)) },
                        trailing = {
                            if (already) Text(stringResource(R.string.mosque_saved_short), style = MaterialTheme.typography.labelMedium, color = Emerald)
                            else Box(
                                Modifier.size(34.dp).clip(CircleShape).background(Emerald).clickable(role = Role.Button) { add(name, f.e.lat, f.e.lng) }
                                    .testTag("places-add-$i"),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Add, stringResource(R.string.add), tint = Color.White, modifier = Modifier.size(20.dp)) }
                        },
                    )
                }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            SectionFooter(stringResource(R.string.mosque_osm_credit))
            Spacer(Modifier.height(40.dp))
        }
    }

    // Prominent disclosure: shown in the app before Android's location permission screens.
    if (disclosure) AlertDialog(
        onDismissRequest = { disclosure = false },
        icon = { Icon(Icons.Rounded.MyLocation, null, tint = Emerald) },
        title = { Text(stringResource(R.string.mosque_disclosure_title)) },
        text = {
            Column(Modifier.testTag("places-disclosure")) {
                Text(stringResource(R.string.mosque_disclosure_text))
                PrivacyLink()
            }
        },
        confirmButton = {
            TextButton(onClick = {
                disclosure = false
                MosquePlaces.setOnlineOk(ctx, true)
                askLocation()
            }, modifier = Modifier.testTag("places-allow")) { Text(stringResource(R.string.mosque_disclosure_ok)) }
        },
        dismissButton = { TextButton(onClick = { disclosure = false }, modifier = Modifier.testTag("places-deny")) { Text(stringResource(R.string.mosque_disclosure_no)) } },
    )

    onlineAsk?.let { (agree, decline) ->
        AlertDialog(
            onDismissRequest = { onlineAsk = null },
            icon = { Icon(Icons.Rounded.Cloud, null, tint = Color(0xFF0EA5E9)) },
            title = { Text(stringResource(R.string.mosque_online_consent_title)) },
            text = {
                Column(Modifier.testTag("places-online-consent")) {
                    Text(stringResource(R.string.mosque_online_consent_text))
                    PrivacyLink()
                }
            },
            confirmButton = { TextButton(onClick = { onlineAsk = null; agree() }, modifier = Modifier.testTag("places-online-agree")) { Text(stringResource(R.string.mosque_disclosure_ok)) } },
            dismissButton = { TextButton(onClick = { onlineAsk = null; decline() }, modifier = Modifier.testTag("places-online-decline")) { Text(stringResource(R.string.mosque_online_consent_no)) } },
        )
    }

    confirm?.let { c ->
        var name by remember(c) { mutableStateOf(c.name) }
        // Built like the mosque-code paste dialog: a plain dialog, so the name field behaves everywhere.
        androidx.compose.ui.window.Dialog(onDismissRequest = { confirm = null }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(AppTheme.ext.card).padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 10.dp),
            ) {
                Icon(Icons.Rounded.Mosque, null, tint = Emerald, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.mosque_confirm_title), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.mosque_confirm_text, "%.5f, %.5f".format(c.lat, c.lng)), style = MaterialTheme.typography.bodySmall, color = AppTheme.ext.textSecondary)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().testTag("places-name"),
                    placeholder = { Text(stringResource(R.string.mosque_name)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = { add(name, c.lat, c.lng); confirm = null }, modifier = Modifier.testTag("places-confirm")) { Text(stringResource(R.string.add)) }
                }
            }
        }
    }

    if (mapsHelp) AlertDialog(
        onDismissRequest = { mapsHelp = false },
        icon = { Icon(Icons.Rounded.Map, null, tint = Color(0xFF34A853)) },
        title = { Text(stringResource(R.string.mosque_from_maps)) },
        text = { Text(stringResource(R.string.mosque_maps_steps)) },
        confirmButton = {
            TextButton(onClick = {
                mapsHelp = false
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/mosque")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text(stringResource(R.string.mosque_open_maps)) }
        },
        dismissButton = { TextButton(onClick = { mapsHelp = false }) { Text(stringResource(R.string.close)) } },
    )
}

/** "Checked 3 min ago · 850 m from Rajbari Jame Masjid" */
fun statusText(ctx: android.content.Context, last: MosquePlaces.Check?, hereName: String?): String {
    if (hereName != null) return ctx.getString(R.string.mosque_here_now_at, hereName)
    if (last == null) return ctx.getString(R.string.mosque_status_waiting)
    val mins = java.time.Duration.between(last.at, java.time.Instant.now()).toMinutes().coerceAtLeast(0)
    val ago = if (mins < 1) ctx.getString(R.string.mosque_just_now) else ctx.getString(R.string.mosque_min_ago, TimeFormat.number(ctx, mins.toInt()))
    val where = if (last.metres != null && last.mosqueName != null) ctx.getString(R.string.mosque_from, distanceText(ctx, last.metres), last.mosqueName) else null
    return listOfNotNull(ctx.getString(R.string.mosque_checked, ago), where).joinToString(" · ")
}

fun distanceText(ctx: android.content.Context, m: Double): String =
    if (m < 1000) ctx.getString(R.string.metres, TimeFormat.number(ctx, (m / 10).toInt() * 10))
    else ctx.getString(R.string.km_one_decimal, TimeFormat.decimal(ctx, m / 1000.0))

/** "Privacy policy" under a disclosure, opening the full policy online. */
@Composable
internal fun PrivacyLink() {
    val ctx = LocalContext.current
    Text(
        stringResource(R.string.privacy_policy_link),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp).clickable(role = Role.Button) {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(com.emtiaj.dndscheduler.ui.settings.PRIVACY_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }.testTag("privacy-link"),
    )
}
