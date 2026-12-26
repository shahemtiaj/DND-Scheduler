package com.emtiaj.dndscheduler

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emtiaj.dndscheduler.ui.theme.DNDSchedulerTheme
import com.emtiaj.dndscheduler.ui.update.UpdatePopup
import com.emtiaj.dndscheduler.ui.update.UpdatePrompt
import com.emtiaj.dndscheduler.ui.update.UpdateTags
import com.emtiaj.dndscheduler.ui.update.UpdateUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class UpdatePopupTest {
    @get:Rule val compose = createComposeRule()
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Before fun clear() { ctx.getSharedPreferences("update_prompt", Context.MODE_PRIVATE).edit().clear().commit() }

    @Test fun popup_shows_once_per_version_then_every_three_days() {
        val t = 1_800_000_000_000L
        assertTrue(UpdatePrompt.shouldShow(ctx, 6, t))
        UpdatePrompt.markShown(ctx, 6, t)
        assertFalse(UpdatePrompt.shouldShow(ctx, 6, t + 86_400_000L))
        assertTrue(UpdatePrompt.shouldShow(ctx, 6, t + UpdatePrompt.REPEAT_MS))
        assertTrue("a newer version asks again", UpdatePrompt.shouldShow(ctx, 7, t + 1000))
    }

    @Test fun update_button_starts_plays_flow_and_later_closes() {
        var clicks = 0
        compose.setContent { DNDSchedulerTheme { UpdatePopup(UpdateUi(true, false, { clicks++ }, versionCode = 6), allowed = true) } }
        compose.onNodeWithTag(UpdateTags.DIALOG).assertIsDisplayed()
        compose.onNodeWithTag(UpdateTags.NOW).performClick()
        compose.waitForIdle()
        assertEquals(1, clicks)
        compose.onNodeWithTag(UpdateTags.DIALOG).assertDoesNotExist()
        assertFalse("not again right away", UpdatePrompt.shouldShow(ctx, 6))
    }

    @Test fun downloaded_update_offers_a_restart() {
        var clicks = 0
        compose.setContent { DNDSchedulerTheme { UpdatePopup(UpdateUi(true, true, { clicks++ }, versionCode = 6), allowed = true) } }
        compose.onNodeWithTag(UpdateTags.LATER).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(UpdateTags.DIALOG).assertDoesNotExist()
        assertEquals(0, clicks)
    }

    @Test fun no_popup_while_setup_is_showing() {
        compose.setContent { DNDSchedulerTheme { UpdatePopup(UpdateUi(true, false, {}, versionCode = 6), allowed = false) } }
        compose.onNodeWithTag(UpdateTags.DIALOG).assertDoesNotExist()
    }
}
