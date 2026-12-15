package com.emtiaj.dndscheduler.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

object SystemIntents {
    private fun Context.launch(vararg intents: Intent) {
        for (i in intents) {
            try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: ActivityNotFoundException) {} catch (_: SecurityException) {}
        }
    }

    private fun appDetails(ctx: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    fun dndAccess(ctx: Context) = ctx.launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), appDetails(ctx))

    fun exactAlarms(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 31) {
            ctx.launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")), appDetails(ctx))
        }
    }

    fun battery(ctx: Context) = ctx.launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), appDetails(ctx))

    fun notificationSettings(ctx: Context) {
        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        ctx.launch(i, appDetails(ctx))
    }

    fun playStore(ctx: Context) = ctx.launch(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${ctx.packageName}")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${ctx.packageName}")),
    )

    fun share(ctx: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        ctx.launch(Intent.createChooser(send, null))
    }

    fun email(ctx: Context, to: String, subject: String) = ctx.launch(
        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$to")).putExtra(Intent.EXTRA_SUBJECT, subject)
    )

    fun url(ctx: Context, url: String) = ctx.launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    /** Phones known to stop background apps aggressively. */
    val aggressiveOem: String?
        get() = Build.MANUFACTURER.lowercase().let { m ->
            listOf("xiaomi", "redmi", "poco", "oppo", "realme", "vivo", "iqoo", "huawei", "honor", "oneplus", "samsung", "infinix", "tecno", "itel", "symphony", "walton")
                .firstOrNull { m.contains(it) }
        }
}
