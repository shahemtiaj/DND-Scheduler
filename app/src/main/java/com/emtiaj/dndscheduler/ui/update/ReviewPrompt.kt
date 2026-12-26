package com.emtiaj.dndscheduler.ui.update

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.emtiaj.dndscheduler.model.ReliabilityEvent
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Google Play's own rating card, asked for once. Play's rules: no reward, no asking first
 * whether the person likes the app, and never right after something went wrong. So it only
 * shows after two weeks of use, when the last 14 days had plenty of on-time changes and the
 * last 7 days had no problem at all. Play decides by itself whether the card really appears.
 */
object ReviewPrompt {
    private const val FILE = "review_prompt"
    private const val K_ASKED = "asked"
    const val MIN_DAYS_INSTALLED = 14
    const val MIN_ON_TIME = 20

    fun eligible(
        installedAt: Long,
        log: List<ReliabilityEvent>,
        alreadyAsked: Boolean,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        if (alreadyAsked) return false
        if (now - installedAt < MIN_DAYS_INSTALLED * 86_400_000L) return false
        val weekAgo = now - 7 * 86_400_000L
        if (log.any { it.ranAt >= weekAgo && it.isProblem }) return false
        val onTime = log.count { it.type in ReliabilityEvent.TIMED && !it.isProblem }
        return onTime >= MIN_ON_TIME
    }

    fun asked(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(K_ASKED, false)

    fun markAsked(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(K_ASKED, true).apply()
    }

    fun installedAt(ctx: Context): Long = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).firstInstallTime
    }.getOrDefault(System.currentTimeMillis())
}

/** Asks Play for its rating card once, when [ReviewPrompt.eligible] says the moment is right. */
@Composable
fun ReviewPromptEffect(log: List<ReliabilityEvent>) {
    if (LocalInspectionMode.current) return
    val ctx = LocalContext.current
    val activity = ctx as? Activity ?: return
    val ready = ReviewPrompt.eligible(ReviewPrompt.installedAt(ctx), log, ReviewPrompt.asked(ctx))
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        ReviewPrompt.markAsked(ctx)
        runCatching {
            val manager = ReviewManagerFactory.create(ctx)
            manager.requestReviewFlow().addOnSuccessListener { info ->
                manager.launchReviewFlow(activity, info)
            }.addOnFailureListener { e -> Log.d("ReviewPrompt", "No review card: ${e.message}") }
        }
    }
}
