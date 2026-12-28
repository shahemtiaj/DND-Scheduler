package com.emtiaj.dndscheduler.ui.util

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList

/** In-app language switch (Android 13+ uses the system per-app language setting). */
object AppLocales {
    val supported: Boolean get() = Build.VERSION.SDK_INT >= 33

    /** "en", "bn", "zh-CN" or null for "follow the phone". */
    fun current(context: Context): String? {
        if (!supported) return null
        val list = context.getSystemService(LocaleManager::class.java).applicationLocales
        if (list.isEmpty) return null
        return when (val lang = list[0].language) {
            "zh" -> "zh-CN"
            else -> lang
        }
    }

    fun set(context: Context, tag: String?) {
        if (!supported) return
        context.getSystemService(LocaleManager::class.java).applicationLocales =
            if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
    }
}
