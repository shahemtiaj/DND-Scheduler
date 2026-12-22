package com.emtiaj.dndscheduler

import androidx.compose.ui.graphics.graphicsLayer
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.emtiaj.dndscheduler.ui.MainViewModel
import com.emtiaj.dndscheduler.ui.insights.InsightsScreen
import com.emtiaj.dndscheduler.ui.onboarding.OnboardingScreen
import com.emtiaj.dndscheduler.ui.settings.AboutScreen
import com.emtiaj.dndscheduler.ui.salah.SalahScreen
import com.emtiaj.dndscheduler.ui.settings.AutomationsScreen
import com.emtiaj.dndscheduler.ui.today.TutorialOverlay
import com.emtiaj.dndscheduler.ui.today.TutorialSteps
import com.emtiaj.dndscheduler.ui.today.TutorialTargets
import com.emtiaj.dndscheduler.ui.today.tutorialTarget
import com.emtiaj.dndscheduler.ui.update.rememberAppUpdate
import com.emtiaj.dndscheduler.ui.components.PermissionSheet
import com.emtiaj.dndscheduler.ui.components.missingRecommended
import com.emtiaj.dndscheduler.ui.components.missingRequired
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.ui.platform.testTag
import com.emtiaj.dndscheduler.ui.settings.PrivacyScreen
import com.emtiaj.dndscheduler.ui.settings.SettingsScreen
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import com.emtiaj.dndscheduler.ui.today.TodayScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    /** Screen asked for by a widget ("prayer"), consumed once by the navigation. */
    private val pendingRoute = mutableStateOf<String?>(null)
    /** Text shared into the app (a mosque code read with the phone's camera, or a message). */
    private val sharedText = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // No custom splash exit animation: core-splashscreen crashes on some phones (Xiaomi HyperOS)
        // when one is set, because the system gives it no icon view. The app fades in on its own instead.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRoute.value = routeFor(intent)
        sharedText.value = sharedTextOf(intent)
        lifecycle.addObserver(LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.refresh() })
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            DNDSchedulerTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
                // The Haptics switch in Settings turns every vibration in the app off.
                val system = LocalHapticFeedback.current
                CompositionLocalProvider(LocalHapticFeedback provides if (settings.haptics) system else NoHaptics) {
                    // The app fades in from the splash screen.
                    val motion = com.emtiaj.dndscheduler.ui.components.rememberMotion()
                    val fade = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (motion) 0f else 1f) }
                    androidx.compose.runtime.LaunchedEffect(Unit) { fade.animateTo(1f, androidx.compose.animation.core.tween(420)) }
                    androidx.compose.foundation.layout.Box(Modifier.graphicsLayer { alpha = fade.value; val k = 0.985f + 0.015f * fade.value; scaleX = k; scaleY = k }) {
                        AppRoot(vm, startOnboarding = !settings.onboardingDone, pendingRoute = pendingRoute, sharedText = sharedText)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        routeFor(intent)?.let { pendingRoute.value = it }
        sharedTextOf(intent)?.let { sharedText.value = it }
    }

    private fun sharedTextOf(intent: Intent?): String? =
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true)
            intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
        else null

    /** A widget's screen, or "who can reach you" when opened from one of the app's DND modes. */
    private fun routeFor(intent: Intent?): String? = when (intent?.action) {
        android.app.NotificationManager.ACTION_AUTOMATIC_ZEN_RULE -> Routes.CALLS
        else -> intent?.getStringExtra(EXTRA_ROUTE)
    }

    companion object {
        const val EXTRA_ROUTE = "route"
    }
}

private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

object Routes {
    const val ONBOARDING = "onboarding"
    const val MAIN = "main"
    const val PRAYER = "prayer"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"
    const val AUTOMATIONS = "automations"
    const val CALLS = "calls"
    const val RELIABILITY = "reliability"
    const val LOG = "log"
    const val MORE = "more"
    const val TIMETABLES = "timetables"
    const val SHARE_MOSQUE = "share-mosque"
}

object Tabs {
    const val TODAY = 0
    const val SALAH = 1
    const val INSIGHTS = 2
    const val SETTINGS = 3
}

