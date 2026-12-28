package com.emtiaj.dndscheduler.ui.settings

import androidx.annotation.StringRes
import com.emtiaj.dndscheduler.R

/**
 * Everything a person may look for in the app, searchable from the top of Settings.
 * Each entry knows where it lives, so a tap goes straight there. Keywords cover both
 * English and everyday Bangla (and common misspellings), whatever the app's language.
 */
object SettingsSearch {
    enum class Target { SLEEP, SALAH, SALAH_SETUP, MOSQUES, CALENDAR, CALLS, AUTOMATIONS, RELIABILITY, MORE, ABOUT, PRIVACY, TOUR, HERE_QUIET, HERE_APP }

    data class Entry(@StringRes val title: Int, @StringRes val where: Int, val target: Target, val keywords: String)

    val entries = listOf(
        Entry(R.string.salah_silence, R.string.tab_salah, Target.SALAH, "prayer namaz namaj salat namaz silent নামাজ নামায সালাত সাইলেন্ট 礼拜 拜功 静音"),
        Entry(R.string.wizard_place_title, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "city location place town country gps শহর লোকেশন জায়গা এলাকা 城市 定位 位置 地点 国家"),
        Entry(R.string.wizard_times_title, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "jamaat jamat jamaah mosque time adhan azan জামাত জামাআত আজান মসজিদ সময় 宣礼 邦克 集体礼拜 清真寺 时刻"),
        Entry(R.string.headsup_setting, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "heads up notification before reminder skip আগে নোটিফিকেশন স্কিপ 提醒 通知 跳过 提前"),
        Entry(R.string.sehri_alarm, R.string.tab_salah, Target.SALAH, "sehri alarm wake ramadan suhoor সেহরি অ্যালার্ম এলার্ম ঘুম ভাঙা 封斋 封斋饭 闹钟 斋月"),
        Entry(R.string.ramadan_mode, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "ramadan ramzan roza sehri iftar taraweeh tarabi রমজান রোজা সেহরি ইফতার তারাবি 斋月 封斋 开斋 泰拉威 拜功"),
        Entry(R.string.tahajjud, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "tahajjud tahajjut night তাহাজ্জুদ রাত 夜间拜 深夜 拜功"),
        Entry(R.string.eid_prayer, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "eid ঈদ ইদ 开斋节 古尔邦节 会礼 节日"),
        Entry(R.string.calc_method, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "calculation method asr hanafi shafi hijri moon হিসাব আসর হানাফি হিজরি চাঁদ 计算 学派 哈乃斐 沙斐仪 晡礼 见月 回历 伊斯兰历"),
        Entry(R.string.timetables_title, R.string.ux_where_salah_setup, Target.SALAH_SETUP, "summer winter season timetable গরম শীত রুটিন 时刻表 夏季 冬季 斋月 季节"),
        Entry(R.string.tracker_title, R.string.tab_salah, Target.SALAH, "tracker qaza kaza streak prayed missed history কাজা কাযা ট্র্যাকার স্ট্রিক 打卡 补拜 补礼 记录 统计 连续"),
        Entry(R.string.qibla, R.string.tab_salah, Target.SALAH, "qibla kibla kaaba compass direction কিবলা কেবলা কাবা কম্পাস দিক 朝向 指南针 天房 克尔白 方向"),
        Entry(R.string.poster, R.string.tab_salah, Target.SALAH, "poster print qr share জামাত পোস্টার প্রিন্ট 海报 二维码 打印 分享 时刻表 清真寺"),
        Entry(R.string.mosque_auto_title, R.string.tab_salah, Target.MOSQUES, "mosque masjid geofence location near arrive maps মসজিদ লোকেশন কাছে ম্যাপ 清真寺 定位 位置 附近 地图"),
        Entry(R.string.cal_title, R.string.tab_salah, Target.CALENDAR, "islamic calendar hijri shab e barat miraj qadr ashura arafah white days kahf jumuah friday ক্যালেন্ডার হিজরি শবে বরাত মেরাজ কদর আশুরা আরাফা জুমা কাহফ 伊斯兰历 回历 盖德尔夜 拜拉特夜 登霄夜 阿舒拉 阿拉法特 白日斋 山洞章 主麻 周五"),
        Entry(R.string.quiet_modes_title, R.string.settings_group_quiet, Target.CALLS, "calls contacts starred repeat callers messages alarms media priority কল কন্টাক্ট মেসেজ এলার্ম প্রায়োরিটি 来电 星标 联系人 重复来电 消息 闹钟 媒体 勿扰"),
        Entry(R.string.driving_title, R.string.automations, Target.AUTOMATIONS, "driving car bike vehicle drive গাড়ি ড্রাইভিং বাইক 驾驶 开车 乘车 骑行"),
        Entry(R.string.missed_title, R.string.automations, Target.AUTOMATIONS, "missed summary notifications calls messages মিস সামারি নোটিফিকেশন 通知汇总 汇总 未接 来电 消息"),
        Entry(R.string.sleep_page_title, R.string.tab_settings, Target.SLEEP, "watch health connect sleep tracking fall asleep detect smartwatch band xiaomi redmi mi band amazfit galaxy pixel wear os garmin huawei honor fitbit রেডমি শাওমি mi fitness zepp samsung ঘড়ি ঘুম ওয়াচ ঘুমিয়ে 手表 手环 小米 红米 华为 荣耀 佳明 三星 跃我 睡眠 入睡 追踪"),
        Entry(R.string.charging_sleep, R.string.automations, Target.AUTOMATIONS, "charging charger night sleep চার্জ চার্জিং ঘুম 充电 睡眠 夜间"),
        Entry(R.string.meetings_title, R.string.automations, Target.AUTOMATIONS, "meeting calendar event office মিটিং ক্যালেন্ডার অফিস 会议 日历 办公"),
        Entry(R.string.focus_timer, R.string.automations, Target.AUTOMATIONS, "focus timer pomodoro study ফোকাস টাইমার পড়া 专注 番茄钟 计时器 学习"),
        Entry(R.string.bedtime_schedule, R.string.automations, Target.AUTOMATIONS, "bedtime sleep wind down ঘুম ঘুমানো 就寝 睡眠 睡前"),
        Entry(R.string.vacation_pause, R.string.automations, Target.AUTOMATIONS, "vacation holiday pause travel ছুটি বিরতি পজ 休假 暂停 出差 旅行"),
        Entry(R.string.rel_title, R.string.tab_settings, Target.RELIABILITY, "reliability late battery autostart xiaomi oppo vivo samsung alarms permission not working দেরি ব্যাটারি অটোস্টার্ট পারমিশন কাজ করে না 稳定性 延迟 电池 省电 自启动 后台 权限 小米 三星"),
        Entry(R.string.rel_log, R.string.rel_title, Target.RELIABILITY, "log history report লগ রিপোর্ট 日志 历史 报告"),
        Entry(R.string.quick_focus_level, R.string.tab_settings, Target.HERE_QUIET, "quick focus level priority alarms silence কুইক ফোকাস 专注 勿扰 静音 级别"),
        Entry(R.string.tile_duration, R.string.tab_settings, Target.HERE_QUIET, "quick settings tile toggle টাইল 磁贴 快捷设置"),
        Entry(R.string.notify_transitions, R.string.tab_settings, Target.HERE_QUIET, "start end alerts notification নোটিফিকেশন 提醒 通知 开始 结束"),
        Entry(R.string.weekly_title, R.string.tab_settings, Target.HERE_QUIET, "friday weekly summary শুক্রবার সাপ্তাহিক 周报 周五 小结"),
        Entry(R.string.language, R.string.tab_settings, Target.HERE_APP, "language bangla english bengali ভাষা বাংলা ইংরেজি 语言 中文 简体 英文 孟加拉语"),
        Entry(R.string.theme, R.string.tab_settings, Target.HERE_APP, "theme dark light night mode থিম ডার্ক লাইট 主题 深色 暗黑 浅色 夜间"),
        Entry(R.string.backup, R.string.more_settings, Target.MORE, "backup restore export import file ব্যাকআপ রিস্টোর 备份 恢复 导出 导入"),
        Entry(R.string.haptics, R.string.more_settings, Target.MORE, "haptics vibration vibrate ভাইব্রেশন 振动 触感 震动"),
        Entry(R.string.wallpaper_colors, R.string.more_settings, Target.MORE, "wallpaper colours colors material you রং ওয়ালপেপার 壁纸 配色 颜色"),
        Entry(R.string.tutorial_again, R.string.more_settings, Target.TOUR, "tour tutorial help guide টিউটোরিয়াল সাহায্য 导览 教程 引导 帮助"),
        Entry(R.string.help_translate, R.string.about_developer, Target.ABOUT, "translate translation language help অনুবাদ 翻译 语言 贡献"),
        Entry(R.string.about_developer, R.string.support, Target.ABOUT, "about developer version contact ডেভেলপার ভার্সন 关于 开发者 版本 联系"),
        Entry(R.string.privacy_policy, R.string.support, Target.PRIVACY, "privacy data policy প্রাইভেসি গোপনীয়তা 隐私 政策 数据"),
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
