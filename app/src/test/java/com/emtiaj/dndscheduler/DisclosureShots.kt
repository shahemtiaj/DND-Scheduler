package com.emtiaj.dndscheduler

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.engine.City
import com.emtiaj.dndscheduler.engine.MosquePlaces
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.ui.salah.MosquesScreen
import com.emtiaj.dndscheduler.ui.salah.PlaceDialog
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The location disclosures, for checking by eye.
 * Run: ./gradlew testDebugUnitTest --tests '*DisclosureShots*' -Proborazzi.record=true
 * Output: app/build/outputs/roborazzi/disclosure/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-night-xxhdpi")
class DisclosureShots {
    @Before fun onlyWhenRecording() = Assume.assumeTrue(System.getProperty("roborazzi.test.record") == "true")

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private fun out(name: String) = "build/outputs/roborazzi/disclosure/$name.png"

    private fun mosques(lang: String) {
        if (lang == "bn") org.robolectric.RuntimeEnvironment.setQualifiers("+bn")
        MosquePlaces.run { setSettings(ctx, settings(ctx).copy(enabled = false)) }
        compose.setContent { DNDSchedulerTheme { MosquesScreen(onBack = {}) } }
        compose.onAllNodesWithTag("places-switch", useUnmergedTree = true).onFirst().performClick()
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage(out("mosque-$lang"))
    }

    @Test fun mosqueEn() = mosques("en")
    @Test fun mosqueBn() = mosques("bn")

    @Test fun onlineConsent() {
        shadowOf(ctx as Application).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        MosquePlaces.setOnlineOk(ctx, false)
        compose.setContent { DNDSchedulerTheme { MosquesScreen(onBack = {}) } }
        compose.onNodeWithTag("screen-list").performScrollToNode(hasTestTag("places-near"))
        compose.onNodeWithTag("places-near").performClick(); compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage(out("online"))
    }

    @Test fun prayerLocation() {
        compose.setContent { DNDSchedulerTheme { PlaceDialog(PrayerConfig(), {}, { _: City -> }) } }
        compose.onNodeWithTag("salah-gps").performClick(); compose.waitForIdle()
        compose.onAllNodes(isDialog())[1].captureRoboImage(out("prayer"))
    }
}
