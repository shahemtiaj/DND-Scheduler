package com.emtiaj.dndscheduler.ui.util

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Phone makers that stop background apps add their own settings for it. This opens the
 * exact page where possible, and the app's info page otherwise.
 */
object OemSettings {
    enum class Brand { XIAOMI, OPPO, VIVO, SAMSUNG, HUAWEI, ONEPLUS, TRANSSION, OTHER }

    fun brand(manufacturer: String = Build.MANUFACTURER, model: String = Build.BRAND): Brand {
        val m = (manufacturer + " " + model).lowercase()
        return when {
            listOf("xiaomi", "redmi", "poco").any { it in m } -> Brand.XIAOMI
            listOf("oppo", "realme").any { it in m } -> Brand.OPPO
            listOf("vivo", "iqoo").any { it in m } -> Brand.VIVO
            "samsung" in m -> Brand.SAMSUNG
            listOf("huawei", "honor").any { it in m } -> Brand.HUAWEI
            "oneplus" in m -> Brand.ONEPLUS
            listOf("infinix", "tecno", "itel").any { it in m } -> Brand.TRANSSION
            else -> Brand.OTHER
        }
    }

    private fun cn(pkg: String, cls: String) = Intent().setComponent(ComponentName(pkg, cls))

    private fun appDetails(ctx: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    /** The phone maker's "autostart" / "app launch" page. */
    fun autostartIntents(ctx: Context): List<Intent> = when (brand()) {
        Brand.XIAOMI -> listOf(
            // 4.2: HyperOS opens this app's own page (Autostart + Battery saver on one screen).
            cn("com.miui.securitycenter", "com.miui.appmanager.ApplicationsDetailsActivity")
                .putExtra("package_name", ctx.packageName).putExtra("package_label", ctx.applicationInfo.loadLabel(ctx.packageManager).toString()),
            cn("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            cn("com.miui.securitycenter", "com.miui.powercenter.PowerSettings"),
        )
        Brand.OPPO -> listOf(
            cn("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            cn("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            cn("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            cn("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
        )
        Brand.VIVO -> listOf(
            cn("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            cn("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            cn("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
        )
        Brand.HUAWEI -> listOf(
            cn("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            cn("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
        )
        Brand.ONEPLUS -> listOf(cn("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"))
        Brand.TRANSSION -> listOf(
            cn("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
        )
        Brand.SAMSUNG -> listOf(cn("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"))
        Brand.OTHER -> emptyList()
    } + appDetails(ctx)

    /** The app's own battery page ("No restrictions" / "Unrestricted"). */
    fun batteryIntents(ctx: Context): List<Intent> = when (brand()) {
        Brand.XIAOMI -> listOf(
            cn("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
                .putExtra("package_name", ctx.packageName)
                .putExtra("package_label", ctx.applicationInfo.loadLabel(ctx.packageManager).toString()),
        )
        Brand.SAMSUNG -> listOf(cn("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"))
        // 4.2: ColorOS / realme UI and Funtouch / OriginOS battery pages.
        Brand.OPPO -> listOf(
            cn("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"),
            cn("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerControlActivity"),
        )
        Brand.VIVO -> listOf(
            cn("com.vivo.abe", "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity"),
            cn("com.iqoo.powersaving", "com.iqoo.powersaving.PowerSavingManagerActivity"),
        )
        else -> emptyList()
    } + listOf(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), appDetails(ctx))

    fun open(ctx: Context, intents: List<Intent>): Boolean {
        for (i in intents) {
            try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true }
            catch (_: ActivityNotFoundException) {} catch (_: SecurityException) {} catch (_: IllegalArgumentException) {}
        }
        return false
    }
}
