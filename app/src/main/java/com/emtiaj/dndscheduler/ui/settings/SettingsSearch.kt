package com.emtiaj.dndscheduler.ui.settings

import androidx.annotation.StringRes
import com.emtiaj.dndscheduler.R

/**
 * Everything a person may look for in the app, searchable from the top of Settings.
 * Each entry knows where it lives, so a tap goes straight there. Keywords cover both
 * English and everyday Bangla (and common misspellings), whatever the app's language.
 */
object SettingsSearch {
    enum class Target { SALAH, SALAH_SETUP, MOSQUES, CALENDAR, CALLS, AUTOMATIONS, RELIABILITY, MORE, ABOUT, PRIVACY, TOUR, HERE_QUIET, HERE_APP }

    data class Entry(@StringRes val title: Int, @StringRes val where: Int, val target: Target, val keywords: String)

    val entries = listOf(
        Entry(R.string.salah_silence, R.string.tab_salah, Target.SALAH, "prayer namaz namaj salat namaz silent নামাজ নামায সালাত সাইলেন্ট"),
        Entry(R.string.wizard_place_title, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "city location place town country gps শহর লোকেশন জায়গা এলাকা"),
        Entry(R.string.wizard_times_title, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "jamaat jamat jamaah mosque time adhan azan জামাত জামাআত আজান মসজিদ সময়"),
        Entry(R.string.headsup_setting, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "heads up notification before reminder skip আগে নোটিফিকেশন স্কিপ"),
        Entry(R.string.sehri_alarm, R.string.tab_salah, Target.SALAH, "sehri alarm wake ramadan suhoor সেহরি অ্যালার্ম এলার্ম ঘুম ভাঙা"),
        Entry(R.string.ramadan_mode, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "ramadan ramzan roza sehri iftar taraweeh tarabi রমজান রোজা সেহরি ইফতার তারাবি"),
        Entry(R.string.tahajjud, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "tahajjud tahajjut night তাহাজ্জুদ রাত"),
        Entry(R.string.eid_prayer, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "eid ঈদ ইদ"),
        Entry(R.string.calc_method, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "calculation method asr hanafi shafi hijri moon হিসাব আসর হানাফি হিজরি চাঁদ"),
        Entry(R.string.timetables_title, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "summer winter season timetable গরম শীত রুটিন"),
        Entry(R.string.tracker_title, R.string.tab_salah, Target.SALAH, "tracker qaza kaza streak prayed missed history কাজা কাযা ট্র্যাকার স্ট্রিক"),
        Entry(R.string.qibla, R.string.tab_salah, Target.SALAH, "qibla kibla kaaba compass direction কিবলা কেবলা কাবা কম্পাস দিক"),
        Entry(R.string.poster, R.string.tab_salah, Target.SALAH, "poster print qr share জামাত পোস্টার প্রিন্ট"),
        Entry(R.string.mosque_auto_title, R.string.tab_salah, Target.MOSQUES, "mosque masjid geofence location near arrive maps মসজিদ লোকেশন কাছে ম্যাপ"),
        Entry(R.string.cal_title, R.string.tab_salah, Target.CALENDAR, "islamic calendar hijri shab e barat miraj qadr ashura arafah white days kahf jumuah friday ক্যালেন্ডার হিজরি শবে বরাত মেরাজ কদর আশুরা আরাফা জুমা কাহফ"),
        Entry(R.string.quiet_modes_title, R.string.settings_group_quiet, Target.CALLS, "calls contacts starred repeat callers messages alarms media priority কল কন্টাক্ট মেসেজ এলার্ম প্রায়োরিটি"),
        Entry(R.string.driving_title, R.string.automations, Target.AUTOMATIONS, "driving car bike vehicle drive গাড়ি ড্রাইভিং বাইক"),
        Entry(R.string.missed_title, R.string.automations, Target.AUTOMATIONS, "missed summary notifications calls messages মিস সামারি নোটিফিকেশন"),
        Entry(R.string.sleep_watch_section, R.string.automations, Target.AUTOMATIONS, "watch health connect sleep tracking fall asleep detect smartwatch band xiaomi redmi mi band amazfit galaxy pixel wear os garmin huawei honor fitbit রেডমি শাওমি mi fitness zepp samsung ঘড়ি ঘুম ওয়াচ ঘুমিয়ে"),
        Entry(R.string.charging_sleep, R.string.automations, Target.AUTOMATIONS, "charging charger night sleep চার্জ চার্জিং ঘুম"),
        Entry(R.string.meetings_title, R.string.automations, Target.AUTOMATIONS, "meeting calendar event office মিটিং ক্যালেন্ডার অফিস"),
        Entry(R.string.focus_timer, R.string.automations, Target.AUTOMATIONS, "focus timer pomodoro study ফোকাস টাইমার পড়া"),
        Entry(R.string.bedtime_schedule, R.string.automations, Target.AUTOMATIONS, "bedtime sleep wind down ঘুম ঘুমানো"),
        Entry(R.string.vacation_pause, R.string.automations, Target.AUTOMATIONS, "vacation holiday pause travel ছুটি বিরতি পজ"),
        Entry(R.string.rel_title, R.string.tab_settings, Target.RELIABILITY, "reliability late battery autostart xiaomi oppo vivo samsung alarms permission not working দেরি ব্যাটারি অটোস্টার্ট পারমিশন কাজ করে না"),
        Entry(R.string.rel_log, R.string.rel_title, Target.RELIABILITY, "log history report লগ রিপোর্ট"),
        Entry(R.string.quick_focus_level, R.string.tab_settings, Target.HERE_QUIET, "quick focus level priority alarms silence কুইক ফোকাস"),
        Entry(R.string.tile_duration, R.string.tab_settings, Target.HERE_QUIET, "quick settings tile toggle টাইল"),
        Entry(R.string.notify_transitions, R.string.tab_settings, Target.HERE_QUIET, "start end alerts notification নোটিফিকেশন"),
        Entry(R.string.weekly_title, R.string.tab_settings, Target.HERE_QUIET, "friday weekly summary শুক্রবার সাপ্তাহিক"),
        Entry(R.string.language, R.string.tab_settings, Target.HERE_APP, "language bangla english bengali ভাষা বাংলা ইংরেজি"),
        Entry(R.string.theme, R.string.tab_settings, Target.HERE_APP, "theme dark light night mode থিম ডার্ক লাইট"),
        Entry(R.string.backup, R.string.more_settings, Target.MORE, "backup restore export import file ব্যাকআপ রিস্টোর"),
        Entry(R.string.haptics, R.string.more_settings, Target.MORE, "haptics vibration vibrate ভাইব্রেশন"),
        Entry(R.string.wallpaper_colors, R.string.more_settings, Target.MORE, "wallpaper colours colors material you রং ওয়ালপেপার"),
        Entry(R.string.tutorial_again, R.string.more_settings, Target.TOUR, "tour tutorial help guide টিউটোরিয়াল সাহায্য"),
        Entry(R.string.help_translate, R.string.about_developer, Target.ABOUT, "translate translation language help অনুবাদ"),
        Entry(R.string.about_developer, R.string.support, Target.ABOUT, "about developer version contact ডেভেলপার ভার্সন"),
        Entry(R.string.privacy_policy, R.string.support, Target.PRIVACY, "privacy data policy প্রাইভেসি গোপনীয়তা"),
    )

    /** Every word typed must match the title, where it lives or a keyword. */
    fun find(query: String, label: (Int) -> String): List<Entry> {
        val words = query.lowercase().split(' ', ',').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return entries.filter { e ->
            val hay = (label(e.title) + " " + label(e.where) + " " + e.keywords).lowercase()
            words.all { it in hay }
        }.sortedBy { e -> if (label(e.title).lowercase().startsWith(words.first())) 0 else 1 }
    }
}
