package com.emtiaj.dndscheduler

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
import com.emtiaj.dndscheduler.ui.settings.PrayerScreen
import com.emtiaj.dndscheduler.ui.settings.PrivacyScreen
import com.emtiaj.dndscheduler.ui.settings.SettingsScreen
import com.emtiaj.dndscheduler.ui.theme.AppTheme
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import com.emtiaj.dndscheduler.ui.today.TodayScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    /** Screen asked for by a widget ("prayer"), consumed once by the navigation. */
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRoute.value = intent?.getStringExtra(EXTRA_ROUTE)
        lifecycle.addObserver(LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.refresh() })
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            DNDSchedulerTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
                // The Haptics switch in Settings turns every vibration in the app off.
                val system = LocalHapticFeedback.current
                CompositionLocalProvider(LocalHapticFeedback provides if (settings.haptics) system else NoHaptics) {
                    AppRoot(vm, startOnboarding = !settings.onboardingDone, pendingRoute = pendingRoute)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute.value = it }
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
}

@Composable
fun AppRoot(vm: MainViewModel, startOnboarding: Boolean, pendingRoute: MutableState<String?> = remember { mutableStateOf(null) }) {
    val nav = rememberNavController()
    val start = remember { if (startOnboarding) Routes.ONBOARDING else Routes.MAIN }
    LaunchedEffect(pendingRoute.value) {
        val r = pendingRoute.value ?: return@LaunchedEffect
        pendingRoute.value = null
        if (r == Routes.PRAYER && nav.currentDestination?.route != Routes.ONBOARDING) nav.navigate(Routes.PRAYER) { launchSingleTop = true }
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
            OnboardingScreen(vm) {
                vm.finishOnboarding()
                nav.navigate(Routes.MAIN) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            }
        }
        composable(Routes.MAIN) { MainTabs(vm, nav) }
        composable(Routes.PRAYER) { PrayerScreen(vm, onBack = { nav.popBackStack() }) }
        composable(Routes.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
        composable(Routes.PRIVACY) { PrivacyScreen(onBack = { nav.popBackStack() }) }
    }
}

@Composable
private fun MainTabs(vm: MainViewModel, nav: NavHostController) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    Scaffold(
        containerColor = AppTheme.ext.groupedBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = AppTheme.ext.separator)
                NavigationBar(containerColor = AppTheme.ext.card, tonalElevation = 0.dp) {
                    val items = listOf(
                        Triple(R.string.tab_today, Icons.Rounded.Bedtime, 0),
                        Triple(R.string.tab_insights, Icons.Rounded.Insights, 1),
                        Triple(R.string.tab_settings, Icons.Rounded.Settings, 2),
                    )
                    items.forEach { (label, icon, i) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(icon, null) },
                            label = { Text(stringResource(label), style = MaterialTheme.typography.labelSmall) },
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
                    0 -> TodayScreen(vm, padding, snackbar, onOpenPrayer = { nav.navigate(Routes.PRAYER) })
                    1 -> InsightsScreen(vm, padding)
                    else -> SettingsScreen(
                        vm, padding,
                        onOpenPrayer = { nav.navigate(Routes.PRAYER) },
                        onOpenAbout = { nav.navigate(Routes.ABOUT) },
                        onOpenPrivacy = { nav.navigate(Routes.PRIVACY) },
                    )
                }
            }
        }
    }
}