@Composable
fun AppRoot(
    vm: MainViewModel,
    startOnboarding: Boolean,
    pendingRoute: MutableState<String?> = remember { mutableStateOf(null) },
    sharedText: MutableState<String?> = remember { mutableStateOf(null) },
) {
    val nav = rememberNavController()
    val start = remember { if (startOnboarding) Routes.ONBOARDING else Routes.MAIN }
    val tab = rememberSaveable { mutableIntStateOf(Tabs.TODAY) }
    LaunchedEffect(pendingRoute.value) {
        val r = pendingRoute.value ?: return@LaunchedEffect
        pendingRoute.value = null
        if (nav.currentDestination?.route == Routes.ONBOARDING) return@LaunchedEffect
        when (r) {
            Routes.PRAYER -> { nav.popBackStack(Routes.MAIN, inclusive = false); tab.intValue = Tabs.SALAH }
            "today" -> { nav.popBackStack(Routes.MAIN, inclusive = false); tab.intValue = Tabs.TODAY }
            Routes.RELIABILITY, Routes.CALLS -> { nav.popBackStack(Routes.MAIN, inclusive = false); nav.navigate(r) }
        }
    }
    NavHost(
        navController = nav,
        startDestination = start,
        modifier = Modifier.fillMaxSize().background(AppTheme.ext.groupedBackground),
        enterTransition = { slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(220)) },
        exitTransition = { fadeOut(tween(180)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = { slideOutHorizontally(tween(280)) { it / 3 } + fadeOut(tween(200)) },
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(vm) { prayer ->
                vm.finishOnboarding()
                if (prayer) { vm.markSalahTip(); vm.requestSalahWizard(); tab.intValue = Tabs.SALAH }
                nav.navigate(Routes.MAIN) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            }
        }
        composable(Routes.MAIN) { MainTabs(vm, nav, tab) }
        composable(Routes.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
        composable(Routes.AUTOMATIONS) { AutomationsScreen(vm, onBack = { nav.popBackStack() }) }
        composable(Routes.CALLS) { com.emtiaj.dndscheduler.ui.settings.QuietModesScreen(vm, onBack = { nav.popBackStack() }) }
        composable(Routes.RELIABILITY) {
            com.emtiaj.dndscheduler.ui.reliability.ReliabilityScreen(vm, onBack = { nav.popBackStack() }, onOpenLog = { nav.navigate(Routes.LOG) })
        }
        composable(Routes.TIMETABLES) { com.emtiaj.dndscheduler.ui.salah.MosqueTimetablesScreen(vm, onBack = { nav.popBackStack() }) }
        composable(Routes.SHARE_MOSQUE) { com.emtiaj.dndscheduler.ui.salah.ShareMosqueScreen(vm, onBack = { nav.popBackStack() }) }
        composable(Routes.LOG) { com.emtiaj.dndscheduler.ui.reliability.ReliabilityLogScreen(vm, onBack = { nav.popBackStack() }) }
        composable(Routes.MORE) {
            com.emtiaj.dndscheduler.ui.settings.MoreSettingsScreen(vm, onBack = { nav.popBackStack() }, onReplayTutorial = {
                vm.replayTutorial(); nav.popBackStack(Routes.MAIN, inclusive = false); pendingRoute.value = "today"
            })
        }
        composable(Routes.PRIVACY) { PrivacyScreen(onBack = { nav.popBackStack() }) }
    }
    // A mosque code shared into the app: show the same preview as Paste a code.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val importer = com.emtiaj.dndscheduler.ui.salah.rememberMosqueImporter(vm)
    LaunchedEffect(sharedText.value, nav.currentBackStackEntry) {
        val text = sharedText.value ?: return@LaunchedEffect
        if (nav.currentDestination?.route == Routes.ONBOARDING || nav.currentDestination == null) return@LaunchedEffect
        sharedText.value = null
        if (com.emtiaj.dndscheduler.engine.MosqueCode.decode(text) == null) {
            android.widget.Toast.makeText(ctx, R.string.share_received_none, android.widget.Toast.LENGTH_LONG).show()
        } else {
            nav.popBackStack(Routes.MAIN, inclusive = false); tab.intValue = Tabs.SALAH
            importer.open(text)
        }
    }
    LaunchedEffect(importer.message) {
        importer.message?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_SHORT).show() }
    }
    importer.Dialogs()
}

