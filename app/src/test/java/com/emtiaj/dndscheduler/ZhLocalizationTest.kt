package com.emtiaj.dndscheduler

import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.engine.Hijri
import com.emtiaj.dndscheduler.engine.HijriDate
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.ui.salah.MosquePoster
import com.emtiaj.dndscheduler.ui.salah.monthDay
import com.emtiaj.dndscheduler.ui.settings.SettingsSearch
import com.emtiaj.dndscheduler.ui.util.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ZhLocalizationTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun simplifiedChineseDetectionAndHijriMonths() {
        for (tag in listOf("zh-CN", "zh-Hans-CN", "zh-SG")) {
            val loc = Locale.forLanguageTag(tag)
            assertTrue(tag, Hijri.isSimplifiedChinese(loc))
            assertEquals(tag, Hijri.monthsZh, Hijri.months(loc))
        }
        for (tag in listOf("zh-TW", "zh-HK", "zh-MO", "zh-Hant", "en-US")) {
            val loc = Locale.forLanguageTag(tag)
            assertFalse(tag, Hijri.isSimplifiedChinese(loc))
            assertEquals(tag, Hijri.monthsEn, Hijri.months(loc))
        }
        val bn = Locale.forLanguageTag("bn")
        assertFalse("bn", Hijri.isSimplifiedChinese(bn))
        assertEquals("bn", Hijri.monthsBn, Hijri.months(bn))
    }

    @Test @Config(qualifiers = "zh-rCN") fun simplifiedChineseFormattingAndSearch() {
        assertTrue(TimeFormat.isChinese(ctx))
        assertEquals("1448年赖哲卜月6日", TimeFormat.hijri(ctx, HijriDate(1448, 7, 6)))

        // 12-hour clock formatting and range collapsing.
        Settings.System.putString(ctx.contentResolver, Settings.System.TIME_12_24, "12")
        assertEquals("上午 12:05", TimeFormat.time(ctx, LocalTime.of(0, 5)))
        assertEquals("下午 12:30", TimeFormat.time(ctx, LocalTime.of(12, 30)))
        assertEquals("上午 5:16 - 5:46", TimeFormat.range(ctx, LocalTime.of(5, 16), LocalTime.of(5, 46)).replace('\u00A0', ' '))
        assertEquals("上午 11:57 - 下午 12:27", TimeFormat.range(ctx, LocalTime.of(11, 57), LocalTime.of(12, 27)).replace('\u00A0', ' '))

        // 24-hour clock formatting.
        Settings.System.putString(ctx.contentResolver, Settings.System.TIME_12_24, "24")
        assertEquals("00:05", TimeFormat.time(ctx, LocalTime.of(0, 5)))
        assertEquals("12:30", TimeFormat.time(ctx, LocalTime.of(12, 30)))
        assertEquals("05:16 - 05:46", TimeFormat.range(ctx, LocalTime.of(5, 16), LocalTime.of(5, 46)).replace('\u00A0', ' '))

        // Gregorian dates follow Chinese month-before-day ordering and clamp invalid month days safely.
        val sample = LocalDate.of(2027, 4, 1)
        val yMmm = TimeFormat.formatDate(ctx, sample, "yMMM")
        assertTrue(yMmm, yMmm.contains("2027") && yMmm.contains("4月") && yMmm.indexOf("2027") < yMmm.indexOf("4"))
        val mmmEd = TimeFormat.formatDate(ctx, sample, "MMMEd")
        assertTrue(mmmEd, mmmEd.contains("4月") && mmmEd.contains("1日") && mmmEd.indexOf("4") < mmmEd.indexOf("1"))
        val mmmD = TimeFormat.formatDate(ctx, sample, "MMMd")
        assertTrue(mmmD, mmmD.contains("4月") && mmmD.contains("1日") && mmmD.indexOf("4") < mmmD.indexOf("1"))
        assertEquals("12月28日 周一", TimeFormat.shortDay(ctx, LocalDate.of(2026, 12, 28)))

        val apr1 = monthDay(ctx, 401)
        assertTrue(apr1, apr1.contains("4月") && apr1.contains("1日") && apr1.indexOf("4") < apr1.indexOf("1"))
        val febClamped = monthDay(ctx, 230)
        assertTrue(febClamped, febClamped.contains("2月") && febClamped.contains("29日") && febClamped.indexOf("2") < febClamped.indexOf("29"))

        // Chinese settings search aliases.
        val label: (Int) -> String = { ctx.getString(it) }
        assertTrue(SettingsSearch.find("电池", label).any { it.target == SettingsSearch.Target.RELIABILITY })
        assertTrue(SettingsSearch.find("天房", label).any { it.title == R.string.qibla })
        assertTrue(SettingsSearch.find("中文", label).any { it.title == R.string.language })
        assertTrue(SettingsSearch.find("手表", label).any { it.target == SettingsSearch.Target.SLEEP })

        // Print-ready poster renders cleanly with CJK text wrapping.
        val bmp = MosquePoster.render(ctx, PrayerConfig(enabled = true))
        try {
            assertEquals(1240, bmp.width)
            assertEquals(1754, bmp.height)
        } finally {
            bmp.recycle()
        }
    }

    @Test fun chineseCalendarExtensionFormatsGregorianSafely() {
        val conf = android.content.res.Configuration(ctx.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("zh-CN-u-ca-chinese"))
        }
        val calCtx = ctx.createConfigurationContext(conf)
        val yMmm = TimeFormat.formatDate(calCtx, LocalDate.of(2027, 4, 1), "yMMM")
        assertTrue(yMmm, yMmm.contains("2027") && yMmm.contains("4月") && yMmm.indexOf("2027") < yMmm.indexOf("4"))
    }

    @Test @Config(qualifiers = "zh-rTW") fun traditionalChineseFallsBackToEnglish() {
        assertFalse(TimeFormat.isChinese(ctx))
        assertEquals("6 Rajab 1448", TimeFormat.hijri(ctx, HijriDate(1448, 7, 6)))
    }
}
