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
    enum class Brand(val autostart: Boolean, val recentsLock: Boolean) {
        XIAOMI(true, true), OPPO(true, true), VIVO(true, true), SAMSUNG(false, false), HUAWEI(true, true),
        ONEPLUS(true, true), TRANSSION(true, true), ASUS(true, false), OTHER(false, false);

        /** Samsung has no autostart page; its "Never sleeping apps" list does the same job. */
        val neverSleep get() = this == SAMSUNG
        /** Any extra step at all beyond Android's own battery setting. */
        val hasExtraSteps get() = autostart || recentsLock || neverSleep
    }

    /**
     * 5.0.1: reads the autostart switch where the phone exposes it, so the person doesn't have to tick it.
     * Xiaomi, Redmi and POCO (MIUI and HyperOS) keep it as app op 10008. null = this phone can't tell us.
     */
    fun autostartOn(ctx: Context, brand: Brand = brand()): Boolean? {
        if (brand != Brand.XIAOMI) return null
        return runCatching {
            val ops = ctx.getSystemService(android.app.AppOpsManager::class.java) ?: return null
            val m = android.app.AppOpsManager::class.java.getMethod(
                "checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java,
            )
            when (m.invoke(ops, 10008, android.os.Process.myUid(), ctx.packageName) as Int) {
                android.app.AppOpsManager.MODE_ALLOWED -> true
                android.app.AppOpsManager.MODE_IGNORED -> false
                else -> null
            }
        }.getOrNull()
    }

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
            "asus" in m -> Brand.ASUS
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
        Brand.ASUS -> listOf(
            cn("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
            cn("com.asus.mobilemanager", "com.asus.mobilemanager.entry.FunctionActivity"),
        )
        // "Never sleeping apps" sits on the background-usage-limits page.
        Brand.SAMSUNG -> listOf(
            cn("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.usage.CheckableAppListActivity"),
            cn("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
        )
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