@Composable
private fun MainTabs(vm: MainViewModel, nav: NavHostController, tabState: androidx.compose.runtime.MutableIntState) {
    var tab by tabState
    val snackbar = remember { SnackbarHostState() }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val targets = remember { TutorialTargets() }
    var tutorialStep by remember { mutableIntStateOf(0) }
    val perms by vm.permissions.collectAsStateWithLifecycle()
    // Asked every time the app opens while something required is missing; the
    // recommended ones (exact alarms, battery) at most once a week.
    var permDismissed by rememberSaveable { mutableStateOf(false) }
    val askRecommended = remember { System.currentTimeMillis() - vm.lastPermissionAsk() > 7 * 86_400_000L }
    val showPermissions = settings.onboardingDone && !permDismissed && vm.permissionsChecked.collectAsStateWithLifecycle().value &&
        (perms.missingRequired() || (askRecommended && perms.missingRecommended()))
    val showTutorial = settings.onboardingDone && !settings.tutorialDone && tab == Tabs.TODAY && !showPermissions
    val update = rememberAppUpdate()
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = AppTheme.ext.groupedBackground,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                Column(Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 0.5.dp, color = AppTheme.ext.separator)
                    NavigationBar(containerColor = AppTheme.ext.card, tonalElevation = 0.dp) {
                        val items = listOf(
                            Triple(R.string.tab_today, Icons.Rounded.Bedtime, Tabs.TODAY),
                            Triple(R.string.tab_salah, Icons.Rounded.Mosque, Tabs.SALAH),
                            Triple(R.string.tab_insights, Icons.Rounded.Insights, Tabs.INSIGHTS),
                            Triple(R.string.tab_settings, Icons.Rounded.Settings, Tabs.SETTINGS),
                        )
                        items.forEach { (label, icon, i) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = {
                                    // The picked tab's icon gives a small springy hop.
                                    val hop by androidx.compose.animation.core.animateFloatAsState(
                                        if (tab == i) 1f else 0f,
                                        androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f), label = "tab-hop",
                                    )
                                    Icon(icon, null, Modifier.graphicsLayer {
                                        val k = 1f + 0.12f * hop * (1f - hop) * 4f
                                        scaleX = k; scaleY = k; translationY = -2f * density * hop
                                    })
                                },
                                label = { Text(stringResource(label), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("tab-$i").then(if (i == Tabs.SALAH) Modifier.tutorialTarget(targets, "salah-tab") else Modifier),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    unselectedIconColor = AppTheme.ext.textTertiary,
                                    unselectedTextColor = AppTheme.ext.textSecondary,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize()) {
                AnimatedContent(tab, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "tabs") { t ->
                    when (t) {
                        Tabs.TODAY -> TodayScreen(
                            vm, padding, snackbar,
                            onOpenPrayer = { tab = Tabs.SALAH },
                            onOpenAutomations = { nav.navigate(Routes.AUTOMATIONS) },
                            onOpenReliability = { nav.navigate(Routes.RELIABILITY) },
                            targets = targets,
                            update = update,
                        )
                        Tabs.SALAH -> SalahScreen(
                            vm, padding,
                            onOpenTimetables = { nav.navigate(Routes.TIMETABLES) },
                            onOpenShare = { nav.navigate(Routes.SHARE_MOSQUE) },
                        )
                        Tabs.INSIGHTS -> InsightsScreen(vm, padding)
                        else -> SettingsScreen(
                            vm, padding,
                            onOpenPrayer = { tab = Tabs.SALAH },
                            onOpenAbout = { nav.navigate(Routes.ABOUT) },
                            onOpenPrivacy = { nav.navigate(Routes.PRIVACY) },
                            onOpenAutomations = { nav.navigate(Routes.AUTOMATIONS) },
                            onOpenCalls = { nav.navigate(Routes.CALLS) },
                            onReplayTutorial = { tutorialStep = 0; vm.replayTutorial(); tab = Tabs.TODAY },
                            onOpenReliability = { nav.navigate(Routes.RELIABILITY) },
                            onOpenMore = { nav.navigate(Routes.MORE) },
                        )
                    }
                }
            }
        }
        if (showPermissions) {
            PermissionSheet(perms, onRefresh = { vm.refreshPermissions() }) {
                permDismissed = true
                vm.markPermissionAsk()
            }
        }
        // A newer version on Google Play: a polite popup (never while setup or the tour is showing).
        com.emtiaj.dndscheduler.ui.update.UpdatePopup(
            update,
            allowed = settings.onboardingDone && settings.seenVersion >= MainViewModel.WHATS_NEW_VERSION && !showPermissions && !showTutorial,
        )
        if (showTutorial) {
            TutorialOverlay(
                step = tutorialStep,
                targets = targets,
                onNext = { if (tutorialStep < TutorialSteps.lastIndex) tutorialStep++ else { vm.finishTutorial(); tutorialStep = 0 } },
                onSkip = { vm.finishTutorial(); tutorialStep = 0 },
            )
        }
    }
}
